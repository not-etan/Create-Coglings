package net.coglings.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import javax.annotation.Nullable;
import net.coglings.CoglingsConfig;
import net.coglings.Look;
import net.coglings.Parts;
import net.coglings.client.model.CoglingModel;
import net.coglings.entity.Cogling;
import net.coglings.ships.Craft;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.core.Direction;

/** What the crews of vehicles wear round the neck. Plain boxes of tinted cloth, like the hats of the trades, laid in eight sides round the neck of each look. */
public class NeckLayer extends RenderLayer<Cogling, CoglingModel> {
    private static final int WHITE = 0xf3f1ea, GOLD = 0xd9a441, RED = 0xc23028, DARK = 0x25272d;

    /**
     * The room round the neck of a look, from the middle of its head's joint, or of its body: half the width, how far to the front and the back, how much the corners are cut, top and height.
     * Then how far outer layers may stand out (1 = all the way), whether a scarf streams behind or only has a short end in front, how long the flap of a sailor collar is,
     * whether it hangs on the head or lies on the body, and how far it turns along with the head, sideways and up and down.
     */
    record Neck(float side, float front, float back, float cut, float top, float high, float out, boolean streams, float flap, boolean onHead, float yaw, float pitch) {}
    record Piece(int color, ModelPart part) {}

    private static final Map<Craft, Map<Object, NeckLayer.Gear>> GEAR = new HashMap<>();

    public NeckLayer(RenderLayerParent<Cogling, CoglingModel> parent) { super(parent); }

    /** What it shows there, or null. */
    @Nullable public static Craft craft(Cogling c) { return CoglingsConfig.CREW_GEAR.get() ? c.craft() : null; }

    static Neck neck(Look l) {
        return switch (l) {
            case KETTLE -> new Neck(5.4F, 5.15F, 4.6F, 1.3F, -1.75F, 1.45F, 0.35F, true, 0, true, 1, 0.6F);
            case MANTEL -> new Neck(5.38F, 4.98F, 3.43F, 0.7F, -1.29F, 1.25F, 0.35F, true, 0, true, 1, 1);
            case UNICOG -> new Neck(5.29F, 4.64F, 4.24F, 0.8F, -1.24F, 1.15F, 0.35F, true, 0, true, 1, 1);
            case SCUTTLER -> new Neck(3.5F, 3.5F, 0.2F, 0.8F, 0.95F, 1.3F, 0.35F, false, 0, true, 1, 0.3F);
            case TRUNDLER -> new Neck(4.3F, 3.9F, 4.7F, 1.6F, -9.2F, 1.25F, 0.5F, true, 0, false, 0.5F, 0);
            case DIVER -> new Neck(4.53F, 5.13F, 4.53F, 1.2F, -1.63F, 1.2F, 0.35F, true, 0, true, 1, 1);
            case PADDLER -> new Neck(3.45F, 4.95F, -1.15F, 0.8F, 0.35F, 1.45F, 0.35F, false, 0, true, 0.5F, 0.6F);
            case COILER -> new Neck(3.45F, 2.95F, 0.75F, 0.8F, -0.75F, 1.35F, 0.35F, false, 0, true, 1, 0.6F);
            case CRAWLER -> new Neck(3.75F, 3.35F, 0.6F, 0.8F, -0.3F, 1, 0.3F, false, 0, true, 1, 0.3F);
            case STEVEDORE -> new Neck(3.55F, 3.55F, 3.55F, 0.8F, -2.2F, 1.2F, 0.35F, true, 0, true, 1, 0.6F);
            case MINECART -> new Neck(3.95F, 3.6F, 3.45F, 0.8F, -1.25F, 1.25F, 0.35F, true, 0, true, 1, 1);
            case BEARING -> new Neck(4.9F, 4.9F, 4.9F, 1.9F, -1.35F, 1.25F, 0.35F, true, 0, true, 1, 1);
            default -> new Neck(5.3F, 4.7F, 4.5F, 2.9F, -8, 1.45F, 1, true, 1.3F, false, 0, 0.45F);
        };
    }

    /** All looks put together from parts share what fits their torso. */
    static Gear gear(Craft craft, CoglingModel m) {
        Object who = m.made == null ? m.look() : m.made.build == null ? m.made.look : m.made.build.part(Parts.Slot.TORSO).id();
        return GEAR.computeIfAbsent(craft, c -> new HashMap<>()).computeIfAbsent(who, l -> new Gear(craft, neck(m)));
    }

