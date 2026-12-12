package net.createaerospace.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.createaerospace.assembly.SatelliteBlock;
import net.createaerospace.assembly.SpacecraftDimensions;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

final class SatelliteRenderer implements BlockEntityRenderer<SatelliteBlock.Entity> {
    SatelliteRenderer(BlockEntityRendererProvider.Context context) { }

    @Override
    public void render(SatelliteBlock.Entity satellite, float partialTick, PoseStack pose, MultiBufferSource buffers,
            int light, int overlay) {
        pose.pushPose();
        pose.translate(.5, 0, .5);
        pose.mulPose(Axis.YP.rotationDegrees(180 - satellite.getBlockState().getValue(BlockStateProperties.HORIZONTAL_FACING).toYRot()));
        float progress = satellite.panels(partialTick, SatelliteVisual.animationTick(satellite.getLevel()));
        var material = buffers.getBuffer(SatelliteVisual.METAL);
        if (satellite.getBlockState().getValue(SatelliteBlock.FULL_SIZE)) {
            SatelliteVisual.fullSpacecraft(pose, material, light, satellite.relay(), 5, progress);
        } else {
            SatelliteVisual.spacecraft(pose, material, light, satellite.relay(), 5, progress);
        }
        pose.popPose();
    }

    @Override
    public AABB getRenderBoundingBox(SatelliteBlock.Entity satellite) {
        var base = Vec3.atBottomCenterOf(satellite.getBlockPos());
        double radius = SpacecraftDimensions.of(satellite.relay()).span() / 2 + .5;
        return new AABB(base.add(-radius, -.3, -radius), base.add(radius, 5, radius));
    }
}
