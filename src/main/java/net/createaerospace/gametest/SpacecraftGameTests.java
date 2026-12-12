package net.createaerospace.gametest;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import com.simibubi.create.AllBlocks;
import com.simibubi.create.AllItems;
import com.simibubi.create.content.kinetics.motor.CreativeMotorBlockEntity;
import net.createaerospace.CreateAerospace;
import net.createaerospace.Spacecraft;
import net.createaerospace.assembly.SatelliteAssemblyRecipe;
import net.createaerospace.assembly.SatelliteAssemblyTable;
import net.createaerospace.assembly.SatelliteBlock;
import net.createaerospace.assembly.SpacecraftDimensions;
import net.createaerospace.gps.GpsService;
import net.createaerospace.orbit.OrbitMath;
import net.createaerospace.orbit.Satellite;
import net.createaerospace.orbit.SatelliteData;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import net.neoforged.neoforge.items.IItemHandler;

/** The satellites, assembly table and GPS that came from Create: Frontier Science, here without it. */
@GameTestHolder(CreateAerospace.MOD_ID)
@PrefixGameTestTemplate(false)
public final class SpacecraftGameTests {
    private static final String CFS = "create_frontier_science";

    @GameTest(template = "test_empty", batch = "cae_spacecraft")
    public static void oldFrontierScienceIdsResolveToTheMovedContent(GameTestHelper h) {
        h.assertTrue(BuiltInRegistries.ITEM.get(ResourceLocation.fromNamespaceAndPath(CFS, "gps_satellite")) == Spacecraft.GPS_SATELLITE.get()
                && BuiltInRegistries.ITEM.get(ResourceLocation.fromNamespaceAndPath(CFS, "gps_receiver")) == Spacecraft.GPS_RECEIVER.get()
                && BuiltInRegistries.BLOCK.get(ResourceLocation.fromNamespaceAndPath(CFS, "satellite_assembly_table")) == Spacecraft.SATELLITE_ASSEMBLY_TABLE.get()
                && BuiltInRegistries.BLOCK_ENTITY_TYPE.get(ResourceLocation.fromNamespaceAndPath(CFS, "satellite")) == Spacecraft.SATELLITE_ENTITY.get(),
            "Worlds saved with the Create: Frontier Science ids load the moved blocks and items");
        h.assertTrue(h.getLevel().registryAccess().registryOrThrow(Registries.RECIPE_TYPE)
                .get(ResourceLocation.fromNamespaceAndPath(CFS, "satellite_assembly")) == Spacecraft.SATELLITE_ASSEMBLY.getType(),
            "The old recipe type id resolves too");
        var legacy = new Satellite(UUID.randomUUID(), "legacy", UUID.randomUUID(), "Operator", Satellite.GEOSTATIONARY_TIER, 0, 0, 0, 0,
            Satellite.BEACON, CFS + ":gps_satellite");
        h.assertTrue(Satellite.load(legacy.save()).payload().equals(Spacecraft.GPS_PAYLOAD.toString()),
            "A GPS satellite launched with Create: Frontier Science keeps working after the move");
        var probe = new Satellite(UUID.randomUUID(), "legacy probe", UUID.randomUUID(), "Operator", Satellite.GEOSTATIONARY_TIER, 0, 0, 0, 0,
            Satellite.BEACON, CFS + ":planetary_probe");
        h.assertTrue(Satellite.load(probe.save()).payload().equals(Spacecraft.PROBE_PAYLOAD.toString()),
            "A planetary probe left in orbit by Create: Frontier Science keeps its payload after the move");
        h.succeed();
    }

