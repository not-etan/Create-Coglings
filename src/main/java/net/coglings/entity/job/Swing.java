package net.coglings.entity.job;

import net.coglings.Talent;
import net.coglings.entity.Cogling;

/** IN_THE_SWING: whoever works on without a break gets quicker with every blow, and starts over after a pause. */
final class Swing {
    private static final int BREAK = 120, MOST = 16;
    private final Cogling c;
    private int blows;
    private long last;

    Swing(Cogling c) { this.c = c; }

    void blow() {
        long now = c.level().getGameTime();
        blows = now - last > BREAK ? 1 : Math.min(MOST, blows + 1);
        last = now;
    }

    /** So long instead. */
    int time(int ticks) {
        if (!c.knows(Talent.IN_THE_SWING) || c.level().getGameTime() - last > BREAK) return ticks;
        return Math.max(4, (int) (ticks * (1 - 0.45 * blows / MOST)));
    }
}