    static Neck neck(CoglingModel m) {
        if (m.made == null || List.of(Look.STEVEDORE, Look.MINECART, Look.BEARING).contains(m.look())) return neck(m.look());
        float[] n = m.made.neck(1.45F);
        return new Neck(n[0], n[1], n[2], n[3], n[4], 1.45F, 0.8F, true, 1.3F, false, 0, Math.max(n[0], n[1]) > 5.2F ? 0.15F : 0.45F); // on broad shoulders it lies still
    }

    /** To where the pieces are built from. */
    static void place(PoseStack ms, CoglingModel model) {
        Neck n = gear(Craft.SHIP, model).n;
        model.toNeck(ms, n.onHead, n.yaw, n.pitch);
    }

    @Override
    public void render(PoseStack ms, MultiBufferSource buf, int light, Cogling c, float swing, float amount, float pt, float age, float yaw, float pitch) {
        Craft craft = craft(c);
        if (craft == null || c.isInvisible() || getParentModel().covered) return;
        ms.pushPose();
        place(ms, getParentModel());
        VertexConsumer to = buf.getBuffer(RenderType.entityCutoutNoCull(TradeHat.SHEET));
        int overlay = LivingEntityRenderer.getOverlayCoords(c, 0);
        for (Piece p : gear(craft, getParentModel()).pieces) p.part.render(ms, to, light, overlay, 0xFF000000 | p.color);
        ms.popPose();
    }

    private interface Shade { int of(int side, int i); }

    static final class Gear {
        final List<Piece> pieces = new ArrayList<>();
        private final Neck n;
        /** Heights are given for a neck of 1.45. */
        private final double t;

        Gear(Craft craft, Neck n) {
            this.n = n;
            t = n.high / 1.45;
            switch (craft) {
                case AIRSHIP -> scarf(0xf1ebdb, 0xddd3bb, 0xb98a4a);
                case SUBMARINE -> divingCollar(GOLD, 0xb9812f, 0xffe2a0);
                case SHIP -> sailorCollar(0x2f5f9e);
                case CAR -> {
                    for (int row = 0; row < 2; row++) {
                        int r = row;
                        ring(0.72 * row, 0.72, 0.2, (side, i) -> (side + i + r) % 2 == 0 ? DARK : WHITE, true);
                    }
                    front(DARK, -0.85, 0.05, 1.7, 1.35, 0.2 * n.out + 0.35, 0.7);
                }
            }
        }

        private void scarf(int cloth, int fold, int hem) {
            band(0, 0.75, 0, cloth);
            band(0.7, 0.75, 0.35, fold);
            if (n.streams) {
                float y = (float) (1.4 * t);
                ModelPart.Cube near = cube(0, 0, 0, 3, y, 0.55), far = cube(0, 0, 0.01, 2.8, y, 0.53), end = cube(2.7, 0, 0, 0.5, y, 0.55);
                double x = n.side - 0.45, top = n.top + 0.1 * t, z = n.back - Math.min(2.3, n.cut + 0.1);
                add(cloth, near, x, top, z, -22, 8);
                // the second half hangs from the end of the first
                org.joml.Vector3f at = new org.joml.Vector3f(3, 0, 0).rotate(turn(-22, 8)).add((float) x, (float) top, (float) z);
                org.joml.Quaternionf q = turn(-22, 8).mul(turn(8, -14));
                for (Piece p : List.of(new Piece(cloth, part(far)), new Piece(hem, part(end)))) {
                    p.part.setPos(at.x, at.y, at.z);
                    org.joml.Vector3f a = q.getEulerAnglesZYX(new org.joml.Vector3f());
                    p.part.setRotation(a.x, a.y, a.z);
                    pieces.add(p);
                }
            } else {
                box(fold, 1.95, n.top + 0.3 * t, -n.front - 0.4, 1.4, t, 0.6);
                box(cloth, 2.05, n.top + n.high - 0.1, -n.front - 0.25, 1.2, 1.5, 0.4);
                box(hem, 2.05, n.top + n.high + 1.3, -n.front - 0.26, 1.2, 0.35, 0.42);
            }
        }

