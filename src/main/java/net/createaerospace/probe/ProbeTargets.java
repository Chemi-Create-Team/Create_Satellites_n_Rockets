package net.createaerospace.probe;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Optional;

import javax.annotation.Nullable;

import net.createaerospace.CreateAerospace;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.Level;
import net.neoforged.fml.ModList;

/**
 * The worlds a planetary probe can fly to: the planets and moons of Create: Cosmonautics, read from its universe on the server.
 * Cosmonautics has no public API for its universe, so this reads it by reflection and gives an empty list if it changes.
 */
public final class ProbeTargets {
    public static final String COSMONAUTICS = "rocketnautics";
    public static final String AEROSPACE = "create_aerospace_engineering";
    /** Development only: comma separated dimension ids that stand in for Cosmonautics planets in the gametests. */
    static final String TEST_PROPERTY = "createaerospace.probeTargets";
    static final int MOON_CRUISE_TICKS = 2400;
    static final int PLANET_CRUISE_TICKS = 12000;
    static final int TEST_CRUISE_TICKS = 100;
    private static final org.slf4j.Logger LOGGER = com.mojang.logging.LogUtils.getLogger();
    private static boolean warned;

    /**
     * A world a probe can visit. {@code body} is the Cosmonautics frame name (e.g. moon, mars), {@code dimension} the world you
     * can land on, or null for a body without one (only remote measurements). The radius is in kilometres.
     */
    public record Target(String body, @Nullable ResourceKey<Level> dimension, double radiusKm, boolean atmosphere, @Nullable String parent,
                         int cruiseTicks) {
        public Component name() {
            return bodyName(body);
        }
    }

    private ProbeTargets() { }

    public static Component bodyName(String body) {
        var words = new StringBuilder();
        for (String word : body.split("[_\\-]")) {
            if (!word.isEmpty()) {
                words.append(words.isEmpty() ? "" : " ").append(Character.toUpperCase(word.charAt(0))).append(word.substring(1));
            }
        }
        return Component.translatableWithFallback("probe." + CreateAerospace.MOD_ID + ".body." + body, words.toString());
    }

    /**
     * Whether probes exist in this game: Create: Frontier Science (its ultra-large antenna and Control Computer talk to them) and
     * Cosmonautics are both installed (or the gametest stand-in is set).
     */
    public static boolean present() {
        var mods = ModList.get();
        return mods != null && mods.isLoaded(net.createaerospace.Spacecraft.CFS)
            && (mods.isLoaded(COSMONAUTICS) || !System.getProperty(TEST_PROPERTY, "").isBlank());
    }

    public static List<Target> list(MinecraftServer server) {
        String test = System.getProperty(TEST_PROPERTY, "");
        if (!test.isBlank() && !ModList.get().isLoaded(COSMONAUTICS)) {
            var targets = new ArrayList<Target>();
            for (String id : test.split(",")) {
                var key = ResourceKey.create(Registries.DIMENSION, ResourceLocation.parse(id.trim()));
                targets.add(new Target(key.location().getPath(), key, 1000, false, null, TEST_CRUISE_TICKS));
            }
            return targets;
        }
        try {
            return cosmonautics(server);
        } catch (ReflectiveOperationException | RuntimeException failure) {
            if (!warned) {
                warned = true;
                LOGGER.warn("Planetary probes cannot read the Create: Cosmonautics universe", failure);
            }
            return List.of();
        }
    }

    public static Optional<Target> find(MinecraftServer server, String body) {
        return list(server).stream().filter(target -> target.body().equals(body)).findFirst();
    }

    // ponytail: reflection on Cosmonautics internals (DeepSpaceData, UniverseDefinition, CubePlanet, FrameTree); move to its API if it gains one.
    @SuppressWarnings("unchecked")
    private static List<Target> cosmonautics(MinecraftServer server) throws ReflectiveOperationException {
        Class<?> data = Class.forName("dev.devce.rocketnautics.content.orbit.DeepSpaceData");
        Object instance = data.getMethod("getInstance", MinecraftServer.class).invoke(null, server);
        Object universe = data.getMethod("getUniverse").invoke(instance);
        if (universe == null) {
            return List.of();
        }
        var planets = (Collection<Object>) universe.getClass().getMethod("getPlanets").invoke(universe);
        String earth = null;
        for (Object planet : planets) {
            if (Level.OVERWORLD.equals(dimension(planet))) {
                earth = frameName(call(planet, "frame"));
            }
        }
        var targets = new ArrayList<Target>();
        for (Object planet : planets) {
            var dimension = dimension(planet);
            Object extras = call(planet, "extras");
            if (Level.OVERWORLD.equals(dimension) || (boolean) call(extras, "star")) {
                continue;
            }
            Object frame = call(planet, "frame");
            Object parentFrame = call(frame, "getParent");
            String parent = parentFrame == null ? null : frameName(parentFrame);
            boolean moon = parent != null && parent.equals(earth);
            targets.add(new Target(frameName(frame), dimension, (double) call(planet, "radius") / 1000, call(planet, "atmosphere") != null,
                parent, moon ? MOON_CRUISE_TICKS : PLANET_CRUISE_TICKS));
        }
        return targets;
    }

    @SuppressWarnings("unchecked")
    private static ResourceKey<Level> dimension(Object planet) throws ReflectiveOperationException {
        Object linked = call(planet, "linkedDimension");
        return linked == null ? null : (ResourceKey<Level>) call(linked, "key");
    }

    private static String frameName(Object frame) throws ReflectiveOperationException {
        return (String) call(frame, "getName");
    }

    private static Object call(Object target, String method) throws ReflectiveOperationException {
        return target.getClass().getMethod(method).invoke(target);
    }
}
