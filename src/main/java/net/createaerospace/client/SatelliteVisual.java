package net.createaerospace.client;

import java.util.ArrayList;
import java.util.List;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import net.createaerospace.CreateAerospace;
import net.createaerospace.assembly.SpacecraftDimensions;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import org.joml.Quaternionf;

final class SatelliteVisual {
    static final RenderType METAL = RenderType.entityCutoutNoCull(CreateAerospace.id("textures/entity/plain.png"));
    private static final int DARK = 0x222c37;
    private static final int STEEL = 0x9caab5;
    private static final int SILVER = 0xe7eef3;
    private static final int GOLD = 0xd4a457;

    private static final Mesh FRAME = frame();
    private static final Mesh GPS_BUS = bus(false);
    private static final Mesh RELAY_BUS = bus(true);
    private static final Mesh GPS_REFLECTOR = reflector(.34, false);
    private static final Mesh RELAY_REFLECTOR = reflector(.45, true);
    private static final Mesh MOUNTS = new Mesh()
        .box(-.43, .58, -.15, .43, .72, .15, STEEL)
        .box(-.43, .57, -.19, -.37, .75, .19, DARK).box(.37, .57, -.19, .43, .75, .19, DARK);
    private static final Mesh GPS_PANEL = panel(0x24497d);
    private static final Mesh RELAY_PANEL = panel(0x263d73);
    private static final int ARM = 0x303841;
    private static final int ORANGE = 0xd9792d;
    private static final Mesh LINK = new Mesh().box(-.105, 0, -.085, .105, 1, .085, ARM)
        .box(-.070, .16, -.097, .070, .85, .097, 0x48515a)
        .box(-.116, .11, -.086, -.105, .32, .086, ORANGE);
    private static final Mesh JOINT = new Mesh().box(-.145, -.11, -.13, .145, .11, .13, ARM)
        .box(-.115, -.074, .13, .115, .074, .142, ORANGE);
    private static final Mesh BASE = new Mesh().box(-.235, 0, -.235, .235, .15, .235, 0x454d55)
        .box(-.17, .15, -.17, .17, .30, .17, ARM)
        .box(-.15, .25, -.19, .15, .29, -.171, ORANGE);
    private static final Mesh GRIP = new Mesh().box(-.15, -.065, -.075, .15, .085, .075, ARM)
        .box(-.17, -.23, -.065, -.105, -.057, .065, STEEL)
        .box(.105, -.23, -.065, .17, -.057, .065, STEEL);
    private static final Mesh REFLECTOR = reflector(.45, true);
    private static final Mesh BOOM = new Mesh().box(0, -.028, -.043, 1, .028, .043, STEEL)
        .box(0, -.027, .056, 1, .027, .085, DARK);

    private SatelliteVisual() { }

    static void spacecraft(PoseStack pose, VertexConsumer out, int light, boolean relay, int stage, float deployment) {
        if (stage < 1) {
            return;
        }
        FRAME.draw(pose, out, light);
        if (stage > 1) {
            (relay ? RELAY_BUS : GPS_BUS).draw(pose, out, light);
        }
        if (stage > 2) {
            (relay ? RELAY_REFLECTOR : GPS_REFLECTOR).draw(pose, out, light);
        }
        if (stage > 3) {
            MOUNTS.draw(pose, out, light);
        }
        if (stage > 4) {
            for (int i = 0; i < 2; i++) {
                pose.pushPose();
                pose.mulPose(Axis.YP.rotationDegrees(180 * i));
                pose.translate(.4, .66, 0);
                float shoulder = ease(Mth.clamp(deployment / .73f, 0, 1));
                float hinge = ease(Mth.clamp((deployment - .15f) / .85f, 0, 1));
                pose.mulPose(Axis.ZP.rotationDegrees(88 * (1 - shoulder)));
                var panel = relay ? RELAY_PANEL : GPS_PANEL;
                panel.draw(pose, out, light);
                pose.translate(.98, .052 * (1 - hinge), 0);
                pose.mulPose(Axis.ZP.rotationDegrees(-176 * (1 - hinge)));
                panel.draw(pose, out, light);
                pose.popPose();
            }
        }
    }

