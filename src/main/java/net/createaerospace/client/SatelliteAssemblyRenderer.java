package net.createaerospace.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.createaerospace.Spacecraft;
import net.createaerospace.assembly.SatelliteAssemblyTable;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

final class SatelliteAssemblyRenderer implements BlockEntityRenderer<SatelliteAssemblyTable.Entity> {
    private final net.minecraft.client.renderer.entity.ItemRenderer items;

    SatelliteAssemblyRenderer(BlockEntityRendererProvider.Context context) {
        items = context.getItemRenderer();
    }

    @Override
    public void render(SatelliteAssemblyTable.Entity table, float partialTick, PoseStack pose,
            MultiBufferSource buffers, int light, int overlay) {
        if (!table.getBlockState().getValue(SatelliteAssemblyTable.ASSEMBLED)) {
            return;
        }
        var out = buffers.getBuffer(SatelliteVisual.METAL);
        pose.pushPose();
        pose.translate(.5, 0, .5);
        pose.mulPose(Axis.YP.rotationDegrees(180 - table.getBlockState().getValue(BlockStateProperties.HORIZONTAL_FACING).toYRot()));
        int stage = table.stage();
        var result = table.display();
        var part = table.part();
        boolean relay = result.is(Spacecraft.ME_RELAY_SATELLITE.get()) || relayElectronics(table.electronics());
        pose.pushPose();
        pose.translate(0, .92, 0);
        SatelliteVisual.fullSpacecraft(pose, out, light, relay, result.isEmpty() ? stage : 5, 0);
        pose.popPose();

        float motion = part.isEmpty() ? 0 : table.work(partialTick, SatelliteVisual.animationTick(table.getLevel()));
        int active = stage % 4;
        Vec3 carried = null;
        for (int i = 0; i < 4; i++) {
            double angle = Math.PI / 2 * i + Math.PI / 4;
            var base = new Vec3(1.77 * Math.cos(angle), .69, 1.77 * Math.sin(angle));
            var parked = base.add(-base.x * .18, 1.95, -base.z * .18);
            var target = parked;
            if (!part.isEmpty() && (i == active || i == (active + 2) % 4)) {
                var pickup = i == active ? base.add(-base.x * .14, .59, -base.z * .14) : parked;
                double height = switch (stage) {
                    case 0 -> 1.24;
                    case 1 -> 1.62;
                    case 2 -> 3.06;
                    default -> relay ? 2.8 : 2.02;
                };
                var attach = new Vec3(base.x * .50, height, base.z * .50);
                if (motion < .24f) {
                    target = parked.lerp(pickup, SatelliteVisual.ease(motion / .24f));
                } else if (motion < .67f) {
                    target = pickup.lerp(attach, SatelliteVisual.ease((motion - .24f) / .43f));
                } else {
                    target = attach.lerp(parked, SatelliteVisual.ease(Mth.clamp((motion - .79f) / .21f, 0, 1)));
                }
                if (i == active && motion >= .24f && motion < .79f) {
                    carried = target.add(0, -.22, 0);
                }
            }
            SatelliteVisual.manipulator(pose, out, light, base, target);
        }
        if (carried != null) {
            pose.translate(carried.x, carried.y, carried.z);
            pose.scale(.40f, .40f, .40f);
            items.renderStatic(part, ItemDisplayContext.NONE, light, overlay, pose, buffers, table.getLevel(), 0);
        }
        pose.popPose();
    }

    @Override
    public AABB getRenderBoundingBox(SatelliteAssemblyTable.Entity table) {
        return new AABB(table.getBlockPos()).inflate(1.35, 0, 1.35).expandTowards(0, 4.3, 0);
    }

    /** The processor that makes the body under the arms the larger relay bus: a CFS microprocessor, or AE2's without CFS. */
    private static boolean relayElectronics(net.minecraft.world.item.ItemStack stack) {
        var id = net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(stack.getItem());
        return id.equals(Spacecraft.legacy("microprocessor")) || id.toString().equals("ae2:engineering_processor");
    }
}
