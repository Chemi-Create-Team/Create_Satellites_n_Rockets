package net.createaerospace.probe;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import javax.annotation.Nullable;

import net.createaerospace.CreateAerospace;
import net.minecraft.ChatFormatting;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.Filterable;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.item.component.WrittenBookContent;
import net.minecraft.world.level.saveddata.maps.MapId;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

/**
 * Planetary probes: launched by an Aerospace Engineering rocket, they leave Earth orbit for a world of Create: Cosmonautics, and
 * talk to the ground only through an ultra-large parabolic antenna. A probe images the surface of its world chunk by chunk while a
 * powered dish on the Overworld is linked to it; each finished image is printed on a blank map at the dish, and a book and quill
 * there becomes a report of everything the probe has measured. People go to space with Cosmonautics' own rockets; probes carry none.
 */
public final class PlanetaryProbes {
    public static final String TARGET_KEY = "CreateFrontierProbeTarget";
    public static final int MASS_KG = 1000;
    private static final Map<UUID, Long> LAST_STEP = new HashMap<>();
    private static boolean enabled;

    private PlanetaryProbes() { }

    /**
     * Called during common setup when probes can fly: Create: Cosmonautics has worlds to go to, and Create: Frontier Science supplies
     * the ultra-large parabolic antenna and the Control Computer that talk to them.
     */
    public static void register() {
        enabled = true;
        net.neoforged.neoforge.common.NeoForge.EVENT_BUS.addListener(PlanetaryProbes::tick);
    }

    /** Whether probes can be launched in this game. */
    public static boolean enabled() {
        return enabled;
    }

    public static String key(String suffix) {
        return "probe." + CreateAerospace.MOD_ID + "." + suffix;
    }

