package net.createaerospace.compat.cfs;

import net.createfrontier.api.radio.RadioApi;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;

/** The radio transceiver of Create: Frontier Science under a dish. Only called when CFS is loaded. */
public final class CfsRadio {
    private CfsRadio() {}

    public static boolean dishPowered(Level level, BlockPos dish) {
        return RadioApi.dishPowered(level, dish);
    }
}
