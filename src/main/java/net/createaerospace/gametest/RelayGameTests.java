package net.createaerospace.gametest;

import java.util.UUID;
import net.createaerospace.CreateAerospace;
import net.createaerospace.api.AerospaceApi;
import net.createaerospace.orbit.OrbitMath;
import net.createaerospace.orbit.Satellite;
import net.createaerospace.orbit.SatelliteData;
import net.createaerospace.photo.OrbitalPhoto;
import net.createaerospace.relay.OrbitalDishEntity;
import net.createaerospace.relay.RelayStorage;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.chunk.storage.ChunkSerializer;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(CreateAerospace.MOD_ID)
@PrefixGameTestTemplate(false)
public final class RelayGameTests {
    @GameTest(template = "test_empty", batch = "cae_relay")
    public static void relayInventoryPersistsAndCanBeRecoveredAfterDeorbit(GameTestHelper h) {
        var level = h.getLevel();
        var first = new BlockPos(64, 96, 64);
        var second = first.east(24000);
        var satellite = Satellite.deployed(UUID.randomUUID(), "Relay test", UUID.randomUUID(), "Operator",
                OrbitMath.lonOf(first.getX()), level.getGameTime(), CreateAerospace.COMMUNICATION_PAYLOAD.toString());
        var orbits = SatelliteData.get(level.getServer());
        orbits.put(level.getServer(), satellite);
        h.assertTrue(AerospaceApi.payloadOf(new ItemStack(CreateAerospace.COMMUNICATION_SATELLITE.get())).equals(CreateAerospace.COMMUNICATION_PAYLOAD),
                "The communications satellite uses the existing launch-pad payload path");
        h.assertTrue(BuiltInRegistries.BLOCK.getKey(CreateAerospace.DISH.get())
                .equals(ResourceLocation.parse("create_frontier_science:me_parabolic_antenna")), "The dish keeps its saved block ID");

        BlockPos placed = new BlockPos(2, 2, 2);
        h.setBlock(placed, CreateAerospace.DISH.get());
        h.assertTrue(level.getCapability(Capabilities.ItemHandler.BLOCK, h.absolutePos(placed), Direction.DOWN)
                == ((OrbitalDishEntity) h.getBlockEntity(placed)).items, "The placed block exposes its item handler to automation");

        try {
            // Load persisted station state at both coordinates without generating remote terrain in GameTest.
            var a = station(level, first, satellite.id()).items;
            var b = station(level, second, satellite.id()).items;
            var items = new ItemStack(Items.IRON_INGOT, 24);
            h.assertTrue(a.insertItem(0, items, true).isEmpty() && b.getStackInSlot(0).isEmpty(),
                    "Simulation reports capacity without transferring anything");
            h.assertTrue(a.insertItem(0, items, false).isEmpty() && b.getStackInSlot(0).getCount() == 24,
                    "The shared inventory is accessible from stations 24,000 blocks apart");

            var storage = RelayStorage.get(level.getServer());
            var restored = RelayStorage.load(storage.save(new CompoundTag(), level.registryAccess()), level.registryAccess());
            h.assertTrue(restored.find(satellite.id()).items().getStackInSlot(0).getCount() == 24, "Shared inventory survives serialisation");
            orbits.put(level.getServer(), satellite.withMode(Satellite.STANDBY));
            h.assertTrue(b.getStackInSlot(0).isEmpty() && a.insertItem(1, items, true).getCount() == 24,
                    "Standby refuses both extraction and simulated insertion");

            orbits.put(level.getServer(), satellite.reenter(level.getGameTime(), 0, 0));
            h.assertTrue(b.extractItem(0, 24, true).getCount() == 24 && a.insertItem(0, items, false).getCount() == 24,
                    "Once reentry starts, inventory is available for withdrawal only");
            orbits.remove(level.getServer(), satellite.id());
            h.assertTrue(b.extractItem(0, 24, false).getCount() == 24 && a.getStackInSlot(0).isEmpty(),
                    "Inventory stays available for recovery after deorbit");
            h.succeed();
        } finally {
            orbits.remove(level.getServer(), satellite.id());
        }
    }

