package net.coglings.entity;

import java.util.UUID;
import javax.annotation.Nullable;
import net.coglings.ships.Ships;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/**
 * Client-side only: a Cogling aboard a ship is drawn at the angle of the deck. Its hitbox stays upright and where it is, so it walks, works and slides as before.
 * Seats are left out: Sable turns whoever sits on one.
 */
public final class Lean {
    private static final int HOLD = 5; // ticks: Sable can lose sight of who is aboard for a moment
    /** Leaning further than this, in the cosine of the angle, a ship lies on its side, and the wall that is now on top is the floor. */
    private static final float FLOOR = 0.6F;
    private float now, before;
    private int away;
    @Nullable private UUID ship;
    /** From upright to the deck as it was last drawn, and how far an upright box that stands on it holds its middle above it. */
    private Quaternionf swing = new Quaternionf();
    private double lift;

    void tick(Cogling c) {
        before = now;
        UUID under = Ships.under(c);
        if (under != null) {
            ship = under;
            away = 0;
        } else if (now == 0 || ++away > HOLD) {
            now = Math.max(0, now - 0.2F);
            return;
        }
        if (c.isPassenger() || c.tickCount < 10) before = now = 1; // when it gets up it is at that angle already
        else now = Math.min(1, now + 0.2F);
    }

    /** From upright to how it is drawn; null while it is off ships. */
    @Nullable
    public Quaternionf upright(Cogling c, float pt) {
        float t = on(pt);
        if (t == 0 || ship == null) return null;
        Quaternionf deck = Ships.drawnAs(c.level(), ship, pt);
        if (deck != null) look(deck, c.getBbWidth() / 2);
        return new Quaternionf().slerp(swing, t);
    }

    /** Down to the deck from where its box is. Only right after upright. */
    public Vec3 settle(float pt) {
        Vector3f down = swing.transform(new Vector3f(0, -1, 0)).mul((float) lift * on(pt));
        return new Vec3(down.x, down.y, down.z);
    }

    private float on(float pt) {
        float t = Mth.lerp(pt, before, now);
        return t * t * (3 - 2 * t);
    }

    private void look(Quaternionf deck, float half) {
        Vector3f sky = deck.invert(new Quaternionf()).transform(new Vector3f(0, 1, 0)), floor = new Vector3f(0, 1, 0);
        float x = Math.abs(sky.x), y = Math.abs(sky.y), z = Math.abs(sky.z);
        if (sky.y < FLOOR) {
            if (x > y && x > z) floor.set(Math.signum(sky.x), 0, 0);
            else if (z > y) floor.set(0, 0, Math.signum(sky.z));
            else if (sky.y < 0) floor.set(0, -1, 0);
        }
        lift = half * (x + y + z - Math.abs(floor.dot(sky)));
        deck.transform(floor);
        swing = new Quaternionf().rotationTo(0, 1, 0, floor.x, floor.y, floor.z);
    }
}
