package net.coglings.entity;

import java.util.HashMap;
import java.util.Map;
import net.coglings.card.WorkCard;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.LongArrayTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.saveddata.SavedData;

/** What was done at a station last, and when, so that a crew with copies of one card does each round once. Saved, because a valve has to be turned back after a restart, too. */
public final class Logbook extends SavedData {
    /** "which" is 0 for the first setting or a press, 1 for the second setting. */
    public record Entry(long when, int which) {}
    private record Key(long pos, int card) {}
    public static final Entry NEVER = new Entry(Long.MIN_VALUE / 2, 1);
    private static final int MAX = 2048;
    private final Map<Key, Entry> entries = new HashMap<>();

    private static Logbook of(ServerLevel level) {
        return level.getDataStorage().computeIfAbsent(new SavedData.Factory<>(Logbook::new, Logbook::load), "create_coglings_logbook");
    }

    /** The card number is the same for all copies of a card: other cards may work the same machine at their own pace. */
    public static Entry last(ServerLevel level, BlockPos pos, int card) {
        return of(level).entries.getOrDefault(new Key(pos.asLong(), card), NEVER);
    }

    public static void write(ServerLevel level, BlockPos pos, int card, int which) {
        Logbook b = of(level);
        long now = level.getGameTime();
        if (b.entries.size() >= MAX) {
            long[] times = b.entries.values().stream().mapToLong(Entry::when).sorted().toArray();
            b.entries.values().removeIf(e -> e.when <= times[times.length / 2]);
        }
        b.entries.put(new Key(pos.asLong(), card), new Entry(now, which));
        b.setDirty();
    }

    /** The marks have moved with their ship: what was done there still counts. */
    public static void move(ServerLevel level, WorkCard from, WorkCard to) {
        if (from.points().size() != to.points().size()) return;
        Logbook b = of(level);
        int before = from.marks(), after = to.marks();
        for (int i = 0; i < from.points().size(); i++) {
            Entry e = b.entries.get(new Key(from.points().get(i).pos().asLong(), before));
            if (e == null) continue;
            b.entries.merge(new Key(to.points().get(i).pos().asLong(), after), e, (x, y) -> x.when() >= y.when() ? x : y); // it may have been here before
            b.setDirty();
        }
    }

    private static Logbook load(CompoundTag t, HolderLookup.Provider reg) {
        Logbook b = new Logbook();
        long[] l = t.getLongArray("Entries");
        for (int i = 0; i + 3 < l.length; i += 4) b.entries.put(new Key(l[i], (int) l[i + 1]), new Entry(l[i + 2], (int) l[i + 3]));
        return b;
    }

    @Override
    public CompoundTag save(CompoundTag t, HolderLookup.Provider reg) {
        long[] l = new long[entries.size() * 4];
        int i = 0;
        for (var e : entries.entrySet()) {
            l[i++] = e.getKey().pos;
            l[i++] = e.getKey().card;
            l[i++] = e.getValue().when;
            l[i++] = e.getValue().which;
        }
        t.put("Entries", new LongArrayTag(l));
        return t;
    }
}