    @GameTest(template = "test_empty", batch = "cae_photo")
    public static void thePhotoReadsActualWorldSurface(GameTestHelper h) {
        var level = h.getLevel();
        var origin = h.absolutePos(BlockPos.ZERO);
        var sample = origin.atY(160);
        level.setBlockAndUpdate(sample, Blocks.RED_CONCRETE.defaultBlockState());
        try {
            int half = OrbitalPhoto.SIZE / 2;
            var image = new OrbitalPhoto.Raster(origin.getX() - half, origin.getZ() - half, 1);
            var chunk = level.getChunkAt(origin);
            image.sample(chunk);
            byte[] pixels = image.pixels();
            int middle = ((OrbitalPhoto.SIZE / 2) * OrbitalPhoto.SIZE + OrbitalPhoto.SIZE / 2) * 3;
            int red = Byte.toUnsignedInt(pixels[middle]), green = Byte.toUnsignedInt(pixels[middle + 1]),
                    blue = Byte.toUnsignedInt(pixels[middle + 2]);
            h.assertTrue(pixels.length == OrbitalPhoto.BYTES && red > 100 && red > 2 * green && red > 2 * blue,
                    "The block at the centre of the camera appears as a red surface pixel, got " + red + "/" + green + "/" + blue);
            var saved = new OrbitalPhoto.Raster(origin.getX() - half, origin.getZ() - half, 1);
            saved.sampleSaved(chunk.getPos().x, chunk.getPos().z, ChunkSerializer.write(level, chunk),
                    level.getMinBuildHeight(), level.getHeight());
            h.assertTrue(java.util.Arrays.equals(pixels, saved.pixels()), "Saved chunk columns produce the same pixels as loaded columns");

            var wide = new OrbitalPhoto.Tile(4, 0, 0);
            var northeast = new OrbitalPhoto.Tile(4, 3, 3);
            h.assertTrue(wide.valid() && northeast.valid() && wide.left(origin) == origin.getX() - 2048
                    && northeast.top(origin) + northeast.span() == origin.getZ() + 2048
                    && !new OrbitalPhoto.Tile(4, 4, 0).valid(), "The 16 overview tiles cover exactly a 4096-by-4096 square");

        } finally {
            level.removeBlock(sample, false);
        }
        h.succeed();
    }

    /** Photos read saved chunks from the region files themselves; what they read must be what vanilla wrote. */
    @GameTest(template = "test_empty", batch = "cae_photo")
    public static void thePhotoReaderReadsWhatVanillaRegionFilesHold(GameTestHelper h) {
        java.nio.file.Path dir = null;
        try {
            dir = java.nio.file.Files.createTempDirectory("cae-photo-region");
            var chunk = h.getLevel().getChunkAt(h.absolutePos(BlockPos.ZERO));
            CompoundTag saved = ChunkSerializer.write(h.getLevel(), chunk);
            var pos = new net.minecraft.world.level.ChunkPos(-33, 70);
            var info = new net.minecraft.world.level.chunk.storage.RegionStorageInfo("test", net.minecraft.world.level.Level.OVERWORLD, "chunk");
            try (var region = new net.minecraft.world.level.chunk.storage.RegionFile(info, dir.resolve("r.-2.2.mca"), dir, false);
                 var out = region.getChunkDataOutputStream(pos)) {
                net.minecraft.nbt.NbtIo.write(saved, out);
            }
            h.assertTrue(saved.equals(net.createaerospace.photo.SavedChunkReader.read(dir, pos.x, pos.z)), "the saved chunk comes back as written");
            h.assertTrue(net.createaerospace.photo.SavedChunkReader.read(dir, pos.x + 1, pos.z) == null, "a chunk the region does not hold is null");
            h.assertTrue(net.createaerospace.photo.SavedChunkReader.read(dir, 500, 500) == null, "a missing region file is null");
        } catch (java.io.IOException e) {
            throw new AssertionError(e);
        } finally {
            if (dir != null) try (var files = java.nio.file.Files.list(dir)) {
                for (var f : files.toList()) java.nio.file.Files.deleteIfExists(f);
                java.nio.file.Files.deleteIfExists(dir);
            } catch (java.io.IOException ignored) {}
        }
        h.succeed();
    }

    @GameTest(template = "test_empty", batch = "cae_relay")
    public static void dishReflectorCollides(GameTestHelper h) {
        var level = h.getLevel();
        var placed = new BlockPos(8, 1, 8);
        h.setBlock(placed, CreateAerospace.DISH.get().defaultBlockState());
        var dish = (OrbitalDishEntity) h.getBlockEntity(placed);
        net.createaerospace.collision.WideCollision.add(level, dish);
        var box = dish.boxes();
        var base = h.absolutePos(placed);
        // Aim a point on the reflector rim, more than 2 blocks from the block, and walk a small box into it.
        var target = box.stream().filter(b -> b.getCenter().distanceTo(net.minecraft.world.phys.Vec3.atBottomCenterOf(base)) > 5
            && b.minY > base.getY() + 3).findFirst().orElseThrow().getCenter();
        var small = net.minecraft.world.phys.AABB.ofSize(target.add(0, 0, 0), .2, .2, .2).move(-3, 0, 0);
        var move = new net.minecraft.world.phys.Vec3(6, 0, 0);
        var hit = net.minecraft.world.entity.Entity.collideBoundingBox(null, move, small, level, java.util.List.of());
        h.assertTrue(hit.x < move.x - .1, "The reflector stops a box moving into it, moved " + hit.x);
        var far = net.minecraft.world.phys.AABB.ofSize(net.minecraft.world.phys.Vec3.atBottomCenterOf(base).add(0, 30, 0), .2, .2, .2);
        var free = net.minecraft.world.entity.Entity.collideBoundingBox(null, move, far, level, java.util.List.of());
        h.assertTrue(free.x == move.x, "Empty air far from the dish does not stop a box");
        h.succeed();
    }

    private static OrbitalDishEntity station(ServerLevel level, BlockPos pos, UUID target) {
        var dish = new OrbitalDishEntity(pos, CreateAerospace.DISH.get().defaultBlockState());
        dish.setLevel(level);
        var tag = new CompoundTag();
        tag.putUUID("RelayTarget", target);
        dish.loadWithComponents(tag, level.registryAccess());
        return dish;
    }
}
