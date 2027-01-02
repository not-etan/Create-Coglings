package net.coglings;

/** Added to Create's Hand Crank: knows whether a Cogling is turning it, which makes it stronger than a player's arm would, and how fast. */
public interface WorkedCrank {
    /** To be called again at least every 10 ticks while the work goes on. */
    void coglings$setWorked(int rpm);
    /** How strong its arms are right now, 1 as usual. To be set after the speed; it ends with the work. */
    void coglings$setStrength(float times);
    /** Turns on for so many ticks without anybody, as fast and as strong as now. Ends at a redstone signal, or as soon as someone takes the handle. */
    void coglings$swing(int ticks);
    /** For how long it will still turn by itself. */
    int coglings$swinging();
}
