package net.createaerospace.probe;

import java.util.Collection;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;

import net.createaerospace.CreateAerospace;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.saveddata.SavedData;

/** Every planetary probe launched in this world, saved with the overworld. */
public final class ProbeData extends SavedData {
    private static final String ID = CreateAerospace.MOD_ID + "_probes";
    /** Where Create: Frontier Science kept the probes before they moved to CAE. */
    private static final String LEGACY_ID = "create_frontier_science_probes";
    /** Kinds of surface block and biome kept per probe; the rarest beyond this are not counted. */
    static final int MAX_KINDS = 64;
    private static final Factory<ProbeData> FACTORY = new Factory<>(ProbeData::new, ProbeData::load);

    /** A probe on its way or at its target. {@code images} counts finished surface images; {@code readyMap} is the one not yet printed. */
    public static final class Probe {
        public final UUID id;
        public final String name;
        public final UUID owner;
        public final String ownerName;
        public final String body;
        public final long launched;
        public final long arrives;
        public boolean announced;
        public boolean lost;
        public int images;
        public int readyMap = -1;
        long pixels;
        long liquid;
        long heightSum;
        int minHeight = Integer.MAX_VALUE;
        int maxHeight = Integer.MIN_VALUE;
        long biomeSamples;
        double temperatureSum;
        final Map<String, Integer> blocks = new HashMap<>();
        final Map<String, Integer> biomes = new HashMap<>();

        Probe(UUID id, String name, UUID owner, String ownerName, String body, long launched, long arrives) {
            this.id = id;
            this.name = name;
            this.owner = owner;
            this.ownerName = ownerName;
            this.body = body;
            this.launched = launched;
            this.arrives = arrives;
        }

        public boolean arrived(long now) {
            return now >= arrives;
        }

        public boolean lost() {
            return lost;
        }

        public int images() {
            return images;
        }

        public boolean imageReady() {
            return readyMap >= 0;
        }

        static void count(Map<String, Integer> counts, String key, int amount) {
            if (counts.containsKey(key) || counts.size() < MAX_KINDS) {
                counts.merge(key, amount, Integer::sum);
            }
        }

        private CompoundTag save() {
            var tag = new CompoundTag();
            tag.putUUID("Id", id);
            tag.putString("Name", name);
            tag.putUUID("Owner", owner);
            tag.putString("OwnerName", ownerName);
            tag.putString("Body", body);
            tag.putLong("Launched", launched);
            tag.putLong("Arrives", arrives);
            tag.putBoolean("Announced", announced);
            tag.putBoolean("Lost", lost);
            tag.putInt("Images", images);
            tag.putInt("ReadyMap", readyMap);
            tag.putLong("Pixels", pixels);
            tag.putLong("Liquid", liquid);
            tag.putLong("HeightSum", heightSum);
            tag.putInt("MinHeight", minHeight);
            tag.putInt("MaxHeight", maxHeight);
            tag.putLong("BiomeSamples", biomeSamples);
            tag.putDouble("TemperatureSum", temperatureSum);
            tag.put("Blocks", counts(blocks));
            tag.put("Biomes", counts(biomes));
            return tag;
        }

        private static Probe load(CompoundTag tag) {
            var probe = new Probe(tag.getUUID("Id"), tag.getString("Name"), tag.getUUID("Owner"), tag.getString("OwnerName"),
                tag.getString("Body"), tag.getLong("Launched"), tag.getLong("Arrives"));
            probe.announced = tag.getBoolean("Announced");
            probe.lost = tag.getBoolean("Lost");
            probe.images = tag.getInt("Images");
            probe.readyMap = tag.getInt("ReadyMap");
            probe.pixels = tag.getLong("Pixels");
            probe.liquid = tag.getLong("Liquid");
            probe.heightSum = tag.getLong("HeightSum");
            probe.minHeight = tag.getInt("MinHeight");
            probe.maxHeight = tag.getInt("MaxHeight");
            probe.biomeSamples = tag.getLong("BiomeSamples");
            probe.temperatureSum = tag.getDouble("TemperatureSum");
            read(tag.getCompound("Blocks"), probe.blocks);
            read(tag.getCompound("Biomes"), probe.biomes);
            return probe;
        }

        private static CompoundTag counts(Map<String, Integer> counts) {
            var tag = new CompoundTag();
            counts.forEach(tag::putInt);
            return tag;
        }

        private static void read(CompoundTag tag, Map<String, Integer> counts) {
            for (String key : tag.getAllKeys()) {
                counts.put(key, tag.getInt(key));
            }
        }
    }

    private final Map<UUID, Probe> probes = new LinkedHashMap<>();

    public static ProbeData get(MinecraftServer server) {
        var storage = server.overworld().getDataStorage();
        var data = storage.get(FACTORY, ID);
        if (data == null) {
            var legacy = storage.get(FACTORY, LEGACY_ID);
            data = legacy == null ? new ProbeData() : legacy;
            data.setDirty();
            storage.set(ID, data);
        }
        return data;
    }

    public Collection<Probe> all() {
        return probes.values();
    }

    public Probe find(UUID id) {
        return id == null ? null : probes.get(id);
    }

    Probe add(String name, UUID owner, String ownerName, String body, long now, int cruiseTicks) {
        var probe = new Probe(UUID.randomUUID(), name, owner, ownerName, body, now, now + cruiseTicks);
        probes.put(probe.id, probe);
        setDirty();
        return probe;
    }

    /** Removes a probe (command or test); its printed images stay. */
    public boolean remove(UUID id) {
        boolean removed = probes.remove(id) != null;
        setDirty();
        return removed;
    }

    @Override
    public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
        var list = new ListTag();
        for (var probe : probes.values()) {
            list.add(probe.save());
        }
        tag.put("Probes", list);
        return tag;
    }

    private static ProbeData load(CompoundTag tag, HolderLookup.Provider registries) {
        var data = new ProbeData();
        for (Tag entry : tag.getList("Probes", Tag.TAG_COMPOUND)) {
            var probe = Probe.load((CompoundTag) entry);
            data.probes.put(probe.id, probe);
        }
        return data;
    }
}
