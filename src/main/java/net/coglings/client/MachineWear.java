package net.coglings.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import java.util.Map;
import java.util.function.Function;
import net.coglings.Specialty;
import net.coglings.client.model.CoglingModel;
import net.coglings.entity.Cogling;
import net.coglings.entity.CoglingStatus;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.util.Mth;

/** What makes a specialist at machines and in upkeep, as far as it shows. */
final class MachineWear {
    private MachineWear() {}

    static void add(Map<Specialty, Function<CoglingModel, Wear>> to) {
        to.put(Specialty.PANTOGRAPH, MachineWear::pantograph);
        to.put(Specialty.SIGNAL_BOOK, m -> Wear.atHip(Fit.part(Wear.box(Wear.RED, 0.25F, -0.6F, -1.05F, 0.55F, 2.1F, 1.05F), Wear.box(Wear.PAPER, 0.5F, -0.45F, -0.95F, 1.25F, 1.95F, 0.9F), Wear.box(Wear.RED, 1.2F, -0.6F, -1.05F, 1.5F, 2.1F, 1.05F), Wear.box(Wear.RED, 0.3F, -0.6F, 0.85F, 1.45F, 2.1F, 1.1F), Wear.box(Wear.GOLD, 1.4F, 0.3F, -0.4F, 1.62F, 1.1F, 0.4F), Wear.box(Wear.BRASS, 0.7F, -1.5F, -0.15F, 1, -0.5F, 0.15F))));
        to.put(Specialty.LOAD_GAUGE, MachineWear::gauge);
        to.put(Specialty.RACING_CRANK, m -> turning(1.05F, 1, Wear.box(Wear.STEEL, 0.2F, -0.45F, -0.45F, 1.5F, 0.45F, 0.45F), Wear.box(Wear.BRASS, 1.1F, -0.55F, -0.55F, 1.55F, 2.4F, 0.55F), Wear.box(Wear.RED, 1.5F, 1.45F, -0.45F, 2.9F, 2.35F, 0.45F)));
        to.put(Specialty.FLYWHEEL_HUB, m -> turning(1.1F, 1, Wear.box(Wear.STEEL, 0.1F, -0.45F, -0.45F, 1.6F, 0.45F, 0.45F), Wear.box(Wear.BRASS, 0.6F, -2.1F, -0.3F, 1.1F, 2.1F, 0.3F), Wear.box(Wear.BRASS, 0.61F, -0.3F, -2.1F, 1.09F, 0.3F, 2.1F), Wear.box(Wear.BRASS, 0.4F, -2.4F, -1.3F, 1.3F, -1.8F, 1.3F), Wear.box(Wear.BRASS, 0.4F, 1.8F, -1.3F, 1.3F, 2.4F, 1.3F), Wear.box(Wear.BRASS, 0.41F, -1.3F, -2.4F, 1.29F, 1.3F, -1.8F), Wear.box(Wear.BRASS, 0.41F, -1.3F, 1.8F, 1.29F, 1.3F, 2.4F)));
        to.put(Specialty.FIRE_TONGS, m -> leaning(0.35F, Wear.box(Wear.LEATHER, 0.1F, -0.9F, -0.8F, 1.3F, 0.3F, 0.8F), Wear.box(Wear.IRON, 0.35F, -2.2F, -0.65F, 0.95F, 3.1F, -0.2F), Wear.box(Wear.IRON, 0.4F, -2.2F, 0.2F, 1, 3.1F, 0.65F), Wear.box(Wear.LAMP, 0.3F, 3, -0.75F, 1.05F, 3.8F, -0.05F), Wear.box(Wear.LAMP, 0.35F, 3, 0.05F, 1.1F, 3.8F, 0.75F)));
        to.put(Specialty.THERMOMETER, MachineWear::thermometer);
        to.put(Specialty.TALLY_BOARD, m -> Wear.atHip(Fit.part(Wear.box(Wear.WOOD, 0.25F, -1, -1.5F, 0.75F, 2.4F, 1.5F), Wear.box(Wear.COAL, 0.7F, -0.65F, -1.15F, 0.85F, 2.05F, 1.15F), Wear.box(Wear.WHITE, 0.8F, -0.2F, -0.8F, 0.95F, 1, -0.55F), Wear.box(Wear.WHITE, 0.8F, -0.2F, -0.2F, 0.95F, 1, 0.05F), Wear.box(Wear.WHITE, 0.8F, -0.2F, 0.4F, 0.95F, 1, 0.65F), Wear.box(Wear.WHITE, 0.8F, 1.4F, -0.8F, 0.95F, 1.6F, 0.2F), Wear.box(Wear.BRASS, 0.2F, -1.5F, -0.6F, 1.05F, -0.7F, 0.6F))));
        to.put(Specialty.BLUEPRINT_ROLL, m -> Wear.atHip(Fit.part(Wear.box(Wear.BLUE, 0.3F, -0.5F, -2.6F, 1.7F, 0.9F, 2.6F), Wear.box(Wear.BLUE, 0.15F, -0.2F, -2.58F, 1.85F, 0.6F, 2.58F), Wear.box(Wear.PAPER, 0.65F, -0.15F, -2.75F, 1.35F, 0.55F, 2.75F), Wear.box(Wear.ROPE, 0.05F, -0.6F, -0.3F, 1.95F, 1, 0.3F))));
    }

