package net.createaerospace.compat.cfs;

import net.createfrontier.api.cleanroom.CleanroomApi;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;

/** The cleanroom of Create: Frontier Science, required for satellite assembly when CFS is loaded. Only called when CFS is loaded. */
public final class CfsCleanroom {
    private CfsCleanroom() {}

    public static boolean isClean(Level level, BlockPos... positions) {
        return CleanroomApi.isClean(level, positions);
    }
}