    public static @Nullable String target(ItemStack stack) {
        var tag = stack.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY).copyTag();
        return tag.contains(TARGET_KEY) ? tag.getString(TARGET_KEY) : null;
    }

    /** The next world in the list for a probe item, wrapping round. */
    public static @Nullable ProbeTargets.Target cycleTarget(MinecraftServer server, ItemStack stack) {
        var targets = ProbeTargets.list(server);
        if (targets.isEmpty()) {
            return null;
        }
        String current = target(stack);
        int index = 0;
        for (int i = 0; i < targets.size(); i++) {
            if (targets.get(i).body().equals(current)) {
                index = (i + 1) % targets.size();
            }
        }
        var next = targets.get(index);
        CustomData.update(DataComponents.CUSTOM_DATA, stack, tag -> tag.putString(TARGET_KEY, next.body()));
        return next;
    }

    /**
     * Called by the CAE payload when the rocket releases a probe: it leaves Earth orbit for the world chosen on the item (the first
     * world if none was chosen). False when there is no world to go to; the probe then stays in Earth orbit as a satellite.
     */
    public static boolean launch(ServerLevel level, ItemStack stack, UUID owner, String ownerName) {
        var server = level.getServer();
        var targets = ProbeTargets.list(server);
        if (targets.isEmpty()) {
            return false;
        }
        String chosen = target(stack);
        var target = targets.stream().filter(t -> t.body().equals(chosen)).findFirst().orElse(targets.get(0));
        var custom = stack.get(DataComponents.CUSTOM_NAME);
        long now = server.overworld().getGameTime();
        String name = custom != null ? custom.getString() : String.format("PROBE-%04X", level.random.nextInt(0x10000));
        ProbeData.get(server).add(name, owner, ownerName, target.body(), now, target.cruiseTicks());
        return true;
    }

    /** Tells the owner when a probe arrives, or that its world is gone. */
    private static void tick(ServerTickEvent.Post event) {
        var server = event.getServer();
        long now = server.overworld().getGameTime();
        if (now % 20 != 0) {
            return;
        }
        var data = ProbeData.get(server);
        for (var probe : data.all()) {
            if (probe.announced || !probe.arrived(now)) {
                continue;
            }
            probe.announced = true;
            probe.lost = ProbeTargets.find(server, probe.body).isEmpty();
            data.setDirty();
            if (server.getPlayerList().getPlayer(probe.owner) instanceof ServerPlayer player) {
                player.sendSystemMessage(Component.translatable(key(probe.lost ? "lost" : "arrived"), probe.name,
                    ProbeTargets.bodyName(probe.body)));
            }
        }
    }

    /** One tick of a powered dish linked to a probe: downlinks a chunk of the image every {@link ProbeSurvey#TICKS_PER_CHUNK} ticks. */
    public static boolean downlink(ServerLevel dish, UUID id) {
        var server = dish.getServer();
        var data = ProbeData.get(server);
        var probe = data.find(id);
        long now = server.overworld().getGameTime();
        if (probe == null || probe.lost || !probe.arrived(now) || !dish.dimension().equals(net.minecraft.world.level.Level.OVERWORLD)) {
            return false;
        }
        if (probe.readyMap >= 0) {
            return true;
        }
        var target = ProbeTargets.find(server, probe.body).orElse(null);
        var planet = target == null || target.dimension() == null ? null : server.getLevel(target.dimension());
        if (planet == null) {
            return true;
        }
        Long last = LAST_STEP.get(id);
        if (last == null || now - last >= ProbeSurvey.TICKS_PER_CHUNK || now < last) {
            LAST_STEP.put(id, now);
            ProbeSurvey.step(server, data, probe, planet);
        }
        return true;
    }

    /** The probes a player may link a dish to: their own, or all of them for an operator; oldest first. */
    public static List<ProbeData.Probe> controllable(MinecraftServer server, Player player) {
        var list = new ArrayList<ProbeData.Probe>();
        for (var probe : ProbeData.get(server).all()) {
            if (probe.owner.equals(player.getUUID()) || player.hasPermissions(2)) {
                list.add(probe);
            }
        }
        list.sort(Comparator.comparingLong(probe -> probe.launched));
        return list;
    }

    /** One line about a probe: where it is going, whether it is there, the downlink. */
    public static MutableComponent status(MinecraftServer server, ProbeData.Probe probe) {
        long now = server.overworld().getGameTime();
        var body = ProbeTargets.bodyName(probe.body);
        if (probe.lost) {
            return Component.translatable(key("status.lost"), probe.name, body).withStyle(ChatFormatting.RED);
        }
        if (!probe.arrived(now)) {
            return Component.translatable(key("status.cruise"), probe.name, body, (probe.arrives - now + 19) / 20);
        }
        var target = ProbeTargets.find(server, probe.body).orElse(null);
        if (target == null || target.dimension() == null || server.getLevel(target.dimension()) == null) {
            return Component.translatable(key("status.remote"), probe.name, body);
        }
        if (probe.readyMap >= 0) {
            return Component.translatable(key("status.ready"), probe.name, body, probe.images);
        }
        return Component.translatable(key("status.imaging"), probe.name, body, probe.images + 1, ProbeSurvey.progressPercent(probe));
    }

    /** The finished image on a filled map, or empty if none is waiting; the probe then starts on the next region. */
    public static ItemStack printImage(ProbeData data, ProbeData.Probe probe) {
        if (probe.readyMap < 0) {
            return ItemStack.EMPTY;
        }
        var map = new ItemStack(Items.FILLED_MAP);
        map.set(DataComponents.MAP_ID, new MapId(probe.readyMap));
        map.set(DataComponents.CUSTOM_NAME, Component.translatable(key("image_name"), probe.name, ProbeTargets.bodyName(probe.body), probe.images)
            .withStyle(style -> style.withItalic(false)));
        probe.readyMap = -1;
        data.setDirty();
        return map;
    }

    /** A written book with everything the probe knows about its world. */
    public static ItemStack report(MinecraftServer server, ProbeData.Probe probe, String author) {
        var target = ProbeTargets.find(server, probe.body).orElse(null);
        var body = ProbeTargets.bodyName(probe.body);
        var pages = new ArrayList<Filterable<Component>>();
        long now = server.overworld().getGameTime();
        pages.add(Filterable.passThrough(lines(
            Component.translatable(key("report.title"), probe.name).withStyle(ChatFormatting.BOLD),
            Component.translatable(key("report.target"), body),
            Component.translatable(key("report.owner"), probe.ownerName),
            Component.translatable(key("report.launched"), probe.launched / 24000 + 1),
            status(server, probe).withStyle(ChatFormatting.RESET),
            Component.translatable(key("report.images"), probe.images))));
        if (target != null) {
            var remote = new ArrayList<Component>();
            remote.add(Component.translatable(key("report.remote")).withStyle(ChatFormatting.BOLD));
            remote.add(Component.translatable(key("report.radius"), String.format(java.util.Locale.ROOT, "%,.0f", target.radiusKm())));
            remote.add(Component.translatable(key(target.atmosphere() ? "report.atmosphere" : "report.no_atmosphere")));
            if (target.parent() != null) {
                remote.add(Component.translatable(key("report.orbits"), ProbeTargets.bodyName(target.parent())));
            }
            var planet = target.dimension() == null ? null : server.getLevel(target.dimension());
            if (planet == null) {
                remote.add(Component.translatable(key("report.no_surface")));
            } else {
                var type = planet.dimensionType();
                remote.add(Component.translatable(key(type.hasSkyLight() ? "report.daylight" : "report.no_daylight")));
                if (type.ultraWarm()) {
                    remote.add(Component.translatable(key("report.ultra_warm")));
                }
            }
            pages.add(Filterable.passThrough(lines(remote.toArray(Component[]::new))));
        }
        if (probe.pixels > 0) {
            pages.add(Filterable.passThrough(lines(
                Component.translatable(key("report.surface")).withStyle(ChatFormatting.BOLD),
                Component.translatable(key("report.area"), probe.pixels),
                Component.translatable(key("report.height"), probe.minHeight, probe.maxHeight, probe.heightSum / probe.pixels),
                Component.translatable(key("report.liquid"), percent(probe.liquid, probe.pixels)),
                Component.translatable(key("report.temperature"),
                    String.format(java.util.Locale.ROOT, "%.2f", probe.biomeSamples == 0 ? 0 : probe.temperatureSum / probe.biomeSamples)))));
            pages.add(Filterable.passThrough(top(Component.translatable(key("report.materials")), probe.blocks, probe.pixels, true)));
            pages.add(Filterable.passThrough(top(Component.translatable(key("report.biomes")), probe.biomes, probe.biomeSamples, false)));
        }
        var book = new ItemStack(Items.WRITTEN_BOOK);
        String title = Component.translatable(key("report.book"), probe.name).getString();
        book.set(DataComponents.WRITTEN_BOOK_CONTENT, new WrittenBookContent(Filterable.passThrough(title.length() > 32 ? title.substring(0, 32) : title),
            author, 0, pages, true));
        return book;
    }

    private static String percent(long part, long whole) {
        return String.format(java.util.Locale.ROOT, "%.1f", whole == 0 ? 0 : part * 100.0 / whole);
    }

    private static Component top(Component heading, Map<String, Integer> counts, long total, boolean blocks) {
        var lines = new ArrayList<Component>();
        lines.add(heading.copy().withStyle(ChatFormatting.BOLD));
        counts.entrySet().stream().sorted(Map.Entry.<String, Integer>comparingByValue().reversed()).limit(6).forEach(entry -> {
            var id = ResourceLocation.tryParse(entry.getKey());
            Component name = id == null ? Component.literal(entry.getKey()) : blocks
                ? Component.translatable(net.minecraft.Util.makeDescriptionId("block", id))
                : Component.translatable(net.minecraft.Util.makeDescriptionId("biome", id));
            lines.add(Component.translatable(key("report.share"), name, percent(entry.getValue(), total)));
        });
        return lines(lines.toArray(Component[]::new));
    }

    private static Component lines(Component... lines) {
        var text = Component.empty();
        for (int i = 0; i < lines.length; i++) {
            text.append(lines[i]);
            if (i + 1 < lines.length) {
                text.append("\n");
            }
        }
        return text;
    }
}
