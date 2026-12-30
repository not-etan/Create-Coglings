package net.coglings.music;

/** What a street organ has inside. The order is part of what is sent to clients. */
public enum Voice {
    /** Wooden flute pipes, two ranks a hair out of tune. */
    PIPE,
    /** The steel comb of a music box. */
    COMB,
    /** Brass reeds, like an accordion. */
    REED,
    /** Big stopped pipes. */
    BASS,
    /** Clockwork: the pitch only tells tick (high) from tock (low). */
    TICK,
    /** A small soft drum; the higher ones are a brush on its rim. */
    DRUM;

    private static final Voice[] VALUES = values();
    public static Voice byId(int i) { return VALUES[Math.floorMod(i, VALUES.length)]; }
}