    static void fullSpacecraft(PoseStack pose, VertexConsumer out, int light, boolean relay, int stage, float deployment) {
        if (stage == 0) {
            return;
        }
        var d = SpacecraftDimensions.of(relay);
        pose.pushPose();
        pose.scale((float) (d.width() / .658), (float) (d.height() / .698), (float) (d.depth() / .658));
        pose.translate(0, -.178, 0);
        FRAME.draw(pose, out, light);
        if (stage >= 2) {
            (relay ? RELAY_BUS : GPS_BUS).draw(pose, out, light);
        }
        if (stage >= 4) {
            MOUNTS.draw(pose, out, light);
        }
        pose.popPose();

        if (stage >= 3) {
            if (relay) {
                drawRelayReflectors(pose, out, light, d, deployment);
            } else {
                pose.pushPose();
                pose.translate(0, .95, -d.depth() / 2);
                var diameter = (float) (d.reflectorDiameter() / .68);
                pose.scale(diameter, diameter, diameter);
                pose.translate(0, -.79, .39);
                GPS_REFLECTOR.draw(pose, out, light);
                pose.popPose();
            }
        }
        if (stage >= 5) {
            drawWings(pose, out, light, d, deployment);
        }
    }

    private static void drawRelayReflectors(PoseStack pose, VertexConsumer out, int light, SpacecraftDimensions d, float deployment) {
        float motion = ease(deployment);
        double reach = Mth.lerp(motion, .52, d.reflectorOffset());
        for (int side : new int[]{-1, 1}) {
            pose.pushPose();
            pose.mulPose(Axis.YP.rotationDegrees(90 * side));
            pose.translate(.25, d.height() + .04, 0);
            pose.pushPose();
            pose.scale((float) Math.max(.001, reach - .25), 2.3f, 2.3f);
            BOOM.draw(pose, out, light);
            pose.popPose();
            pose.translate(reach - .25, .12, 0);
            pose.mulPose(Axis.XP.rotationDegrees(90 + 8 * side * motion));
            float size = (float) (Mth.lerp(motion, 1.6, d.reflectorDiameter()) / .9);
            pose.scale(size, size, size);
            pose.translate(0, -.83, .39);
            REFLECTOR.draw(pose, out, light);
            pose.popPose();
        }
    }

    private static void drawWings(PoseStack pose, VertexConsumer out, int light, SpacecraftDimensions d, float deployment) {
        float motion = ease(deployment);
        double inner = d.width() / 2;
        double root = Mth.lerp(motion, inner + .075, d.wingRoot());
        double segment = d.panelLength();
        for (int side = 0; side < 2; side++) {
            pose.pushPose();
            pose.mulPose(Axis.YP.rotationDegrees(180 * side));
            pose.translate(inner - .02, d.hingeHeight(), 0);
            pose.pushPose();
            pose.scale((float) (root - inner + .02), 2, 2);
            BOOM.draw(pose, out, light);
            pose.popPose();
            pose.translate(root - inner + .02, 0, 0);
            float first = ease(Mth.clamp(deployment / .75f, 0, 1));
            float hinges = ease(Mth.clamp((deployment - .2f) / .8f, 0, 1));
            pose.mulPose(Axis.ZP.rotationDegrees(89 * (1 - first)));
            for (int i = 0; i < d.panelsPerWing(); i++) {
                if (i != 0) {
                    // Alternate the hinges so the stowed panels stack across the side of the bus.
                    pose.translate(segment, .067 * (1 - hinges) * (i % 2 == 0 ? -1 : 1), 0);
                    pose.mulPose(Axis.ZP.rotationDegrees((i % 2 == 0 ? 179 : -179) * (1 - hinges)));
                }
                pose.pushPose();
                pose.scale((float) (segment / .99), 1.5f, (float) (d.panelDepth() / .62));
                (d.relay() ? RELAY_PANEL : GPS_PANEL).draw(pose, out, light);
                pose.popPose();
            }
            pose.popPose();
        }
    }