    @GameTest(template = "test_empty", batch = "cae_spacecraft", timeoutTicks = 200)
    public static void poweredTableAssemblesInOrderAndResumesAfterReload(GameTestHelper h) {
        if (Spacecraft.frontierScience()) {
            h.succeed(); // With CFS the table also needs a cleanroom; CFS's own tests build one.
            return;
        }
        var level = h.getLevel();
        // test_empty is 5 high and the test frame has a ceiling: stand the table on the floor so its 4-block clearance fits.
        var tablePos = new BlockPos(3, 0, 3);
        h.setBlock(tablePos.below(), AllBlocks.CREATIVE_MOTOR.getDefaultState().setValue(BlockStateProperties.FACING, Direction.UP));
        h.setBlock(tablePos, Spacecraft.SATELLITE_ASSEMBLY_TABLE.get());
        var table = (SatelliteAssemblyTable.Entity) h.getBlockEntity(tablePos);
        var drive = (CreativeMotorBlockEntity) h.getBlockEntity(tablePos.below());
        var casing = CreateAerospace.SATELLITE.get();
        var frames = new ItemStack(casing, 2);
        h.startSequence().thenWaitUntil(() -> h.assertTrue(table.getBlockState().getValue(SatelliteAssemblyTable.ASSEMBLED)
            && Math.abs(table.getSpeed()) >= 16, "The Create motor drives the formed table from underneath")).thenExecute(() -> {
            var input = level.getCapability(Capabilities.ItemHandler.BLOCK, table.getBlockPos().east(), Direction.EAST);
            var output = level.getCapability(Capabilities.ItemHandler.BLOCK, table.getBlockPos().north(), Direction.NORTH);
            h.assertTrue(input != null && output != null && h.getBlockState(tablePos.south().east()).is(Spacecraft.AEROSPACE_MEMBER.get()),
                "The 3×3 table exposes conveyors at its outer faces");
            h.assertTrue(output.insertItem(0, frames, false).getCount() == 2, "The front port is extraction only");
            h.assertTrue(input.insertItem(0, frames, false).getCount() == 1, "The table takes one part at a time");
            cycle(table, 5);
            var saved = table.saveWithoutMetadata(level.registryAccess());
            int partial = saved.getInt("Work");
            h.assertTrue(partial > 0 && partial < 36, "The built-in arms take time to install the part");
            table.loadWithComponents(saved, level.registryAccess());
            drive.generatedSpeed.setValue(0);
            cycle(table, 5);
            h.assertTrue(table.saveWithoutMetadata(level.registryAccess()).getInt("Work") == partial,
                "A stopped drive preserves the work already recorded");
            drive.generatedSpeed.setValue(16);
            h.setBlock(tablePos.east().above(4), Blocks.STONE);
            cycle(table, 40);
            h.assertTrue(table.stage() == 0, "A blocked arm pauses the work");
            h.setBlock(tablePos.east().above(4), Blocks.AIR);
            cycle(table, 40);
            h.assertTrue(table.stage() == 1 && table.part().isEmpty(), "The cycle resumes after clearance is restored");
            h.assertTrue(input.insertItem(0, Items.QUARTZ.getDefaultInstance(), false).is(Items.QUARTZ),
                "A part out of order stays in the supplier");
            for (var part : List.of(Items.COMPARATOR.getDefaultInstance(), Items.QUARTZ.getDefaultInstance(),
                    AllItems.PRECISION_MECHANISM.asStack(), Items.REDSTONE.getDefaultInstance())) {
                feed(h, table, input, part);
            }
            h.assertTrue(output.extractItem(0, 64, false).is(Spacecraft.GPS_SATELLITE.get()) && output.extractItem(0, 1, false).isEmpty(),
                "Exactly one GPS spacecraft is released");
            var recipes = level.getRecipeManager();
            h.assertTrue(recipes.byKey(id("gps_satellite_without_cfs")).orElseThrow().value() instanceof SatelliteAssemblyRecipe
                && recipes.byKey(id("gps_satellite")).isEmpty(), "Without CFS the GPS satellite takes a comparator instead of a microcontroller");
            h.assertTrue(recipes.byKey(id("me_relay_satellite_without_cfs")).isPresent() == ModList.get().isLoaded("ae2")
                && recipes.byKey(id("planetary_probe")).isEmpty(), "The relay needs AE2; the probe needs CFS");
        }).thenSucceed();
    }

    @GameTest(template = "test_empty", batch = "cae_spacecraft_placement", timeoutTicks = 110)
    public static void finishedSatellitesUnfoldRefoldAndKeepTheirGroundState(GameTestHelper h) {
        var level = h.getLevel();
        var player = h.makeMockPlayer(GameType.SURVIVAL);
        for (var item : List.of(Spacecraft.GPS_SATELLITE, Spacecraft.ME_RELAY_SATELLITE)) {
            boolean relay = item == Spacecraft.ME_RELAY_SATELLITE;
            var dimensions = SpacecraftDimensions.of(relay);
            var support = new BlockPos(relay ? 40 : 8, 2, 10);
            var pos = h.absolutePos(support.above());
            for (var column : BlockPos.betweenClosed(pos.offset(-11, 0, -11), pos.offset(11, 0, 11))) {
                level.getChunkAt(column);
                for (int y = 0; y <= 5; y++) {
                    if (!level.isEmptyBlock(column.above(y))) {
                        level.removeBlock(column.above(y), false);
                    }
                }
            }
            h.setBlock(support, Blocks.STONE);
            var stack = item.toStack();
            player.setItemInHand(InteractionHand.MAIN_HAND, stack);
            var absoluteSupport = h.absolutePos(support);
            var top = new BlockHitResult(Vec3.atCenterOf(absoluteSupport).add(0, .5, 0), Direction.UP, absoluteSupport, false);
            h.assertTrue(stack.getItem().useOn(new UseOnContext(player, InteractionHand.MAIN_HAND, top)).consumesAction() && stack.isEmpty(),
                "The payload item is placeable and consumed once");
            var satellite = (SatelliteBlock.Entity) level.getBlockEntity(pos);
            h.assertTrue(!satellite.getBlockState().getValue(BlockStateProperties.OPEN), "Placement starts with stowed arrays");
            var side = satellite.getBlockState().getValue(BlockStateProperties.HORIZONTAL_FACING).getClockWise();
            h.assertTrue(satellite.getBlockState().getValue(SatelliteBlock.FULL_SIZE)
                    && level.getBlockState(pos.north().west().above(dimensions.bodyLevels() - 1)).is(Spacecraft.AEROSPACE_MEMBER.get()),
                "The deployed-size body takes up multiple blocks before its wings open");
            var obstruction = pos.relative(side, (int) Math.ceil(dimensions.span() / 2 - .5)).above((int) Math.floor(dimensions.hingeHeight()));
            level.setBlockAndUpdate(obstruction, Blocks.STONE.defaultBlockState());
            h.assertTrue(!satellite.toggle(), "A block near the tip of a full-scale wing prevents deployment");
            level.removeBlock(obstruction, false);
            h.assertTrue(satellite.toggle() && level.getBlockState(pos).getValue(BlockStateProperties.OPEN) && satellite.panels(0) == 0,
                "A wing deploys, animating, as soon as the swept space is clear");
            h.runAfterDelay(35, () -> {
                h.assertTrue(satellite.panels(0) == 1, "Both wings reach full extension");
                var saved = satellite.saveWithoutMetadata(level.registryAccess());
                satellite.loadWithComponents(saved, level.registryAccess());
                h.assertTrue(satellite.panels(0) == 1, "An opened satellite stays open after reloading its data");
                h.assertTrue(satellite.toggle() && !satellite.getBlockState().getValue(BlockStateProperties.OPEN),
                    "A second operation starts folding from the deployed pose");
            });
            h.runAfterDelay(70, () -> {
                h.assertTrue(satellite.panels(0) == 0, "Both arrays fold closed");
                level.destroyBlock(pos.east().above(), false);
                h.assertTrue(level.isEmptyBlock(pos) && level.isEmptyBlock(pos.west().above()),
                    "Breaking a body member removes the spacecraft and its remaining footprint");
            });
        }
        h.runAfterDelay(72, h::succeed);
    }

