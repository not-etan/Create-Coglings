package net.coglings.entity;

import net.minecraft.util.Mth;

/** Client only: the small noises that go with what can be seen of a Cogling anyway. Each client makes them up by itself. */
public final class Murmur {
    /** Below this share of its spring it can be heard ticking. That is where it starts to look for a dock. */
    private static final float LOW = 0.2F;
    /** Ticks between two ticks of a spring that is just low, and of one that is nearly done. */
    private static final int QUICK = 12, SLOW = 40;
    private static final int EBBS = 100, CALM = 200, SELDOM = 800, WIND_EVERY = 20;
    /** A head that has come round this far, in degrees, and then stands still. */
    private static final float TURNED = 40;
    /** How far the legs' swing goes, see CoglingModel, until the same foot comes down again. With both feet it would be a rattle. */
    private static final float STRIDE = Mth.TWO_PI / 1.5F;
    private float wound = -1;
    private int ebbing, rising, calm, nextIdle = -1, nextTick;
    private boolean tock;
    private int foot;
    private float facing = Float.NaN;

    void tick(Cogling c) {
        int now = c.tickCount;
        CoglingStatus s = c.status();
        float w = c.wound();
        if (wound >= 0 && w < wound) ebbing = EBBS;
        else if (ebbing > 0) ebbing--;
        if (wound >= 0 && w > wound) rising = WIND_EVERY;
        else if (rising > 0) rising--;
        wound = w;
        boolean awake = w > 0 && s != CoglingStatus.UNWOUND && s != CoglingStatus.PAUSED;

        if (s == CoglingStatus.DOCKED) {
            if (rising > 0 && (now + c.getId()) % WIND_EVERY == 0) Noise.ear.hear(c, Noise.DOCK_WIND);
        } else if (awake && w <= LOW && ebbing > 0) Noise.ear.ticks(c); // one that stands around doesn't use its spring, and is quiet

        calm = awake && !c.isPlaying() && switch (s) { case IDLE, NOTHING, RESTING, STANDBY, AT_EASE, OFF_SHIFT -> true; default -> false; } ? calm + 1 : 0;
        if (nextIdle < 0) nextIdle = now + c.getRandom().nextInt(2 * SELDOM);
        if (calm >= CALM && now >= nextIdle) {
            Noise.ear.hear(c, Noise.IDLE);
            nextIdle = now + SELDOM + c.getRandom().nextInt(2 * SELDOM);
        }
        feet(c);
        head(c, awake);
    }

    /** In step with the legs that can be seen. Whoever is carried along by a ship or a cart doesn't move them. */
    private void feet(Cogling c) {
        int f = Mth.floor(c.walkAnimation.position() / STRIDE - 0.25F);
        boolean walks = c.onGround() && !c.isPassenger() && !c.isInWater() && c.walkAnimation.speed() > 0.15F;
        if (walks) Noise.ear.walks(c, f != foot);
        foot = f;
    }

    /** It looks round at something while it stands. */
    private void head(Cogling c, boolean awake) {
        if (!awake || c.isPassenger() || c.walkAnimation.speed() > 0.05F || Float.isNaN(facing)) {
            facing = c.yHeadRot;
            return;
        }
        if (Math.abs(Mth.wrapDegrees(c.yHeadRot - c.yHeadRotO)) > 1 || Math.abs(Mth.wrapDegrees(c.yHeadRot - facing)) < TURNED) return;
        facing = c.yHeadRot;
        Noise.ear.hear(c, Noise.LOOK);
    }

    /** Its turn among the few that may tick: the next tick or tock, if it is time for one. */
    public void beat(Cogling c) {
        if (c.tickCount < nextTick) return;
        nextTick = c.tickCount + Math.round(SLOW + (QUICK - SLOW) * Math.min(1, c.wound() / LOW));
        Noise.ear.hear(c, tock ? Noise.TOCK : Noise.TICK);
        tock = !tock;
    }
}
