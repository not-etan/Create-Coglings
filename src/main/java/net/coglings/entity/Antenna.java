package net.coglings.entity;

import net.coglings.Upgrade;
import net.coglings.card.Job;

/** A Link Antenna: a Redstone Link that is on while its Cogling works. A guard's is on only while it fights. */
public final class Antenna extends Radio {
    /** It stays on this long after the last stroke of work, or a door would clap at every chest of a hauler. And how often it tells the Links around where it is now. */
    private static final int HOLD = 40, TELL = 20;
    private int left, power;

    Antenna(Cogling c) { super(c); }

    public boolean isSending() { return power > 0; }
    @Override protected boolean isWorn() { return c.has(Upgrade.ANTENNA); }

    void tick() {
        if (!join()) return;
        if (works()) left = HOLD;
        else if (left > 0) left--;
        int now = left > 0 ? 15 : 0;
        if (now == power && (now == 0 || c.tickCount % TELL != 0)) return;
        if (now != power) c.showSending(now > 0);
        power = now;
        tell();
    }

    private boolean works() {
        if (c.tension() <= 0 || c.isPaused() || c.isAtDock()) return false;
        CoglingStatus s = c.status();
        if (c.shownJob() == Job.GUARD) return s == CoglingStatus.FIGHTING;
        return switch (s) {
            case WORKING, CRANKING, STEERING, FIGHTING, FISHING, CONDUCTING, DRIVING -> true;
            case WALKING, ON_CHAIN, AT_LIFT, IN_LIFT -> c.hasJob();
            default -> false;
        };
    }

    @Override
    protected void silence() {
        if (power > 0) c.showSending(false);
        power = left = 0;
    }

    @Override public int getTransmittedStrength() { return power; }
    @Override public void setReceivedStrength(int strength) {}
    @Override public boolean isListening() { return false; }
}
