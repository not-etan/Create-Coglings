package net.coglings.entity.job;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;
import java.util.WeakHashMap;
import net.coglings.card.PointMode;
import net.coglings.card.WorkPoint;
import net.coglings.entity.Cogling;
import net.minecraft.core.BlockPos;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

/** What the crew has looked for in its chests in vain. An Outfitter who works out of the same chest makes it. Nothing is saved: whoever still lacks something says so again. */
final class Wishes {
    private static final int LASTS = 20 * 30;
    private record Key(BlockPos place, Item item) {}
    private record Wish(UUID owner, int count, long until) {}
    private static final Map<Level, Map<Key, Wish>> ALL = new WeakHashMap<>();

    private Wishes() {}

    /** So many of it are missing in the inventories on its card. */
    static void tell(Cogling c, Item what, int count) {
        Map<Key, Wish> m = ALL.computeIfAbsent(c.level(), l -> new HashMap<>());
        long now = c.level().getGameTime();
        if (m.size() > 256) m.values().removeIf(w -> w.until < now);
        for (WorkPoint p : c.workCard().points(PointMode.TAKE)) if (c.level().isLoaded(p.pos())) m.put(new Key(Crafting.place(c.level(), p), what), new Wish(c.getOwnerUUID(), count, now + LASTS));
    }

    /** What is missing at one place, for someone with the same owner. */
    static List<ItemStack> at(Cogling c, BlockPos place) {
        List<ItemStack> l = new ArrayList<>();
        long now = c.level().getGameTime();
        ALL.getOrDefault(c.level(), Map.of()).forEach((k, w) -> { if (k.place.equals(place) && w.until >= now && Objects.equals(w.owner, c.getOwnerUUID())) l.add(new ItemStack(k.item, Math.clamp(w.count, 1, k.item.getDefaultMaxStackSize()))); });
        return l;
    }

    /** It is being made. */
    static void done(Cogling c, BlockPos place, Item what) { ALL.getOrDefault(c.level(), Map.of()).remove(new Key(place, what)); }
}
