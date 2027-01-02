package net.coglings.entity;

import java.util.HashMap;
import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;

/** The order that a lookout gave. A crew with copies of one card shares it, or one of them would undo what another one has just done. */
public final class Orders {
    private static final int QUIET = 12, LIMIT = 600;
    private record Key(BlockPos lookout, int card) {}
    private static final Map<Level, Map<Key, Order>> ORDERS = new WeakHashMap<>();

    private Orders() {}

    public static final class Order {
        private boolean on, next, waiting;
        private long since = Long.MIN_VALUE, begun, busyUntil, seen = Long.MIN_VALUE;
        private int signal, steady;
        /** How far the crew is with a card that works in order. */
        final Steps steps = new Steps();
        public Steps steps() { return steps; }
        private final Roll roll = new Roll();
        /** What was decided for each machine by itself. */
        public Roll roll() { return roll; }

        public boolean isOn() { return on; }
        /** When it was given. What was done before that doesn't count for it. */
        public long since() { return since; }
        public int signal() { return signal; }
        /** The signal once a second, for those who follow it. */
        public int steadySignal() { return steady; }

        /** Whether a crewmate has already listened in this tick. */
        public boolean isHeard(long now) { return now == seen; }
        public boolean isNew() { return seen == Long.MIN_VALUE; }
        /** Before the first word: the order goes on that was given then. */
        public void resume(long then) { since = then; }

        /** What the lookout says now. The first word after a restart is no new order. */
        public void hear(long now, int signal, boolean isOn, boolean inverted) {
            if (now == seen) return;
            boolean first = seen == Long.MIN_VALUE;
            seen = now;
            this.signal = signal;
            if (first || now % 20 == 0) steady = inverted ? 15 - signal : signal;
            if (first) {
                on = isOn;
                begun = now;
            } else if (isOn != (waiting ? next : on)) { // of the orders that come in during the work, only the newest counts
                waiting = isOn != on;
                next = isOn;
            }
            // an order that has begun is finished everywhere before the opposite one is looked at
            if (waiting && (now > busyUntil && now >= begun + QUIET || now > begun + LIMIT)) {
                on = next;
                since = begun = now; // not when the signal changed: what was finished since then still belonged to the order before
                waiting = false;
            }
        }

        /** Someone still has something to do for it. */
        public void busy(long now) { busyUntil = now + QUIET; }
    }

    public static Order of(Level level, BlockPos lookout, int card) {
        Map<Key, Order> m = ORDERS.computeIfAbsent(level, l -> new HashMap<>());
        long now = level.getGameTime();
        if (m.size() > 64) m.values().removeIf(o -> o.seen < now - 1200);
        return m.computeIfAbsent(new Key(lookout.immutable(), card), k -> new Order());
    }
}
