package net.createaerospace.collision;

import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.WeakHashMap;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Collision of blocks drawn far beyond their own block. Minecraft looks for the collision shape of a block only one block
 * around the moving entity, so a block entity that reaches further adds its boxes here, and every entity's movement
 * collides with them too (EntityWideCollisionMixin).
 */
public final class WideCollision {
    /** A block entity whose solid parts reach beyond its block. Both methods are in world coordinates. */
    public interface Collider {
        /** A box around all of {@link #boxes()}, or null while nothing is solid. */
        AABB wideBounds();

        List<AABB> boxes();

        /** The block a click on these boxes acts on (the dish's pedestal), or null when they only block movement. */
        default net.minecraft.core.BlockPos owner() {
            return null;
        }
    }

    /** A look ray meeting a collider that has an {@link Collider#owner()}: the nearest such hit. */
    public record Pick(net.minecraft.core.BlockPos owner, net.minecraft.world.phys.BlockHitResult hit) { }

    private static final Map<Level, Set<Collider>> COLLIDERS = Collections.synchronizedMap(new WeakHashMap<>());

    private WideCollision() { }

    public static void add(Level level, Collider collider) {
        if (level != null) COLLIDERS.computeIfAbsent(level, key -> ConcurrentHashMap.newKeySet()).add(collider);
    }

    public static void remove(Level level, Collider collider) {
        var colliders = level == null ? null : COLLIDERS.get(level);
        if (colliders != null) colliders.remove(collider);
    }

    /** The boxes of the colliders in {@code level} that reach into {@code area}. */
    public static List<VoxelShape> near(Level level, AABB area) {
        var colliders = COLLIDERS.get(level);
        if (colliders == null || colliders.isEmpty()) return List.of();
        List<VoxelShape> result = null;
        for (var collider : colliders) {
            var bounds = collider.wideBounds();
            if (bounds == null || !bounds.intersects(area)) continue;
            for (var box : collider.boxes()) {
                if (!box.intersects(area)) continue;
                if (result == null) result = new ArrayList<>();
                result.add(Shapes.create(box));
            }
        }
        return result == null ? List.of() : result;
    }

    /** The nearest box of an owned collider along the segment, or null. */
    public static Pick pick(Level level, net.minecraft.world.phys.Vec3 from, net.minecraft.world.phys.Vec3 to) {
        var colliders = COLLIDERS.get(level);
        if (colliders == null || colliders.isEmpty()) return null;
        Pick best = null;
        double nearest = Double.MAX_VALUE;
        for (var collider : colliders) {
            var owner = collider.owner();
            var bounds = collider.wideBounds();
            if (owner == null || bounds == null || !bounds.contains(from) && bounds.clip(from, to).isEmpty()) continue;
            var hit = AABB.clip(collider.boxes(), from, to, net.minecraft.core.BlockPos.ZERO);
            if (hit != null && hit.getLocation().distanceToSqr(from) < nearest) {
                nearest = hit.getLocation().distanceToSqr(from);
                best = new Pick(owner, hit);
            }
        }
        return best;
    }
}
