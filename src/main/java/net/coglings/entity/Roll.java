package net.coglings.entity;

import java.util.Arrays;
import java.util.UUID;
import javax.annotation.Nullable;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.FloatTag;
import net.minecraft.nbt.Tag;

/** What an operator with a specialty has decided for each machine of a card by itself, instead of for all of them at once. The whole crew with that card keeps to it. */
public final class Roll {
    /** All the way at the second setting. 0 is the first one, and in between is for dials that slide. */
    public static final int LOW = 4;
    private static final int FORGET = 60;
    private int[] level = {};
    private long[] since = {};
    private long ruled = Long.MIN_VALUE / 2, changed = Long.MIN_VALUE;
    @Nullable private UUID by;
    /** How much load has gone from the shafts with each machine. */
    private float[] load = {};
    /** For one that counts signals: the machine whose turn it is, the one that was called last, both from 1, and whether the signal is on. */
    public int turn, called;
    public boolean high;

    /** Whether someone still looks after it. */
    public boolean isRuled(long now) { return now - ruled < FORGET; }

    /** One of a crew does the thinking. Returns whether it is this one. */
    public boolean rule(long now, UUID who, int machines) {
        if (!who.equals(by) && isRuled(now)) return false;
        by = who;
        ruled = now;
        if (level.length != machines) {
            level = Arrays.copyOf(level, machines);
            since = new long[machines];
            load = Arrays.copyOf(load, machines);
            Arrays.fill(since, Long.MIN_VALUE);
            changed = now;
        }
        return true;
    }

    public int level(int i) { return i >= 0 && i < level.length ? level[i] : 0; }
    public long since(int i) { return i >= 0 && i < since.length ? since[i] : Long.MIN_VALUE; }
    public long changed() { return changed; }
    public float load(int i) { return i >= 0 && i < load.length ? load[i] : 0; }
    public void load(int i, float to) { if (i >= 0 && i < load.length) load[i] = Math.max(0, to); }
    public int machines() { return level.length; }

    /** @param known it was like that before, nothing has to be pressed for it */
    public void set(int i, int to, long now, boolean known) {
        if (level(i) == to || i >= level.length) return;
        level[i] = to;
        if (!known) since[i] = now;
        changed = now;
    }

    public int lowered() {
        int n = 0;
        for (int l : level) if (l > 0) n++;
        return n;
    }

    public CompoundTag save() {
        CompoundTag t = new CompoundTag();
        t.putIntArray("Levels", level);
        ListTag l = new ListTag();
        for (float f : load) l.add(FloatTag.valueOf(f));
        t.put("Loads", l);
        t.putInt("Turn", turn);
        t.putInt("Called", called);
        t.putBoolean("High", high);
        return t;
    }

    /** After a restart, if nobody of the crew was there first. */
    public void load(CompoundTag t) {
        if (ruled > 0) return;
        level = t.getIntArray("Levels");
        since = new long[level.length];
        Arrays.fill(since, Long.MIN_VALUE);
        load = new float[level.length];
        turn = Math.max(0, t.getInt("Turn"));
        called = t.getInt("Called");
        high = t.getBoolean("High");
        ListTag l = t.getList("Loads", Tag.TAG_FLOAT);
        for (int i = 0; i < l.size() && i < load.length; i++) load[i] = l.getFloat(i);
    }
}
