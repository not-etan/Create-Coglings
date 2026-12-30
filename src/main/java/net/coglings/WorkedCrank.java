package net.coglings;

/** Added to Create's Hand Crank: knows whether a Cogling is turning it, which makes it stronger than a player's arm would, and how fast. */
public interface WorkedCrank {
    /** To be called again at least every 10 ticks while the work goes on. */
    void coglings$setWorked(int rpm);
}
