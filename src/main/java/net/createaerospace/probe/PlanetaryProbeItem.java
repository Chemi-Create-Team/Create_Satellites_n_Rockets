package net.createaerospace.probe;

import java.util.List;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;

/** A planetary probe. Use it in the air to choose the world it flies to; load it on a CAE rocket to launch it. */
public final class PlanetaryProbeItem extends Item {
    public PlanetaryProbeItem(Properties properties) {
        super(properties);
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        var stack = player.getItemInHand(hand);
        if (level instanceof ServerLevel server) {
            if (!PlanetaryProbes.enabled()) {
                player.displayClientMessage(Component.translatable("probe.create_aerospace_engineering.unavailable"), true);
            } else {
                var target = PlanetaryProbes.cycleTarget(server.getServer(), stack);
                player.displayClientMessage(target == null ? Component.translatable("probe.create_aerospace_engineering.no_targets")
                    : Component.translatable("probe.create_aerospace_engineering.target_set", target.name()), true);
            }
        }
        return InteractionResultHolder.sidedSuccess(stack, level.isClientSide());
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
        String target = PlanetaryProbes.target(stack);
        tooltip.add(Component.translatable("probe.create_aerospace_engineering.tooltip_target",
            target == null ? Component.translatable("probe.create_aerospace_engineering.tooltip_first") : ProbeTargets.bodyName(target))
            .withStyle(ChatFormatting.GRAY));
        tooltip.add(Component.translatable("probe.create_aerospace_engineering.tooltip_use").withStyle(ChatFormatting.DARK_GRAY));
    }
}
