package net.createaerospace.client;

import net.createaerospace.collision.WideCollision;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/**
 * Lets the parts of the dish drawn outside its block (tower, gimbal, reflector) be clicked as the dish: the crosshair then
 * targets the pedestal, so a Display Link or wrench works from any part. A CEE wire tool targets the block under the pedestal
 * (the powered transceiver) instead. Runs after Minecraft picks the crosshair target (GameRendererPickMixin).
 */
public final class WidePick {
    private WidePick() { }

    public static void apply(Minecraft mc, float partialTick) {
        var player = mc.player;
        var level = mc.level;
        if (player == null || level == null || player.isSpectator()) return;
        Vec3 eye = player.getEyePosition(partialTick);
        var pick = WideCollision.pick(level, eye, eye.add(player.getViewVector(partialTick).scale(player.blockInteractionRange())));
        if (pick == null) return;
        var current = mc.hitResult;
        if (current != null && current.getType() != HitResult.Type.MISS
                && current.getLocation().distanceToSqr(eye) <= pick.hit().getLocation().distanceToSqr(eye)) return;
        BlockPos target = pick.owner();
        Vec3 at = clamp(pick.hit().getLocation(), target);
        var held = player.getMainHandItem();
        if (!held.isEmpty() && BuiltInRegistries.ITEM.getKey(held.getItem()).getNamespace().equals("electroenergetics")
                && !level.getBlockState(target.below()).isAir()) {
            // CEE connects to the terminal nearest the click, within 1.5 blocks of it.
            target = target.below();
            at = Vec3.atCenterOf(target);
        }
        // The server only accepts a click whose point lies in the clicked block and within reach.
        if (!player.canInteractWithBlock(target, 1)) return;
        mc.hitResult = new BlockHitResult(at, pick.hit().getDirection(), target, false);
        mc.crosshairPickEntity = null;
    }

    private static Vec3 clamp(Vec3 point, BlockPos pos) {
        return new Vec3(Math.clamp(point.x, pos.getX() + .001, pos.getX() + .999), Math.clamp(point.y, pos.getY() + .001, pos.getY() + .999),
            Math.clamp(point.z, pos.getZ() + .001, pos.getZ() + .999));
    }
}
