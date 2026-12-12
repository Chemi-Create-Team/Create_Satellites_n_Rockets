package net.createaerospace.probe;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

import net.minecraft.core.BlockPos;
import net.minecraft.core.QuartPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.chunk.status.ChunkStatus;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.level.saveddata.maps.MapId;
import net.minecraft.world.level.saveddata.maps.MapItemSavedData;

/**
 * Images the surface of a probe's planet one chunk at a time into a locked vanilla map, 128 by 128 blocks at one block per
 * pixel, shaded like a map drawn by hand, and adds up what it saw for the report. The chunks are generated up to their surface
 * (no features), so the image shows the real ground of that dimension even where nobody has been.
 */
final class ProbeSurvey {
    static final int SIZE = 128;
    static final int CHUNKS = SIZE / 16;
    /** Ticks per chunk of downlink: a whole image takes 64 chunks, 32 seconds. */
    static final int TICKS_PER_CHUNK = 10;

    private static final class Work {
        final int region;
        final byte[] colors = new byte[SIZE * SIZE];
        final int[] heights = new int[SIZE * SIZE];
        int next;

        Work(int region) {
            this.region = region;
        }
    }

    // ponytail: the image in progress lives in memory; after a restart the probe images its current region again from the first chunk.
    private static final Map<UUID, Work> WORK = new HashMap<>();

    private ProbeSurvey() { }

    /** Region n of a square spiral around the planet's origin, in units of one image. */
    static int[] region(int n) {
        int x = 0;
        int z = 0;
        int dx = 0;
        int dz = -1;
        for (int i = 0; i < n; i++) {
            if (x == z || x < 0 && x == -z || x > 0 && x == 1 - z) {
                int turn = dx;
                dx = -dz;
                dz = turn;
            }
            x += dx;
            z += dz;
        }
        return new int[] {x, z};
    }

    static int progressPercent(ProbeData.Probe probe) {
        var work = WORK.get(probe.id);
        return work == null || work.region != probe.images ? 0 : work.next * 100 / (CHUNKS * CHUNKS);
    }

    /** Downlinks one chunk; when the image is whole it becomes a locked map waiting to be printed. */
    static void step(MinecraftServer server, ProbeData data, ProbeData.Probe probe, ServerLevel planet) {
        var work = WORK.get(probe.id);
        if (work == null || work.region != probe.images) {
            work = new Work(probe.images);
            WORK.put(probe.id, work);
        }
        int[] region = region(probe.images);
        int chunkX = region[0] * CHUNKS - CHUNKS / 2 + work.next % CHUNKS;
        int chunkZ = region[1] * CHUNKS - CHUNKS / 2 + work.next / CHUNKS;
        ChunkAccess chunk = planet.getChunk(chunkX, chunkZ, ChunkStatus.SURFACE, true);
        var pos = new BlockPos.MutableBlockPos();
        for (int z = 0; z < 16; z++) {
            for (int x = 0; x < 16; x++) {
                int px = work.next % CHUNKS * 16 + x;
                int pz = work.next / CHUNKS * 16 + z;
                work.colors[px + pz * SIZE] = pixel(planet, chunk, probe, work, pos.set(chunkX * 16 + x, 0, chunkZ * 16 + z), x, z, px, pz);
            }
        }
        work.next++;
        if (work.next == CHUNKS * CHUNKS) {
            var overworld = server.overworld();
            MapId id = overworld.getFreeMapId();
            var map = MapItemSavedData.createFresh(region[0] * SIZE, region[1] * SIZE, (byte) 0, false, false, planet.dimension());
            System.arraycopy(work.colors, 0, map.colors, 0, map.colors.length);
            overworld.setMapData(id, map.locked());
            probe.readyMap = id.id();
            probe.images++;
            WORK.remove(probe.id);
        }
        data.setDirty();
    }

    /** The map colour of one column, shaded by the slope towards the north like vanilla maps, and its numbers added to the report. */
    private static byte pixel(ServerLevel planet, ChunkAccess chunk, ProbeData.Probe probe, Work work, BlockPos.MutableBlockPos pos,
            int x, int z, int px, int pz) {
        int top = chunk.getHeight(Heightmap.Types.WORLD_SURFACE_WG, x, z);
        int index = px + pz * SIZE;
        if (top < planet.getMinBuildHeight()) {
            work.heights[index] = planet.getMinBuildHeight();
            return 0;
        }
        pos.setY(top);
        var state = chunk.getBlockState(pos);
        int depth = 0;
        boolean liquid = !state.getFluidState().isEmpty();
        if (liquid) {
            int y = top;
            while (y > planet.getMinBuildHeight() && depth < 16 && !chunk.getBlockState(pos.setY(--y)).getFluidState().isEmpty()) {
                depth++;
            }
            pos.setY(top);
        }
        work.heights[index] = top;
        probe.pixels++;
        probe.liquid += liquid ? 1 : 0;
        probe.heightSum += top;
        probe.minHeight = Math.min(probe.minHeight, top);
        probe.maxHeight = Math.max(probe.maxHeight, top);
        ProbeData.Probe.count(probe.blocks, BuiltInRegistries.BLOCK.getKey(state.getBlock()).toString(), 1);
        if ((x & 3) == 0 && (z & 3) == 0) {
            var biome = chunk.getNoiseBiome(QuartPos.fromBlock(x), QuartPos.fromBlock(top), QuartPos.fromBlock(z));
            biome.unwrapKey().ifPresent(key -> ProbeData.Probe.count(probe.biomes, key.location().toString(), 1));
            probe.biomeSamples++;
            probe.temperatureSum += biome.value().getBaseTemperature();
        }
        MapColor color = state.getMapColor(chunk, pos);
        if (color == MapColor.NONE) {
            return 0;
        }
        MapColor.Brightness brightness;
        if (liquid) {
            double shade = depth * .1 + ((px + pz) & 1) * .2;
            brightness = shade < .5 ? MapColor.Brightness.HIGH : shade > .9 ? MapColor.Brightness.LOW : MapColor.Brightness.NORMAL;
        } else {
            int north = pz == 0 ? top : work.heights[index - SIZE];
            double slope = top - north + (((px + pz) & 1) - .5) * .4;
            brightness = slope > .6 ? MapColor.Brightness.HIGH : slope < -.6 ? MapColor.Brightness.LOW : MapColor.Brightness.NORMAL;
        }
        return color.getPackedId(brightness);
    }
}