    static long animationTick(net.minecraft.world.level.Level level) {
        if (level instanceof net.createmod.ponder.api.level.PonderLevel ponder && ponder.scene != null) {
            return ponder.scene.getCurrentTime();
        }
        return level == null ? 0 : level.getGameTime();
    }

    static float ease(float progress) {
        return progress * progress * (3 - 2 * progress);
    }

    static void manipulator(PoseStack pose, VertexConsumer out, int light, Vec3 base, Vec3 tool) {
        var shoulder = base.add(0, .30, 0);
        var elbow = shoulder.lerp(tool, .46).add(0, 1.1, 0);
        at(BASE, pose, out, light, base);
        link(pose, out, light, shoulder, elbow);
        at(JOINT, pose, out, light, shoulder);
        link(pose, out, light, elbow, tool);
        at(JOINT, pose, out, light, elbow);
        at(GRIP, pose, out, light, tool);
    }

    private static void link(PoseStack pose, VertexConsumer out, int light, Vec3 start, Vec3 end) {
        var delta = end.subtract(start);
        var axis = delta.normalize();
        pose.pushPose();
        pose.translate(start.x, start.y, start.z);
        pose.mulPose(new Quaternionf().rotationTo(0, 1, 0, (float) axis.x, (float) axis.y, (float) axis.z));
        pose.scale(1, (float) delta.length(), 1);
        LINK.draw(pose, out, light);
        pose.popPose();
    }

    private static void at(Mesh mesh, PoseStack pose, VertexConsumer out, int light, Vec3 pos) {
        pose.pushPose();
        pose.translate(pos.x, pos.y, pos.z);
        mesh.draw(pose, out, light);
        pose.popPose();
    }

    private static Mesh frame() {
        return new Mesh().box(-.29, .10, -.27, .29, .18, .27, DARK)
            .box(-.31, .18, -.31, .31, .78, .31, DARK)
            .box(-.33, .76, -.33, .33, .80, .33, STEEL)
            .box(-.34, .23, -.34, .34, .27, .34, STEEL)
            .box(-.27, .056, -.27, -.15, .14, -.15, STEEL)
            .box(.15, .056, -.27, .27, .14, -.15, STEEL)
            .box(-.27, .056, .15, -.15, .14, .27, STEEL)
            .box(.15, .056, .15, .27, .14, .27, STEEL);
    }

    private static Mesh bus(boolean relay) {
        int shell = relay ? 0xaeb8c6 : GOLD;
        int trim = relay ? 0x617f9d : 0x8a6534;
        var mesh = new Mesh().box(-.329, .28, -.329, .329, .745, .329, shell)
            .box(-.306, .8, -.306, .306, .876, .306, shell)
            .box(-.218, .391, .330, .213, .650, .357, DARK)
            .box(-.138, .445, .357, .11, .568, .367, 0x42607a)
            .box(-.269, .889, -.113, -.223, 1.045, -.073, SILVER)
            .box(.203, .876, .15, .26, .96, .22, trim)
            .box(-.112, .868, .06, .114, .896, .233, STEEL);
        for (int i = 0; i < 6; i++) {
            double y = .329 + i * .062;
            mesh.box(-.335, y, -.27, -.328, y + .02, .27, trim)
                .box(.328, y, -.27, .335, y + .02, .27, trim);
        }
        return mesh;
    }

    private static Mesh reflector(double radius, boolean relay) {
        double y = relay ? .83 : .79;
        double z = -.39;
        var mesh = new Mesh().box(-.108, y - .12, -.422, .108, y + .10, -.294, STEEL);
        for (int i = 0; i < 24; i++) {
            double a = Math.TAU * i / 24, b = Math.TAU * (i + 1) / 24;
            var centre = new Vec3(0, y, z);
            var innerA = polar(y, z, radius * .55, a, .042);
            var innerB = polar(y, z, radius * .55, b, .042);
            var edgeA = polar(y, z, radius, a, .145);
            var edgeB = polar(y, z, radius, b, .145);
            mesh.quad(centre, innerB, innerA, innerA, 0xd5dfeb);
            mesh.quad(innerA, innerB, edgeB, edgeA, i % 3 == 0 ? 0xe4ecf5 : SILVER);
            Vec3 back = new Vec3(0, 0, .022);
            mesh.quad(edgeA.add(back), edgeB.add(back), centre.add(back), centre.add(back), 0x909faf);
            mesh.quad(edgeA, edgeB, edgeB.add(back), edgeA.add(back), STEEL);
            if (i % 8 == 0) {
                mesh.rod(edgeA, new Vec3(0, y, z - .29), .010, STEEL);
            }
        }
        return mesh.box(-.036, y - .036, z - .322, .036, y + .036, z - .26, DARK);
    }

