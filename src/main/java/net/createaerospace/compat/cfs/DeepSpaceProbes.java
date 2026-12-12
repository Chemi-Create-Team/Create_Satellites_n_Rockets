package net.createaerospace.compat.cfs;

import net.createaerospace.probe.PlanetaryProbes;
import net.createaerospace.probe.ProbeData;
import net.createfrontier.api.radio.RadioApi;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;

/**
 * The deep space side of the ultra-large parabolic antenna of Create: Frontier Science, registered with its radio API. The probe is
 * chosen in the Planetary Probes app of a Control Computer linked to the dish ({@link ProbeComputerApp}); while its transceiver is
 * powered the dish downlinks the probe's images. A blank map used on it prints the finished image, a book and quill a report.
 */
final class DeepSpaceProbes implements RadioApi.DeepSpaceHandler {
    static void register() {
        RadioApi.registerDeepSpace(new DeepSpaceProbes());
    }

    @Override
    public boolean handles(ItemStack held, Player player) {
        return PlanetaryProbes.enabled() && (held.is(Items.MAP) || held.is(Items.WRITABLE_BOOK));
    }

    @Override
    public void use(ServerLevel level, RadioApi.DeepSpaceAntenna dish, Player player, ItemStack held) {
        if (!level.dimension().equals(Level.OVERWORLD)) {
            tell(player, "overworld_only");
            return;
        }
        var server = level.getServer();
        var data = ProbeData.get(server);
        var probe = data.find(dish.deepSpaceProbe());
        if (probe == null) {
            tell(player, "not_linked");
            return;
        }
        if (!dish.deepSpacePowered()) {
            tell(player, "unpowered");
            return;
        }
        if (held.is(Items.WRITABLE_BOOK)) {
            held.consume(1, player);
            give(player, PlanetaryProbes.report(server, probe, player.getName().getString()));
            tell(player, "report_printed");
            return;
        }
        var image = PlanetaryProbes.printImage(data, probe);
        if (image.isEmpty()) {
            player.displayClientMessage(PlanetaryProbes.status(server, probe), false);
            return;
        }
        held.consume(1, player);
        give(player, image);
        tell(player, "image_printed");
    }

    @Override
    public void status(ServerLevel level, RadioApi.DeepSpaceAntenna dish, Player player) {
        if (!PlanetaryProbes.enabled()) {
            return;
        }
        var probe = ProbeData.get(level.getServer()).find(dish.deepSpaceProbe());
        player.displayClientMessage(probe == null ? Component.translatable(PlanetaryProbes.key("dish_free")).withStyle(ChatFormatting.GRAY)
            : Component.translatable(PlanetaryProbes.key("dish_linked"), PlanetaryProbes.status(level.getServer(), probe)), false);
    }

    @Override
    public boolean tick(ServerLevel level, RadioApi.DeepSpaceAntenna dish) {
        var probe = dish.deepSpaceProbe();
        return probe != null && dish.deepSpacePowered() && PlanetaryProbes.downlink(level, probe);
    }

    private static void give(Player player, ItemStack stack) {
        if (!player.addItem(stack)) {
            player.drop(stack, false);
        }
    }

    private static void tell(Player player, String key) {
        player.displayClientMessage(Component.translatable(PlanetaryProbes.key(key)), true);
    }
}
