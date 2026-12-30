package net.coglings.entity;

/** Client only: the small noises that go with what can be seen of a Cogling anyway. Each client makes them up by itself. */
public final class Murmur {
    /** Below this share of its spring it can be heard ticking. That is where it starts to look for a dock. */
    private static final float LOW = 0.2F;
    /** Ticks between two ticks of a spring that is just low, and of one that is nearly done. */
    private static final int QUICK = 12, SLOW = 40;
    private static final int EBBS = 100, CALM = 200, SELDOM = 800, WIND_EVERY = 20;
    private float wound = -1;
    private int ebbing, rising, calm, nextIdle = -1, nextTick;
    private boolean tock;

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

        calm = awake && !c.isPlaying() && switch (s) { case IDLE, NOTHING, RESTING, STANDBY, AT_EASE -> true; default -> false; } ? calm + 1 : 0;
        if (nextIdle < 0) nextIdle = now + c.getRandom().nextInt(2 * SELDOM);
        if (calm >= CALM && now >= nextIdle) {
            Noise.ear.hear(c, Noise.IDLE);
            nextIdle = now + SELDOM + c.getRandom().nextInt(2 * SELDOM);
        }
    }

    /** Its turn among the few that may tick: the next tick or tock, if it is time for one. */
    public void beat(Cogling c) {
        if (c.tickCount < nextTick) return;
        nextTick = c.tickCount + Math.round(SLOW + (QUICK - SLOW) * Math.min(1, c.wound() / LOW));
        Noise.ear.hear(c, tock ? Noise.TOCK : Noise.TICK);
        tock = !tock;
    }
}
