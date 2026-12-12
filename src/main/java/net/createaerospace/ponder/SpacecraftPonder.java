package net.createaerospace.ponder;

import com.simibubi.create.AllBlocks;
import com.simibubi.create.AllItems;
import com.simibubi.create.foundation.ponder.CreateSceneBuilder;
import net.createaerospace.CreateAerospace;
import net.createaerospace.Spacecraft;
import net.createaerospace.assembly.SatelliteAssemblyTable;
import net.createaerospace.assembly.SatelliteBlock;
import net.createmod.catnip.math.Pointing;
import net.createmod.ponder.api.PonderPalette;
import net.createmod.ponder.api.registration.PonderPlugin;
import net.createmod.ponder.api.registration.PonderSceneRegistrationHelper;
import net.createmod.ponder.api.scene.SceneBuilder;
import net.createmod.ponder.api.scene.SceneBuildingUtil;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;

/** Ponder scenes for the satellites, the assembly table and GPS. The English text here and in the lang files is the same. */
public final class SpacecraftPonder implements PonderPlugin {
    @Override
    public String getModId() {
        return CreateAerospace.MOD_ID;
    }

    @Override
    public void registerScenes(PonderSceneRegistrationHelper<ResourceLocation> helper) {
        helper.forComponents(id("satellite_assembly_table"), id("gps_satellite"))
            .addStoryBoard("satellite_assembly", SpacecraftPonder::assembly);
        helper.forComponents(id("gps_satellite"))
            .addStoryBoard("satellite_payloads", SpacecraftPonder::launch)
            .addStoryBoard("satellite_panels", SpacecraftPonder::panels);
        helper.forComponents(id("gps_receiver"), id("me_parabolic_antenna"))
            .addStoryBoard("satellite_gps", SpacecraftPonder::gps);
        if (net.neoforged.fml.ModList.get().isLoaded("ae2")) {
            helper.forComponents(id("me_relay_satellite"))
                .addStoryBoard("satellite_assembly", SpacecraftPonder::assembly)
                .addStoryBoard("satellite_payloads", SpacecraftPonder::launch)
                .addStoryBoard("satellite_panels", SpacecraftPonder::panels);
        }
    }

    private static ResourceLocation id(String path) {
        // The large dish keeps its original Create: Frontier Science id; see CreateAerospace.DISH.
        return ResourceLocation.fromNamespaceAndPath(path.equals("me_parabolic_antenna") ? "create_frontier_science" : CreateAerospace.MOD_ID, path);
    }

    static void launch(SceneBuilder scene, SceneBuildingUtil util) {
        scene.title("satellite_payloads", "Launching satellites");
        scene.configureBasePlate(0, 0, 5);
        scene.showBasePlate();
        var pad = util.grid().at(2, 1, 2);
        scene.world().showSection(util.select().position(pad), Direction.DOWN);
        scene.overlay().showControls(util.vector().topOf(pad), Pointing.DOWN, 75).rightClick().withItem(Spacecraft.GPS_SATELLITE.toStack());
        scene.overlay().showText(110).text("Use the satellite on the Launch Pad. Add at least 4,000 mB of rocket fuel.")
            .pointAt(util.vector().topOf(pad)).placeNearTarget().attachKeyFrame();
        scene.idle(120);
        scene.world().showSection(util.select().position(pad.east()), Direction.WEST);
        scene.overlay().showLine(PonderPalette.RED, util.vector().topOf(pad), util.vector().centerOf(pad.above(4)), 100);
        scene.overlay().showText(110).text("Apply a rising redstone signal. The rocket carries the satellite into orbit.")
            .pointAt(util.vector().topOf(pad.east())).placeNearTarget().attachKeyFrame();
        scene.idle(120);
        scene.markAsFinished();
    }