    private static Wear leaning(float turned, ModelPart.Cube... of) {
        ModelPart p = Fit.part(of);
        p.xRot = turned;
        return Wear.atHip(p);
    }

    /** At the hip, and going round while its Cogling is at a crank. */
    private static Wear turning(float down, float speed, ModelPart.Cube... of) {
        ModelPart p = Fit.part(of);
        p.y = down;
        return new Live(Wear.atHip(p), (c, age) -> { if (c.status() == CoglingStatus.CRANKING) p.xRot = age * 0.4F * speed % Mth.TWO_PI; });
    }

    private interface Move { void to(Cogling c, float age); }

    private record Live(Wear is, Move move) implements Wear {
        @Override public void draw(PoseStack ms, VertexConsumer to, int light, int over, CoglingModel m) { is.draw(ms, to, light, over, m); }
        @Override public void move(Cogling c, float pt, float age) { move.to(c, age); }
    }

    /** Several parts on the left arm, each turning by itself. */
    private static Wear onLeft(ModelPart... parts) {
        return (ms, to, light, over, m) -> {
            ms.pushPose();
            m.toArm(ms, false);
            for (ModelPart p : parts) p.render(ms, to, light, over);
            ms.popPose();
        };
    }

    /** Where the outside of the left forearm is: how far out, how far down, and its middle from front to back. */
    private static float[] forearm(CoglingModel m, float half) {
        float[] left = m.bounds(m.arm(false));
        float mid = left[1] + (left[4] - left[1]) * 0.66F;
        float[] at = m.made == null ? left : m.slice(m.arm(false), mid - half, mid + half);
        return new float[] {at[3], mid, (at[2] + at[5]) / 2};
    }

    private static ModelPart at(float x, float y, float z, ModelPart.Cube... of) {
        ModelPart p = Fit.part(of);
        p.setPos(x, y, z);
        return p;
    }

    /** Folding arms that open while it is at work. */
    private static Wear pantograph(CoglingModel m) {
        float[] f = forearm(m, 1);
        ModelPart a = at(f[0], f[1], f[2], Wear.box(Wear.STEEL, 0.15F, -2.6F, -0.3F, 0.45F, 2.6F, 0.3F)), b = at(f[0], f[1], f[2], Wear.box(Wear.STEEL, 0.5F, -2.6F, -0.3F, 0.8F, 2.6F, 0.3F)),
            hub = at(f[0], f[1], f[2], Wear.box(Wear.BRASS, -0.05F, -0.55F, -0.55F, 1, 0.55F, 0.55F));
        return new Live(onLeft(a, b, hub), (c, age) -> {
            float open = c.status() == CoglingStatus.WORKING ? 0.65F + 0.35F * Mth.sin(age * 0.5F) : 0.3F;
            a.xRot = open;
            b.xRot = -open;
        });
    }

    /** A dial on the wrist. */
    private static Wear gauge(CoglingModel m) {
        float[] f = forearm(m, 1.2F);
        ModelPart face = at(f[0], f[1], f[2], Wear.box(Wear.BRASS, -0.05F, -1.5F, -1.5F, 0.5F, 1.5F, 1.5F), Wear.box(Wear.WHITE, 0.4F, -1.15F, -1.15F, 0.6F, 1.15F, 1.15F), Wear.box(Wear.GREEN, 0.5F, -1.1F, -1.1F, 0.66F, -0.7F, 0), Wear.box(Wear.RED, 0.5F, -1.1F, 0, 0.66F, -0.7F, 1.1F));
        ModelPart needle = at(f[0], f[1] + 0.5F, f[2], Wear.box(Wear.COAL, 0.6F, -1.35F, -0.14F, 0.78F, 0.3F, 0.14F));
        return new Live(onLeft(face, needle), (c, age) -> needle.xRot = (c.status() == CoglingStatus.CRANKING || c.status() == CoglingStatus.WORKING ? -0.7F : 0.5F) + 0.12F * Mth.sin(age * 0.3F));
    }

    /** A glass tube along the arm. */
    private static Wear thermometer(CoglingModel m) {
        float[] f = forearm(m, 1.5F);
        return onLeft(at(f[0], f[1], f[2], Wear.box(Wear.COPPER, -0.05F, -2.3F, -0.7F, 0.3F, 2, 0.7F), Wear.box(Wear.GLASS, 0.25F, -2, -0.4F, 0.75F, 1.4F, 0.4F), Wear.box(Wear.RED, 0.3F, -0.7F, -0.2F, 0.85F, 1.5F, 0.2F), Wear.box(Wear.RED, 0.2F, 1.1F, -0.6F, 1, 2.1F, 0.6F)));
    }
}