        private void divingCollar(int brass, int rim, int bolt) {
            band(0, 0.65, 0, brass);
            band(0.6, 0.85, 0.65, rim);
            double[][] q = corners(0.65);
            for (int e = 0; e < 8; e++) {
                if (e == 4 || !n.streams && e > 2 && e < 6) continue; // no room behind
                double[] u = q[e], v = q[(e + 1) % 8];
                double dx = v[0] - u[0], dz = v[1] - u[1], len = Math.hypot(dx, dz);
                int many = len > 3.4 ? 2 : 1;
                for (int i = 0; i < many; i++) add(bolt, cube(len * (i + 0.5) / many - 0.35, n.top + 0.7 * t, -0.22, 0.7, 0.6 * t, 0.3), u[0], 0, u[1], Math.toDegrees(Math.atan2(-dz, dx)), 0);
            }
        }

        private void sailorCollar(int blue) {
            band(0, 0.55, 0, WHITE);
            band(0.5, 0.8, 0.6, blue);
            band(0.72, 0.28, 0.75, WHITE);
            if (n.flap > 0) box(blue, -n.side + 1.4, n.top + n.high - 0.2, n.back - 1.5, 2 * n.side - 2.8, n.flap, 0.5);
            front(RED, -0.8, 0.3, 1.6, 1.05, 0.6 * n.out + 0.4, 0.7);
        }

        private void band(double y, double h, double out, int color) { ring(y, h, out, (side, i) -> color, false); }

        /** The corners of the eight sides, as far out as a layer stands. */
        private double[][] corners(double out) {
            double g = out * n.out, x = n.side + g, f = n.front + g, k = n.back + (g < 0.35 ? g : 0.35 + 0.3 * (g - 0.35)), c = n.cut;
            return new double[][] {{-x + c, -f}, {x - c, -f}, {x, -f + c}, {x, k - c}, {x - c, k}, {-x + c, k}, {-x, k - c}, {-x, -f + c}};
        }

        private void ring(double y, double h, double out, Shade shade, boolean split) {
            double[][] q = corners(out);
            double deep = n.onHead ? 1.2 : 2.4;
            for (int e = 0; e < 8; e++) {
                double dx = q[(e + 1) % 8][0] - q[e][0], dz = q[(e + 1) % 8][1] - q[e][1], len = Math.hypot(dx, dz), m = e * 0.01; // or their ends would flicker where they cross
                if (len < 0.05) continue;
                int many = split ? Math.max(1, (int) Math.round(len / 1.6)) : 1;
                for (int i = 0; i < many; i++) add(shade.of(e, i), cube(i * len / many, n.top + y * t + m, 0, len / many, h * t - 2 * m, deep), q[e][0], 0, q[e][1], Math.toDegrees(Math.atan2(-dz, dx)), 0);
            }
        }

        /** Something small in the middle of the front. */
        private void front(int color, double x, double y, double w, double h, double out, double deep) { box(color, x, n.top + y * t, -n.front - out, w, h * t, deep); }

        private void box(int color, double x, double y, double z, double w, double h, double d) { pieces.add(new Piece(color, part(cube(x, y, z, w, h, d)))); }

        private void add(int color, ModelPart.Cube c, double x, double y, double z, double yaw, double roll) {
            ModelPart p = part(c);
            p.setPos((float) x, (float) y, (float) z);
            if (roll == 0) p.setRotation(0, (float) Math.toRadians(yaw), 0);
            else {
                org.joml.Vector3f a = turn(yaw, roll).getEulerAnglesZYX(new org.joml.Vector3f());
                p.setRotation(a.x, a.y, a.z);
            }
            pieces.add(new Piece(color, p));
        }

        private static org.joml.Quaternionf turn(double yaw, double roll) { return new org.joml.Quaternionf().rotateY((float) Math.toRadians(yaw)).rotateZ((float) Math.toRadians(roll)); }
        private static ModelPart part(ModelPart.Cube c) { return new ModelPart(List.of(c), Map.of()); }

        private static ModelPart.Cube cube(double x, double y, double z, double w, double h, double d) {
            return new ModelPart.Cube(0, 0, (float) x, (float) y, (float) z, (float) w, (float) h, (float) d, 0, 0, 0, false, 64, 64, EnumSet.allOf(Direction.class));
        }
    }
}