    @GameTest(template = "test_empty", batch = "cae_spacecraft")
    public static void gpsReceiverReadsTheLargeDishWithFourSatellites(GameTestHelper h) {
        var level = h.getLevel();
        var server = level.getServer();
        var dish = new BlockPos(2, 1, 2);
        h.setBlock(dish, CreateAerospace.DISH.get());
        var absolute = h.absolutePos(dish);
        // Test structures stand far outside the satellite map; coverage is measured at a station near the map origin.
        var station = new BlockPos(1200, 70, -800);
        var orbits = SatelliteData.get(server);
        var ids = new ArrayList<UUID>();
        for (int i = 0; i < 4; i++) {
            var satellite = Satellite.deployed(UUID.randomUUID(), "gps test " + i, UUID.randomUUID(), "Operator",
                OrbitMath.lonOf(station.getX()) + 3 * i, level.getGameTime(), Spacecraft.GPS_PAYLOAD.toString());
            orbits.put(server, satellite);
            var data = new CompoundTag();
            data.putString(GpsService.DIMENSION, "minecraft:overworld");
            orbits.setData(satellite.id(), data);
            ids.add(satellite.id());
        }
        try {
            h.assertTrue(GpsService.visible(level, station) == GpsService.REQUIRED, "Four GPS satellites overhead give a fix");
            h.assertTrue(GpsService.visible(level, absolute) == 0, "Outside the satellite map there is no GPS");
            var player = h.makeMockPlayer(GameType.SURVIVAL);
            var receiver = Spacecraft.GPS_RECEIVER.toStack();
            player.setItemInHand(InteractionHand.MAIN_HAND, receiver);
            var hit = new BlockHitResult(Vec3.atCenterOf(absolute), Direction.UP, absolute, false);
            h.assertTrue(receiver.getItem().onItemUseFirst(receiver, new UseOnContext(player, InteractionHand.MAIN_HAND, hit)).consumesAction(),
                "The receiver reads the large dish");
            if (!Spacecraft.frontierScience()) {
                h.assertTrue(net.createaerospace.gps.GpsReceiverItem.measure(level, station, player), "Without CFS the dish needs no power");
            }
            orbits.remove(server, ids.get(0));
            h.assertTrue(GpsService.visible(level, station) == 3, "A removed GPS satellite immediately stops contributing");
        } finally {
            ids.forEach(id -> orbits.remove(server, id));
        }
        h.succeed();
    }

    private static ResourceLocation id(String path) {
        return ResourceLocation.fromNamespaceAndPath(CreateAerospace.MOD_ID, path);
    }

    private static void feed(GameTestHelper h, SatelliteAssemblyTable.Entity table, IItemHandler input, ItemStack part) {
        h.assertTrue(input.insertItem(0, part, false).isEmpty(), "The next ordered part is accepted");
        cycle(table, 40);
        h.assertTrue(table.part().isEmpty(), "The powered work cycle installed the staged part");
    }

    private static void cycle(SatelliteAssemblyTable.Entity table, int ticks) {
        for (int tick = 0; tick < ticks; tick++) {
            table.tick();
        }
    }
}
