package net.createaerospace.compat.cfs;

import java.util.ArrayList;
import java.util.List;

import net.createaerospace.CreateAerospace;
import net.createaerospace.probe.PlanetaryProbes;
import net.createaerospace.probe.ProbeData;
import net.createaerospace.probe.ProbeTargets;
import net.createfrontier.api.radio.RadioApi;
import net.createfrontier.api.computer.ComputerApps;
import net.createfrontier.api.computer.ComputerApps.Button;
import net.createfrontier.api.computer.ComputerApps.Context;
import net.createfrontier.api.computer.ComputerApps.Panel;
import net.createfrontier.api.computer.ComputerApps.Reading;
import net.createfrontier.api.computer.ComputerApps.Tone;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;

/**
 * Probe control on the Control Computer, beside the satellite app: the computer's ultra-large dish (linked with a Display
 * Link) talks to one probe at a time, which the buttons choose. Every probe can be chosen from its launch on; the dish then
 * downlinks its images, which are printed on the dish's pedestal.
 */
final class ProbeComputerApp implements ComputerApps.Application {
    static void register() {
        ComputerApps.register(CreateAerospace.id("planetary_probes"), new ProbeComputerApp());
    }

    /**
     * CFS 1.0.3 (computer API 7) and later: the app also runs on a microcomputer. Not marked {@code @Override} so that CAE still builds
     * against the older API JAR; older CFS versions never call it.
     */
    public boolean standalone() {
        return true;
    }

    @Override
    public Component title() {
        return label("title");
    }

    @Override
    public Panel snapshot(Context context) {
        var antenna = ComputerApps.antenna(context.level(), context.computerPos());
        if (!antenna.deepSpace()) {
            return new Panel(label("antenna." + antenna.name().toLowerCase(java.util.Locale.ROOT)), Tone.WARNING, List.of(), List.of());
        }
        var server = context.level().getServer();
        var data = ProbeData.get(server);
        var dish = dish(context);
        var probe = dish == null ? null : data.find(dish.deepSpaceProbe());
        var all = sorted(data);
        var buttons = List.of(new Button("previous", label("button.previous"), Tone.NORMAL, !all.isEmpty()),
            new Button("next", label("button.next"), Tone.NORMAL, !all.isEmpty()),
            new Button("release", label("button.release"), Tone.WARNING, probe != null));
        if (probe == null) {
            return new Panel(label(all.isEmpty() ? "none" : "choose"), Tone.NORMAL,
                List.of(new Reading(label("reading.count"), Component.literal(Integer.toString(all.size())))), buttons);
        }
        long now = server.overworld().getGameTime();
        Tone tone = probe.lost ? Tone.DANGER : probe.readyMap >= 0 ? Tone.GOOD : Tone.NORMAL;
        return new Panel(PlanetaryProbes.status(server, probe), tone, List.of(
            new Reading(label("reading.probe"), Component.literal(probe.name + "  (" + (all.indexOf(probe) + 1) + " / " + all.size() + ")")),
            new Reading(label("reading.target"), ProbeTargets.bodyName(probe.body)),
            new Reading(label("reading.owner"), Component.literal(probe.ownerName)),
            new Reading(label("reading.arrival"), probe.arrived(now) ? label("arrived")
                : Component.translatable(PlanetaryProbes.key("app.eta"), (probe.arrives - now + 19) / 20)),
            new Reading(label("reading.images"), Component.literal(Integer.toString(probe.images))),
            new Reading(label("reading.print"), label(probe.readyMap >= 0 ? "print.ready" : "print.waiting"))), buttons);
    }

    @Override
    public void press(Context context, ServerPlayer player, String button) {
        var dish = dish(context);
        var pos = ComputerApps.antennaDish(context.level(), context.computerPos());
        if (dish == null || pos == null || !ComputerApps.antenna(context.level(), context.computerPos()).deepSpace()
                || !dish.mayEdit(player) || !context.level().mayInteract(player, pos)) {
            return;
        }
        if (button.equals("release")) {
            dish.linkDeepSpace(null);
            return;
        }
        // a player steers their own probes; an operator any
        var mine = PlanetaryProbes.controllable(context.level().getServer(), player);
        if (mine.isEmpty() || !button.equals("previous") && !button.equals("next")) {
            return;
        }
        int index = -1;
        for (int i = 0; i < mine.size(); i++) {
            if (mine.get(i).id.equals(dish.deepSpaceProbe())) index = i;
        }
        int next = index < 0 ? (button.equals("next") ? 0 : mine.size() - 1)
            : Math.floorMod(index + (button.equals("next") ? 1 : -1), mine.size());
        dish.linkDeepSpace(mine.get(next).id);
    }

    private static RadioApi.DeepSpaceAntenna dish(Context context) {
        var pos = ComputerApps.antennaDish(context.level(), context.computerPos());
        return pos == null ? null : RadioApi.deepSpaceAntenna(context.level(), pos);
    }

    private static List<ProbeData.Probe> sorted(ProbeData data) {
        var list = new ArrayList<>(data.all());
        list.sort(java.util.Comparator.comparingLong(probe -> probe.launched));
        return list;
    }

    private static Component label(String key) {
        return Component.translatable(PlanetaryProbes.key("app." + key));
    }
}
