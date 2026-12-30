package net.coglings.entity;

import java.util.List;

/**
 * The running order of a card that works "in order". One number says how far a crew is: 0 is everything off, n is everything on.
 * On counts up through the marks as they were made, off counts down through the same marks backwards. Losing the order half way therefore undoes just what was done.
 * One of these per order (Orders.Order), so a crew with copies of a card shares it. The place itself is not saved: after a restart start() finds it again from the machines and the logbook.
 */
public final class Steps {
    /** What a mark in the middle of the list is, seen from the running order. */
    public interface Step {
        /** Its machine is at the first setting (up) or the second one (down). A press counts as done once the logbook has it for this order; going down it has nothing to do. */
        boolean isDone(boolean up);
        /** False: nothing to do going that way, so it is passed without a pause (a press going down, a machine with only one setting going down, a checkpoint going down). */
        boolean hasWork(boolean up);
        /** A lookout in the middle of the list: not a machine, but "wait here until I say so". */
        default boolean isCheckpoint() { return false; }
        /** Its block is there, loaded and in reach. */
        default boolean isUsable() { return true; }
    }

    public enum Say { FINISHED, WORK, PAUSE, WAIT, STUCK }
    /** What to do now, and at which mark. */
    public record Now(Say say, int at) {}

    private int position;
    private boolean started;
    private boolean up;
    private long movedAt = Long.MIN_VALUE / 4;

    public int position() { return position; }
    public boolean isStarted() { return started; }

    /** After a restart or with a new card: behind the last machine that is already at its first setting. Presses and checkpoints before it are taken as done. */
    public void start(List<? extends Step> steps) {
        started = true;
        position = 0;
        for (int i = 0; i < steps.size(); i++) if (!steps.get(i).isCheckpoint() && steps.get(i).hasWork(false) && steps.get(i).isUsable() && steps.get(i).isDone(true)) position = i + 1;
    }

    /** Someone is moving something, so the pause begins now, and again as long as it takes. */
    public void moved(long now) { movedAt = now; }

    /** @param pause ticks between one machine and the next */
    public Now next(List<? extends Step> steps, boolean on, long now, int pause) {
        if (position > steps.size()) position = steps.size();
        up = on;
        while (up ? position < steps.size() : position > 0) {
            int at = up ? position : position - 1;
            Step s = steps.get(at);
            if (s.hasWork(up)) {
                // never on to the next one past a machine that is missing: that is what the order is for
                if (!s.isUsable()) return new Now(Say.STUCK, at);
                // what is done counts at once, or an order that ends in the pause would pass over it on the way back; a signal gets the pause to show what the machine did
                boolean rests = now - movedAt < pause;
                if (rests && s.isCheckpoint()) return new Now(Say.PAUSE, at);
                if (!s.isDone(up)) return new Now(rests ? Say.PAUSE : s.isCheckpoint() ? Say.WAIT : Say.WORK, at);
            }
            position += up ? 1 : -1;
        }
        return new Now(Say.FINISHED, -1);
    }

    /** Machines whose turn has come must stay where they are; the others are none of the crew's business yet. */
    public boolean mayRepair(int at) { return up ? at < position : at >= position; }
}
