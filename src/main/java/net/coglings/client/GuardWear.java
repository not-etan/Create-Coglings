package net.coglings.client;

import java.util.Map;
import java.util.function.Function;
import net.coglings.Specialty;
import net.coglings.client.model.CoglingModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.core.Direction;

/** What makes a specialist of a guard or a spudslinger, as far as it shows. */
final class GuardWear {
    private GuardWear() {}

    static void add(Map<Specialty, Function<CoglingModel, Wear>> to) {
        to.put(Specialty.BULWARK, GuardWear::shield);
        to.put(Specialty.RAM_PLATE, m -> Wear.onArms(horn(m, true), horn(m, false)));
        to.put(Specialty.WHIRLIGIG, m -> Wear.onArms(fins(m, true), fins(m, false)));
        to.put(Specialty.LONG_BARREL, m -> leaning(-1.3F, Wear.box(Wear.BRASS, 0.15F, -0.75F, -3.4F, 1.65F, 0.75F, 3.4F), Wear.box(Wear.COPPER, -0.05F, -0.95F, -2.6F, 1.85F, 0.95F, -1.8F), Wear.box(Wear.COPPER, -0.05F, -0.95F, 1.6F, 1.85F, 0.95F, 2.4F), Wear.box(Wear.STEEL, 1.4F, -1.3F, -1.1F, 2.1F, -0.6F, 1.1F)));
        to.put(Specialty.WIDE_BARREL, m -> leaning(-1.1F, Wear.box(Wear.BRASS, 0.3F, -0.6F, -2, 1.5F, 0.6F, -0.6F), Wear.box(Wear.ANDESITE, 0.15F, -0.9F, -0.7F, 1.95F, 0.9F, 0.5F), Wear.box(Wear.ANDESITE, 0.05F, -1.3F, 0.4F, 2.45F, 1.3F, 1.4F), Wear.box(Wear.COPPER, -0.05F, -1.7F, 1.3F, 2.9F, 1.7F, 2)));
        to.put(Specialty.GLUE_POT, m -> leaning(0, Wear.box(Wear.GLUE, 0.25F, -0.4F, -0.9F, 2.05F, 1.7F, 0.9F), Wear.box(Wear.GLASS, 0.14F, -0.85F, -1.01F, 2.16F, 0, 1.01F), Wear.box(Wear.BRASS, 0, -1.3F, -1.15F, 2.3F, -0.75F, 1.15F), Wear.box(Wear.WOOD, 1, -2.6F, -0.2F, 1.4F, -1.2F, 0.2F), Wear.box(Wear.BRASS, 0, 1.55F, -1.05F, 2.2F, 1.95F, 1.05F)));
    }

    /** A length of pipe, a funnel, a jar. */
    private static Wear leaning(float turned, ModelPart.Cube... of) {
        ModelPart p = Fit.part(of);
        p.xRot = turned;
        return Wear.atHip(p);
    }

    /** On the outside of the left forearm, its middle where the arm is straight. */
    private static Wear shield(CoglingModel m) {
        float[] left = m.bounds(m.arm(false));
        float mid = left[1] + (left[4] - left[1]) * 0.66F, r = 2.7F;
        float[] at = m.made == null ? left : m.slice(m.arm(false), mid - 0.8F, mid + 0.8F);
        float out = at[3] + 0.1F, z = (at[2] + at[5]) / 2;
        return Wear.onArms(null, Fit.part(Fit.box(0, 48, 1, 8, 8, out, mid - r, z - r, out + 0.45F, mid + r, z + r, Direction.WEST, Direction.EAST), Wear.box(Wear.STEEL, out - 0.05F, mid - 0.36F * r, z - r + 0.05F, out + 0.4F, mid + 0.36F * r, z + r - 0.05F), Wear.box(Wear.STEEL, out - 0.04F, mid - r + 0.05F, z - 0.36F * r, out + 0.41F, mid + r - 0.05F, z + 0.36F * r),
            Wear.box(Wear.STEEL, out + 0.3F, mid - 0.7F, z - 0.7F, out + 0.85F, mid + 0.7F, z + 0.7F)));
    }

    /** On the front of a shoulder plate, bent upwards. */
    private static ModelPart horn(CoglingModel m, boolean right) {
        float[] a = m.bounds(m.arm(right));
        float up = a[1], d = right ? -1 : 1;
        float[] s = m.made == null ? a : m.slice(m.arm(right), up, up + 1.6F);
        float x = (s[0] + s[3]) / 2 + d * 0.25F, front = s[2] - 0.4F;
        return Fit.part(Wear.box(Wear.STEEL, x - 0.6F, up - 0.2F, front - 1.1F, x + 0.6F, up + 1, front + 0.1F), Wear.box(Wear.STEEL, x - 0.42F, up - 0.75F, front - 2, x + 0.42F, up + 0.25F, front - 0.9F), Wear.box(Wear.STEEL, x - 0.24F, up - 1.4F, front - 2.55F, x + 0.24F, up - 0.4F, front - 1.75F));
    }

    /** Blades on the outside of a forearm. */
    private static ModelPart fins(CoglingModel m, boolean right) {
        float[] a = m.bounds(m.arm(right));
        float y = a[1] + (a[4] - a[1]) * 0.62F, d = right ? -1 : 1;
        float[] w = m.made == null ? a : m.slice(m.arm(right), y - 0.8F, y + 0.8F);
        float from = right ? w[0] : w[3], c = (w[2] + w[5]) / 2;
        return Fit.part(side(Wear.BRASS, d, from - 0.1F * d, 0.35F, y - 1, y + 1, c - 0.9F, c + 0.9F), side(Wear.STEEL, d, from, 2.3F, y - 0.75F, y + 0.75F, c - 0.17F, c + 0.17F), side(Wear.STEEL, d, from, 3.1F, y - 0.35F, y + 0.35F, c - 0.16F, c + 0.16F));
    }

    /** A box that sticks out so far from one side of an arm. */
    private static ModelPart.Cube side(int of, float d, float from, float out, float y0, float y1, float z0, float z1) { return Wear.box(of, Math.min(from, from + d * out), y0, z0, Math.max(from, from + d * out), y1, z1); }
}
