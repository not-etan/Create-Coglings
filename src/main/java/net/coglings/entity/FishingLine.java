package net.coglings.entity;

import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;

/** The line of a Cogling that fishes, as it is drawn. Client only: the server just says which water the float is in. */
public final class FishingLine {
    private static final float OUT = 0.12F, IN = 0.2F, FLING = 0.07F, BITE = 0.09F;
    private final Cogling c;
    /** Where the float is, or was until it was pulled out. */
    @Nullable private Vec3 end;
    private float out, outO, fling, flingO, bite, biteO;

    FishingLine(Cogling c) { this.c = c; }

    void tick() {
        outO = out;
        flingO = fling;
        biteO = bite;
        fling = Math.max(0, fling - FLING);
        bite = Math.max(0, bite - BITE);
        BlockPos b = c.bobber();
        if (b != null) {
            end = new Vec3(b.getX() + 0.5, b.getY() + 0.86, b.getZ() + 0.5);
            if (fling < 0.55F) out = Math.min(1, out + OUT); // it leaves the rod on the way forward
        } else {
            out = Math.max(0, out - IN);
            if (out == 0 && outO == 0) end = null;
        }
    }

    void flung() { fling = flingO = 1; }
    void bit() { bite = biteO = 1; }

    /** Null while nothing is in the water. */
    @Nullable public Vec3 end() { return end; }
    public boolean isOut() { return end != null && out > 0; }

    /** From 1 at the start of the movement to 0. */
    public float fling(float pt) { return Mth.lerp(pt, flingO, fling); }

    /** The float, on its way from the tip of the rod or bobbing on the water. */
    public Vec3 at(Vec3 tip, float pt) {
        if (end == null) return tip;
        float t = Mth.lerp(pt, outO, out), dip = Mth.sin(Mth.lerp(pt, biteO, bite) * Mth.PI * 3);
        double bob = t < 1 ? 0 : 0.025 * Mth.sin((c.tickCount + pt) * 0.13F) - 0.16 * Math.abs(dip) * (bite > 0 ? 1 : 0);
        return tip.lerp(end, t).add(0, 4 * t * (1 - t) * (0.3 + 0.12 * tip.distanceTo(end)) + bob, 0);
    }

    /** How far it hangs through: taut while something pulls on it. */
    public float slack(float pt) { return 0.16F * Mth.lerp(pt, outO, out) * (1 - Math.min(1, 2 * Mth.lerp(pt, biteO, bite))); }
}
