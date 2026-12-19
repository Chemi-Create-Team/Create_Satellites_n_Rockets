package net.createaerospace.relay;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.world.phys.AABB;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/**
 * Solid parts of the orbital dish in world coordinates, mirroring the renderer: the tower is drawn unrotated, then the
 * gimbal turns by -bearing about Y at {@link #PIVOT}, then the reflector tilts by +elevation about X.
 */
public final class DishGeometry {
    public static final double RADIUS = 7.5;
    public static final double DEPTH = 2.5;
    /** Where the gimbal turns, above the block's bottom centre. */
    public static final float PIVOT = 8.75f;
    private static final double STEP = .2;
    // Tower boxes (x0, y0, z0, x1, y1, z1), local to the block's bottom centre.
    private static final double[][] TOWER = {
        {-2.22, .98, -2.22, 2.22, 1.24, 2.22}, {-1.88, 1.24, -1.88, 1.88, 1.42, 1.88},
        {-.76, 1.12, -.76, .76, 7.86, .76}, {-1.15, 7.21, -1.15, 1.15, 7.51, 1.15}};
    // Gimbal boxes, local to the pivot before turning.
    private static final double[][] GIMBAL = {
        {-1.27, -1.01, -1.22, 1.27, -.79, 1.22}, {-1.91, -.80, -.42, 1.91, -.54, 1.42},
        {-1.95, -.55, .34, -1.51, .61, 1.03}, {1.51, -.55, .34, 1.95, .61, 1.03}};

    private DishGeometry() { }

    public static AABB bounds(BlockPos pos) {
        return new AABB(pos.getX() - 8.5, pos.getY(), pos.getZ() - 8.5, pos.getX() + 9.5, pos.getY() + 18, pos.getZ() + 9.5);
    }

    public static List<AABB> boxes(BlockPos pos, float bearing, float elevation) {
        double ox = pos.getX() + .5, oy = pos.getY(), oz = pos.getZ() + .5;
        var out = new ArrayList<AABB>();
        for (var b : TOWER) out.add(new AABB(ox + b[0], oy + b[1], oz + b[2], ox + b[3], oy + b[4], oz + b[5]));
        var voxels = new HashSet<Long>();
        // Tower legs: rods from foot to shoulder.
        for (int i = 0; i < 4; i++) {
            double a = (i + .5) * Math.PI / 2;
            segment(voxels, new Vector3f((float) (2.55 * Math.cos(a)), 1.35f, (float) (2.55 * Math.sin(a))),
                new Vector3f((float) (1.51 * Math.cos(a)), 7.22f, (float) (1.51 * Math.sin(a))), null, ox, oy, oz);
        }
        var gimbal = new Quaternionf().rotationY((float) Math.toRadians(-bearing));
        var aim = new Quaternionf(gimbal).rotateX((float) Math.toRadians(elevation));
        var pivot = new Vector3f(0, PIVOT, 0);
        for (var b : GIMBAL) {
            // Voxelise the turned box: its corners and mid-edges sampled densely.
            for (double x = b[0]; x <= b[3] + 1e-6; x += Math.min(STEP, b[3] - b[0]))
                for (double y = b[1]; y <= b[4] + 1e-6; y += Math.min(STEP, b[4] - b[1]))
                    for (double z = b[2]; z <= b[5] + 1e-6; z += Math.min(STEP, b[5] - b[2]))
                        add(voxels, gimbal.transform(new Vector3f((float) x, (float) y, (float) z)).add(pivot), ox, oy, oz);
        }
        // Reflector shell: the paraboloid dish, its backing and the feed arm.
        for (double r = 0; r <= RADIUS + 1e-6; r += STEP) {
            int n = Math.max(1, (int) Math.ceil(Math.TAU * r / STEP));
            for (int i = 0; i < n; i++) {
                double ang = Math.TAU * i / n;
                for (double off : new double[]{0, .12, .24}) {
                    add(voxels, aim.transform(new Vector3f((float) (r * Math.cos(ang)), (float) (r * Math.sin(ang)),
                        (float) (-1.48 - DEPTH * r * r / (RADIUS * RADIUS) + off))).add(pivot), ox, oy, oz);
                }
            }
        }
        segment(voxels, new Vector3f(0, 0, -1.37f), new Vector3f(0, 0, 1.56f), aim, ox, oy, oz);
        segment(voxels, new Vector3f(0, 0, -6.73f), new Vector3f(0, 0, -7.3f), aim, ox, oy, oz);
        for (int i = 2; i < 48; i += 16) {
            double a = Math.TAU * i / 48;
            segment(voxels, new Vector3f((float) (7.09 * Math.cos(a)), (float) (7.09 * Math.sin(a)), -3.96f),
                new Vector3f(0, 0, -7.04f), aim, ox, oy, oz);
        }
        for (long v : voxels) {
            int x = (int) (v >> 42) - (1 << 20);
            int y = (int) ((v >> 21) & 0x1FFFFF) - (1 << 20);
            int z = (int) (v & 0x1FFFFF) - (1 << 20);
            out.add(new AABB(x / 2.0, y / 2.0, z / 2.0, x / 2.0 + .5, y / 2.0 + .5, z / 2.0 + .5));
        }
        return List.copyOf(out);
    }

    private static void segment(HashSet<Long> voxels, Vector3f from, Vector3f to, Quaternionf rot, double ox, double oy, double oz) {
        int n = Math.max(1, (int) Math.ceil(from.distance(to) / STEP));
        for (int i = 0; i <= n; i++) {
            var p = from.lerp(to, i / (float) n, new Vector3f());
            if (rot != null) add(voxels, rot.transform(p).add(0, PIVOT, 0), ox, oy, oz);
            else add(voxels, p, ox, oy, oz);
        }
    }

    /** Snaps a local point to the 0.5 world grid; skips what is below the block's bottom or inside its own cell. */
    private static void add(HashSet<Long> voxels, Vector3f p, double ox, double oy, double oz) {
        double wy = oy + p.y;
        if (p.y < 0) return;
        int x = (int) Math.floor((ox + p.x) * 2), y = (int) Math.floor(wy * 2), z = (int) Math.floor((oz + p.z) * 2);
        if (x >> 1 == (int) Math.floor(ox) && y >> 1 == (int) Math.floor(oy) && z >> 1 == (int) Math.floor(oz)) return;
        int o = 1 << 20;
        voxels.add(((long) (x + o) << 42) | ((long) (y + o) << 21) | (z + o));
    }
}
