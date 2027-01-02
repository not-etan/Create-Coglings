package net.coglings.entity;

import net.coglings.CoglingsConfig;
import net.coglings.Specialty;
import net.coglings.Talent;
import net.coglings.Upgrade;
import net.coglings.record.Mood;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import javax.annotation.Nullable;

/**
 * How fast it walks, and what that takes out of its spring. Everything that makes it quicker meets here, so that together it never gets faster than the config allows.
 * In a party the pace is that of its player, and only the gears count there.
 */
public final class Stride {
    /** Each second under way makes a flywheel turn faster: it beats the gears from about 40 blocks on. A door or a mate in the way for less than a second doesn't slow it down. */
    private static final int STEP = 20, STOP = 20;
    private static final double EACH = 0.15, MOVES = 0.02;
    /** From this share of its winding on, a Hasty Spring is slow. */
    static final double HALF = 0.5;
    /** With a Racing Crank. */
    private static final double SPRINT = 1.5;
    private final Cogling c;
    /** Ticks under way, and ticks without getting on. */
    private int way, still;
    private double music = 1;
    /** On a rail, with Rail Rollers. */
    private boolean rolls;

    Stride(Cogling c) { this.c = c; }

    /** Every tick, on the server. */
    void tick() {
        if (c.has(Upgrade.FLYWHEEL) && !c.party().isIn()) {
            var v = c.getDeltaMovement();
            if (!c.getNavigation().isDone() && v.x * v.x + v.z * v.z > MOVES * MOVES) {
                still = 0;
                if (++way % STEP == 0 && turns(way - 1) < turns() && turns() >= CoglingsConfig.FLYWHEEL_SPEED.get() && c.level() instanceof ServerLevel s) s.sendParticles(ParticleTypes.CLOUD, c.getX(), c.getY() + 0.1, c.getZ(), 3, 0.15, 0, 0.15, 0.01); // at full speed
            } else if (way > 0 && ++still >= STOP) brake();
        } else way = 0;
        if (c.has(Upgrade.ROLLERS) && Rollers.rolls(c) != rolls) {
            rolls = !rolls;
            c.fitPace();
        }
        if (c.tickCount % 5 == 0) c.fitPace();
    }

    /** Whatever it does with its hands stops the wheel. */
    void brake() { way = still = 0; }

    /** Only lively music makes them quicker. */
    void setMusic(@Nullable Mood mood) { music = mood == Mood.LIVELY ? CoglingsConfig.LIVELY_SPEED.get() : 1; }

    private double turns() { return turns(way); }
    private static double turns(int way) { return Math.min(CoglingsConfig.FLYWHEEL_SPEED.get(), 1 + EACH * (way / STEP)); }

    private boolean isHasty() { return c.tension() > HALF * c.maxTension(); }
    /** What a Hasty Spring does to its walk and to the blows of a guard. */
    public double spring() { return !c.has(Upgrade.HASTY) ? 1 : isHasty() ? CoglingsConfig.HASTY_SPEED.get() : CoglingsConfig.HASTY_SLOW.get(); }

    private double plain() { return (c.has(Upgrade.GEARS) ? CoglingsConfig.GEARS_SPEED.get() : 1) * Math.max(c.pace().now(), c.is(Specialty.RACING_CRANK) && !c.party().isIn() ? SPRINT : 1); }

    /** How many times as fast as a plain one it walks. */
    public double haste() { return light() * (c.drags() ? c.knows(Talent.EASY_LOAD) ? 0.85 : 0.6 : 1) * (c.isHeavy() ? CoglingsConfig.BIG_SPEED.get() : 1); }
    /** The same with nothing to drag. */
    private double light() {
        return c.party().isIn() ? plain() : atMost(plain(), plain() * roll() * turns() * spring() * c.throttle().pace() * music);
    }

    /** What a tick on foot costs, as a share of what it costs a plain one. Speed from a wheel, a spring or lively music is paid for by the block. */
    public double cost() {
        if (c.party().isIn()) return 1;
        return (c.has(Upgrade.GEARS) ? CoglingsConfig.GEARS_COST.get() : 1) * extra() * c.throttle().pace(); // a valve is open or shut: each block costs as much more as it is faster
    }

    /** How much of its speed comes from a wheel, a spring, a valve or lively music. */
    public double extra() { return c.party().isIn() ? 1 : light() / atMost(plain(), plain() * roll()); }

    /** What wheels on a rail give costs nothing: that is what the rails are for. */
    private double roll() { return rolls && c.has(Upgrade.ROLLERS) ? CoglingsConfig.ROLLERS_SPEED.get() : 1; }

    /** What the gears alone do has always counted in full, however they are set. */
    private static double atMost(double plain, double all) { return Math.min(Math.max(plain, CoglingsConfig.FASTEST_WALK.get()), all); }
}
