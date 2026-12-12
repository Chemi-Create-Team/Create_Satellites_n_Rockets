package net.createaerospace.gps;

import net.createaerospace.CreateAerospace;
import net.createaerospace.Spacecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;

/**
 * Used on a large satellite dish: shows the dish's block coordinates once four GPS satellites are above its horizon. With Create:
 * Frontier Science the dish must stand on a powered radio transceiver, as for its other radio links; without it the dish needs no
 * power.
 */
public final class GpsReceiverItem extends Item {
    public GpsReceiverItem(Properties properties) {
        super(properties);
    }

    @Override
    public InteractionResult onItemUseFirst(ItemStack stack, UseOnContext context) {
        if (context.getPlayer() == null) {
            return InteractionResult.PASS;
        }
        var level = context.getLevel();
        var pos = context.getClickedPos();
        if (!isAntenna(level.getBlockState(pos))) {
            return InteractionResult.PASS;
        }
        if (level instanceof ServerLevel server) {
            if (Spacecraft.frontierScience() && !net.createaerospace.compat.cfs.CfsRadio.dishPowered(server, pos)) {
                report(context.getPlayer(), "unpowered");
            } else {
                measure(server, pos, context.getPlayer());
            }
        }
        return InteractionResult.sidedSuccess(level.isClientSide());
    }

    public static boolean isAntenna(BlockState state) {
        return state.is(CreateAerospace.DISH.get());
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        if (!level.isClientSide) {
            report(player, "needs_antenna");
        }
        return InteractionResultHolder.sidedSuccess(player.getItemInHand(hand), level.isClientSide);
    }

    public static boolean measure(ServerLevel level, BlockPos antenna, Player player) {
        if (!GpsService.inCoverageArea(level, antenna)) {
            report(player, "out_of_area");
            return false;
        }
        int visible = GpsService.visible(level, antenna);
        if (visible >= GpsService.REQUIRED) {
            report(player, "fix", antenna.getX(), antenna.getY(), antenna.getZ(), visible);
            return true;
        }
        report(player, "searching", visible, GpsService.REQUIRED);
        return false;
    }

    public static void report(Player player, String key, Object... args) {
        player.displayClientMessage(Component.translatable("satellite." + CreateAerospace.MOD_ID + "." + key, args), true);
    }
}