    private static Vec3 polar(double y, double z, double radius, double a, double depth) {
        return new Vec3(radius * Math.cos(a), y + radius * Math.sin(a), z - depth);
    }

    private static Mesh panel(int blue) {
        var mesh = new Mesh().box(.016, -.025, -.31, .956, .016, .31, STEEL)
            .box(.045, .016, -.286, .928, .026, .286, 0x10243c)
            .box(.044, -.033, -.285, .927, -.024, .285, DARK)
            .box(.944, -.027, -.048, .99, .028, .048, DARK);
        for (int x = 0; x < 6; x++) {
            for (int z = 0; z < 4; z++) {
                double px = .061 + x * .143;
                double pz = -.276 + z * .141;
                int tone = blue + ((x + 2 * z) % 3) * 0x050707;
                mesh.surface(px, .028, pz, px + .131, pz + .13, tone);
                mesh.surface(px, .0295, pz + .029, px + .131, pz + .035, tone + 0x1a1d22);
            }
        }
        return mesh;
    }

    private record Quad(Vec3 a, Vec3 b, Vec3 c, Vec3 d, Vec3 normal, int color) { }

    private static final class Mesh {
        private final List<Quad> quads = new ArrayList<>();

        Mesh box(double x0, double y0, double z0, double x1, double y1, double z1, int color) {
            var a = new Vec3(x0, y0, z0);
            var b = new Vec3(x1, y0, z0);
            var c = new Vec3(x1, y1, z0);
            var d = new Vec3(x0, y1, z0);
            var e = new Vec3(x0, y0, z1);
            var f = new Vec3(x1, y0, z1);
            var g = new Vec3(x1, y1, z1);
            var h = new Vec3(x0, y1, z1);
            quad(a, d, c, b, color);
            quad(e, f, g, h, color);
            quad(a, b, f, e, color);
            quad(d, h, g, c, color);
            quad(a, e, h, d, color);
            quad(b, c, g, f, color);
            return this;
        }

        void surface(double x0, double y, double z0, double x1, double z1, int color) {
            quad(new Vec3(x0, y, z0), new Vec3(x0, y, z1), new Vec3(x1, y, z1), new Vec3(x1, y, z0), color);
        }

        void rod(Vec3 a, Vec3 b, double width, int color) {
            Vec3 u = b.subtract(a).cross(new Vec3(0, 1, 0)).normalize().scale(width);
            Vec3 v = b.subtract(a).normalize().cross(u);
            var last = u;
            for (var next : new Vec3[]{v, u.scale(-1), v.scale(-1), u}) {
                quad(a.add(last), b.add(last), b.add(next), a.add(next), color);
                last = next;
            }
        }

        void quad(Vec3 a, Vec3 b, Vec3 c, Vec3 d, int color) {
            var normal = b.subtract(a).cross(c.subtract(a)).normalize();
            quads.add(new Quad(a, b, c, d, normal, color));
        }

        void draw(PoseStack pose, VertexConsumer out, int light) {
            var matrix = pose.last();
            for (var q : quads) {
                vertex(out, matrix, q.a, q, light);
                vertex(out, matrix, q.b, q, light);
                vertex(out, matrix, q.c, q, light);
                vertex(out, matrix, q.d, q, light);
            }
        }

        private static void vertex(VertexConsumer out, PoseStack.Pose pose, Vec3 p, Quad quad, int light) {
            out.addVertex(pose, (float) p.x, (float) p.y, (float) p.z)
                .setColor(0xff000000 | quad.color).setUv(.5f, .5f).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light)
                .setNormal(pose, (float) quad.normal.x, (float) quad.normal.y, (float) quad.normal.z);
        }
    }
}
