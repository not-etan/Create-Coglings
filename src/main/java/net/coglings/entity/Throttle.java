package net.coglings.entity;

import net.coglings.CoglingsConfig;
import net.coglings.Upgrade;
import net.minecraft.util.Mth;

/** A Throttle Valve: the signal of a Redstone Link says how fast its Cogling walks and cranks, from slow and thrifty to fast and dear. */
public final class Throttle extends Radio {
    /** No valve, or none that is tuned. */
    public static final int NONE = -1;
    private static final int FULL = 15, LISTEN = 20;
    private int heard;

    Throttle(Cogling c) { super(c); }

    @Override protected boolean isWorn() { return c.has(Upgrade.THROTTLE); }

    void tick() {
        if (!join()) {
            c.showThrottle(NONE);
            return;
        }
        if (c.tickCount % LISTEN == 0) tell(); // it may have come into reach of a Link, or out of it
        c.showThrottle(heard);
    }

    private boolean isOn() { return c.throttled() != NONE; }

    /** How many times as fast it walks. */
    double pace() { return isOn() ? Mth.lerp((double) heard / FULL, CoglingsConfig.THROTTLE_SLOW.get(), CoglingsConfig.THROTTLE_FAST.get()) : 1; }

    /** Without any signal there is no cranking at all. */
    public boolean isShut() { return isOn() && heard == 0; }
    /** As much of this speed as the signal allows. */
    public int of(int rpm) { return isOn() ? Math.max(1, Math.round((float) rpm * heard / FULL)) : rpm; }

    @Override protected void silence() { heard = 0; }
    @Override public int getTransmittedStrength() { return 0; }
    @Override public void setReceivedStrength(int strength) { heard = Mth.clamp(strength, 0, FULL); }
    @Override public boolean isListening() { return true; }
}
