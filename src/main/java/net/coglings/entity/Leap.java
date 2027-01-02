package net.coglings.entity;

import javax.annotation.Nullable;
import net.coglings.CoglingsConfig;
import net.coglings.Upgrade;
import net.coglings.ships.Ships;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.world.level.pathfinder.Node;
import net.minecraft.world.level.pathfinder.Path;
import net.minecraft.world.phys.Vec3;

/**
 * Spring Heels: a leap onto a ledge, or over a fence. The way finder puts two places after each other that lie too far apart for a step ({@link Paths#leaps}),
 * and here the body flies from one to the other on an arc that is worked out beforehand, so that it always clears what it was meant to.
 */
final class Leap {
    /** Ticks it crouches, and how much room it leaves over an edge. */
    private static final int CROUCH = 5;
    private static final double OVER = 0.25;
    private static final int LATE = 12;
    private final Cogling c;
    /** In the measure of the ground, or of the ship it is on. */
    @Nullable private Vec3 from, to;
    private boolean ledge;
    private double high;
    private int age, time;

    Leap(Cogling c) { this.c = c; }

    boolean isOn() { return to != null; }

    private Vec3 here() {
        Vec3 deck = c.travel().side() == null ? null : Ships.aboard(c.level(), c.travel().side(), c.position());
        return deck == null ? c.position() : deck;
    }

    /** Every tick before it is moved, on the server. True while it is in a leap: then nothing else moves it. */
    boolean move() {
        if (to == null && !begins()) return false;
        if (!c.has(Upgrade.HEELS) || c.isPassenger() || c.isInWater() || !c.isAlive()) return end();
        Vec3 at = here(), want;
        if (++age <= CROUCH) { // to the middle of the block it leaps from
            want = new Vec3(Mth.clamp(from.x - at.x, -0.1, 0.1), 0, Mth.clamp(from.z - at.z, -0.1, 0.1));
            if (age == CROUCH) start();
            set(want.add(0, -0.05, 0), at);
            return true;
        }
        int t = age - CROUCH;
        if (t > time + LATE || t > time / 2 && c.onGround() || t > 3 && at.distanceToSqr(place(t - 1)) > 2) return end();
        want = t <= time ? place(t).subtract(at) : new Vec3(0, -0.3, 0);
        set(new Vec3(Mth.clamp(want.x, -0.5, 0.5), Mth.clamp(want.y, -0.9, 1.1), Mth.clamp(want.z, -0.5, 0.5)), at);
        c.fallDistance = 0;
        return true;
    }

    private void set(Vec3 v, Vec3 at) { c.setDeltaMovement(c.travel().side() == null ? v : Ships.turned(c.level(), BlockPos.containing(at), v)); }

    private boolean end() {
        from = to = null;
        c.setDeltaMovement(Vec3.ZERO);
        return false;
    }

    /** Where it should be after so many ticks in the air. */
    private Vec3 place(int t) {
        double u = Math.min(1, t / (double) time);
        if (!ledge) return new Vec3(Mth.lerp(u, from.x, to.x), from.y + (to.y - from.y) * u + 4 * high * u * (1 - u), Mth.lerp(u, from.z, to.z));
        double rise = 0.62; // straight up along the wall, then over its edge
        if (u < rise) {
            double r = 1 - u / rise;
            return new Vec3(from.x, from.y + high * (1 - r * r), from.z);
        }
        double v = (u - rise) / (1 - rise);
        return new Vec3(Mth.lerp(v, from.x, to.x), from.y + high - (high - to.y + from.y) * v * v, Mth.lerp(v, from.z, to.z));
    }

    /** Its next step is one that nobody can walk. */
    private boolean begins() {
        if (!c.has(Upgrade.HEELS) || !c.onGround() || c.isPassenger() || c.getNavigation().isDone()) return false;
        Path path = c.getNavigation().getPath();
        int next = path == null ? 0 : path.getNextNodeIndex();
        if (next == 0 || path.isDone()) return false;
        Node a = path.getNode(next - 1), b = path.getNode(next);
        int far = Math.abs(a.x - b.x) + Math.abs(a.z - b.z), up = b.y - a.y;
        if (!(far == 1 && up >= 2 || far == 2 && (a.x == b.x || a.z == b.z))) return false;
        Vec3 at = here();
        if (Math.abs(at.x - a.x - 0.5) > 0.6 || Math.abs(at.z - a.z - 0.5) > 0.6 || Math.abs(at.y - a.y) > 1) return false;
        from = new Vec3(a.x + 0.5, at.y, a.z + 0.5);
        to = new Vec3(b.x + 0.5, b.y, b.z + 0.5);
        ledge = far == 1;
        double edge = ledge ? to.y - from.y : Paths.hurdle(c.level(), new BlockPos((a.x + b.x) / 2, a.y, (a.z + b.z) / 2)) - from.y;
        high = ledge ? edge + OVER : (edge + OVER) / 0.8;
        time = Mth.ceil(ledge ? 9 + 3 * edge : 8 + 2.5 * edge);
        age = 0;
        c.crouch();
        Vec3 look = to.subtract(from);
        if (c.travel().side() != null) look = Ships.turned(c.level(), BlockPos.containing(at), look);
        c.faceYaw((float) (Mth.atan2(look.z, look.x) * Mth.RAD_TO_DEG) - 90);
        return true;
    }

    private void start() {
        c.spend(CoglingsConfig.HEELS_COST.get());
        c.playSound(SoundEvents.SLIME_BLOCK_FALL, 0.25F, 1.7F);
        if (c.level() instanceof ServerLevel s) s.sendParticles(ParticleTypes.CLOUD, c.getX(), c.getY() + 0.05, c.getZ(), 4, 0.15, 0, 0.15, 0.01);
    }
}