    static void assembly(SceneBuilder builder, SceneBuildingUtil util) {
        var scene = new CreateSceneBuilder(builder);
        scene.title("satellite_assembly", "Assembling satellites");
        scene.configureBasePlate(0, 0, 7);
        scene.showBasePlate();
        var table = util.grid().at(3, 2, 3);
        scene.world().showSection(util.select().fromTo(1, 1, 5, 5, 2, 5), Direction.DOWN);
        scene.world().showSection(util.select().position(table), Direction.DOWN);
        scene.overlay().showControls(util.vector().topOf(table), Pointing.DOWN, 75).withItem(AllBlocks.MECHANICAL_ARM.asStack());
        scene.overlay().showText(130).text("Place the 3 by 3 assembly table with four clear blocks above it. With Create: Frontier Science, keep it in a 95 percent cleanroom.")
            .pointAt(util.vector().topOf(table)).placeNearTarget().attachKeyFrame();
        scene.idle(145);
        scene.world().showSection(util.select().position(table.below()), Direction.UP);
        scene.world().setKineticSpeed(util.select().position(table.below()).add(util.select().position(table)), 32);
        scene.world().showSection(util.select().position(table.east(2)), Direction.WEST);
        var core = CreateAerospace.SATELLITE.toStack();
        scene.overlay().showControls(util.vector().topOf(table), Pointing.DOWN, 75).rightClick().withItem(core);
        scene.overlay().showText(150).text("Drive the shaft under the centre at 16 RPM or more. Insert parts at the rear or either side, or right-click the assembly table.")
            .pointAt(util.vector().centerOf(table.below())).placeNearTarget().attachKeyFrame();
        scene.idle(165);
        scene.overlay().showText(130).text("Feed the parts in recipe order. The arms grip each part and fasten it to the spacecraft.")
            .pointAt(util.vector().topOf(table)).placeNearTarget().attachKeyFrame();
        var parts = java.util.List.of(core, Items.COMPARATOR.getDefaultInstance(), Items.QUARTZ.getDefaultInstance(),
            AllItems.PRECISION_MECHANISM.asStack(), Items.REDSTONE.getDefaultInstance());
        for (int i = 0; i < parts.size(); i++) {
            int stage = i;
            scene.world().modifyBlockEntity(table, SatelliteAssemblyTable.Entity.class, entity -> entity.ponderStep(parts.get(stage), stage, 1, sceneTime(entity)));
            scene.idle(36);
        }
        scene.world().modifyBlockEntity(table, SatelliteAssemblyTable.Entity.class, entity -> entity.ponderStep(ItemStack.EMPTY, 5, 0, sceneTime(entity)));
        scene.overlay().showControls(util.vector().topOf(table), Pointing.DOWN, 75).rightClick();
        scene.overlay().showText(130).text("The finished satellite can be removed by hand or extracted from the front with a funnel.")
            .pointAt(util.vector().topOf(table)).placeNearTarget().attachKeyFrame();
        scene.idle(145);
        scene.markAsFinished();
    }

    static void panels(SceneBuilder scene, SceneBuildingUtil util) {
        scene.title("satellite_panels", "Deploying solar panels on the ground");
        scene.configureBasePlate(0, 0, 7);
        scene.showBasePlate();
        var satellite = util.grid().at(3, 1, 3);
        scene.world().showSection(util.select().position(satellite), Direction.DOWN);
        scene.overlay().showText(115).text("Keep clear space around the satellite. The GPS satellite spans 5.80 blocks and the ME relay spans 21 blocks when deployed.")
            .pointAt(util.vector().topOf(satellite)).placeNearTarget().attachKeyFrame();
        scene.idle(125);
        scene.overlay().showControls(util.vector().topOf(satellite), Pointing.DOWN, 75).rightClick();
        scene.overlay().showText(105).text("Right-click the satellite body with an empty hand to unfold both solar wings.")
            .pointAt(util.vector().topOf(satellite)).placeNearTarget().attachKeyFrame();
        scene.world().modifyBlockEntity(satellite, SatelliteBlock.Entity.class, entity -> entity.previewMotion(0, sceneTime(entity)));
        scene.world().modifyBlock(satellite, state -> state.setValue(BlockStateProperties.OPEN, true), false);
        scene.idle(120);
        scene.overlay().showControls(util.vector().topOf(satellite), Pointing.DOWN, 75).rightClick();
        scene.overlay().showText(105).text("Right-click again to fold the two wings for storage.")
            .pointAt(util.vector().topOf(satellite)).placeNearTarget().attachKeyFrame();
        scene.world().modifyBlockEntity(satellite, SatelliteBlock.Entity.class, entity -> entity.previewMotion(1, sceneTime(entity)));
        scene.world().modifyBlock(satellite, state -> state.setValue(BlockStateProperties.OPEN, false), false);
        scene.idle(115);
        scene.markAsFinished();
    }

    static void gps(SceneBuilder scene, SceneBuildingUtil util) {
        scene.title("satellite_gps", "Receiving GPS at a ground station");
        scene.configureBasePlate(0, 0, 9);
        scene.scaleSceneView(.7f);
        scene.showBasePlate();
        var dish = util.grid().at(4, 1, 4);
        scene.world().showSection(util.select().position(dish), Direction.DOWN);
        scene.overlay().showText(115).text("Build a large satellite dish. With Create: Frontier Science, it needs a powered radio transceiver directly below it.")
            .pointAt(util.vector().topOf(dish)).placeNearTarget().attachKeyFrame();
        scene.idle(125);
        scene.overlay().showControls(util.vector().topOf(dish), Pointing.DOWN, 80).rightClick().withItem(Spacecraft.GPS_RECEIVER.toStack());
        scene.overlay().showText(140).text("Use the GPS Receiver on the dish. Four active GPS satellites above the horizon give the station coordinates.")
            .pointAt(util.vector().topOf(dish)).placeNearTarget().attachKeyFrame();
        scene.idle(150);
        scene.markAsFinished();
    }

    private static int sceneTime(BlockEntity entity) {
        return ((net.createmod.ponder.api.level.PonderLevel) entity.getLevel()).scene.getCurrentTime();
    }
}
