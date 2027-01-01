package net.coglings.entity;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import java.util.WeakHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;

/** Lets one Cogling at a time use a crank or a dock. A claim lapses by itself when its owner stops renewing it. */
public final class Claims {
    private static final int LIFETIME = 40;
    private record Claim(UUID owner, long until, @javax.annotation.Nullable Integer waiting) {}
    /** The claims of one world, and when those that had lapsed were last cleared out. */
    private static final class Book extends HashMap<BlockPos, Claim> { long tidied; }
    private static final Map<Level, Book> CLAIMS = new WeakHashMap<>();

    private Claims() {}

    /** Keeps a place to wait at. It gives way to a Cogling with another card that has something to do there; those with the same card spread out. */
    public static boolean wait(Level level, BlockPos pos, UUID who, int card) {
        Map<BlockPos, Claim> m = CLAIMS.get(level);
        Claim c = m == null ? null : m.get(pos);
        if (c != null && !c.owner.equals(who) && c.until >= level.getGameTime()) return false;
        put(level, pos, new Claim(who, level.getGameTime() + LIFETIME, card));
        return true;
    }

    /** For work: also takes a place at which someone with another card is only waiting. */
    public static boolean claim(Level level, BlockPos pos, UUID who, int card) {
        Map<BlockPos, Claim> m = CLAIMS.get(level);
        Claim c = m == null ? null : m.get(pos);
        if (c != null && c.waiting != null && c.waiting != card) m.remove(pos);
        return claim(level, pos, who);
    }

    public static boolean isFree(Level level, BlockPos pos, UUID who) {
        Map<BlockPos, Claim> m = CLAIMS.get(level);
        Claim c = m == null ? null : m.get(pos);
        return c == null || c.owner.equals(who) || c.until < level.getGameTime();
    }

    public static boolean claim(Level level, BlockPos pos, UUID who) {
        if (!isFree(level, pos, who)) return false;
        put(level, pos, new Claim(who, level.getGameTime() + LIFETIME, null));
        return true;
    }

    private static void put(Level level, BlockPos pos, Claim claim) {
        Book m = CLAIMS.computeIfAbsent(level, l -> new Book());
        long now = level.getGameTime();
        // Every Cogling renews its claim every tick. Going through them all each time took over a third of the server's time with a thousand at their cranks.
        if (m.size() > 64 && (now - m.tidied >= LIFETIME || now < m.tidied)) {
            m.tidied = now;
            m.values().removeIf(c -> c.until < now);
        }
        m.put(pos.immutable(), claim);
    }

    public static void release(Level level, BlockPos pos, UUID who) {
        Map<BlockPos, Claim> m = CLAIMS.get(level);
        Claim c = m == null ? null : m.get(pos);
        if (c != null && c.owner.equals(who)) m.remove(pos);
    }
}
