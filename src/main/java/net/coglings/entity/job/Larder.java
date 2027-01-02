package net.coglings.entity.job;

import com.simibubi.create.content.logistics.BigItemStack;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import net.coglings.Talent;
import net.coglings.entity.Cogling;
import net.coglings.order.Cookbook;
import net.coglings.order.Dishes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.world.item.ItemStack;

/** A Recipe Box: what guests have ordered, or taken out of the pantry by themselves, is cooked ahead, so that it is there the next time. */
final class Larder {
    private static final int KNOWN = 6, GOAL = 16, FORGOTTEN = 3 * 24000, PLENTY = 64, EVERY = 1200, MENU = 12, DISH = 4, DAY = 24000;
    /** How much of everything it leaves for others. */
    static final int LEAVES = 8;
    private record Favourite(ItemStack what, long seen) {}

    private final HaulJob job;
    private final Cogling c;
    /** The last one comes first. */
    private final List<Favourite> favourites = new ArrayList<>();
    private List<BigItemStack> before = List.of();
    /** What it could cook the last time it thought about that, which takes a while. */
    private List<ItemStack> ideas = List.of();
    private long thought = -EVERY, day = -1;
    private ItemStack special = ItemStack.EMPTY;

    Larder(HaulJob job, Cogling c) {
        this.job = job;
        this.c = c;
    }

    void remember(ItemStack what) {
        favourites.removeIf(f -> ItemStack.isSameItemSameComponents(f.what, what));
        favourites.add(0, new Favourite(what.copyWithCount(1), c.level().getGameTime()));
        if (favourites.size() > KNOWN) favourites.remove(KNOWN);
    }

    private static int count(List<BigItemStack> stock, ItemStack what) {
        int n = 0;
        for (BigItemStack b : stock) if (ItemStack.isSameItemSameComponents(b.stack, what)) n += b.count;
        return n;
    }

    /** What to make next, the most urgent first. @param stock all that is in the pantry, @param can what it could make of it */
    List<Crafting.Wish> wishes(List<BigItemStack> stock, java.util.function.Supplier<List<ItemStack>> can, int shelf) {
        List<Crafting.Wish> l = new ArrayList<>();
        long now = c.level().getGameTime();
        for (BigItemStack b : before) if (count(stock, b.stack) < b.count && !Cookbook.of(c.level()).making(b.stack).isEmpty()) remember(b.stack);
        before = stock.stream().filter(b -> Dishes.is(b.stack)).map(b -> new BigItemStack(b.stack.copyWithCount(1), b.count)).toList();
        if (shelf < 0) return l;
        favourites.removeIf(f -> now - f.seen > FORGOTTEN || now < f.seen);
        int goal = c.knows(Talent.NIGHT_SHIFT) && c.level().isNight() ? 2 * GOAL : GOAL;
        for (Favourite f : favourites) {
            int there = count(stock, f.what);
            if (2 * there <= goal) l.add(new Crafting.Wish(f.what, goal - there, shelf));
        }
        boolean menu = c.knows(Talent.FULL_MENU), uses = c.knows(Talent.USE_IT_UP), daily = c.knows(Talent.DISH_OF_THE_DAY);
        if (!menu && !uses && !daily) return l;
        if (now - thought >= EVERY || now < thought) {
            thought = now;
            ideas = can.get();
        }
        if (daily && special(stock) instanceof ItemStack s) l.add(new Crafting.Wish(s, DISH, shelf));
        if (uses && plenty(stock) instanceof ItemStack s) l.add(new Crafting.Wish(s, LEAVES, shelf));
        if (menu) {
            int kinds = 0;
            for (ItemStack s : ideas) if (kinds++ < MENU && count(stock, s) == 0) l.add(new Crafting.Wish(s, 1, shelf));
        }
        return l;
    }

    /** Once a day something that nobody has asked for lately. */
    private ItemStack special(List<BigItemStack> stock) {
        long today = c.level().getDayTime() / DAY;
        if (today != day) {
            List<ItemStack> news = ideas.stream().filter(s -> count(stock, s) == 0 && favourites.stream().noneMatch(f -> f.what.is(s.getItem())) && !s.is(special.getItem())).toList();
            if (news.isEmpty()) return null;
            special = news.get(c.getRandom().nextInt(news.size())).copyWithCount(1);
            day = today;
        }
        return special.isEmpty() || cooked == day ? null : special;
    }

    private long cooked = -1;

    /** Something is done. */
    void made(ItemStack what) {
        if (ItemStack.isSameItem(what, special)) cooked = day;
        before = List.of(); // what it brings isn't there yet, what it took isn't a guest's doing
    }

    /** A dish for what there is most of, as long as there isn't plenty of that, too. */
    private ItemStack plenty(List<BigItemStack> stock) {
        Cookbook book = Cookbook.of(c.level());
        for (BigItemStack b : stock.stream().filter(b -> b.count >= PLENTY).sorted(Comparator.comparingInt((BigItemStack b) -> -b.count)).limit(4).toList())
            for (ItemStack s : ideas) if (!ItemStack.isSameItem(s, b.stack) && count(stock, s) < 2 * GOAL && book.making(s).stream().anyMatch(e -> e.in().stream().anyMatch(i -> !i.isEmpty() && i.test(b.stack)))) return s;
        return null;
    }

    void save(CompoundTag t) {
        ListTag l = new ListTag();
        for (Favourite f : favourites) {
            CompoundTag o = new CompoundTag();
            o.put("What", f.what.save(c.registryAccess()));
            o.putLong("Seen", f.seen);
            l.add(o);
        }
        if (!l.isEmpty()) t.put("Favourites", l);
        if (day >= 0) {
            t.putLong("Day", day);
            t.putLong("Cooked", cooked);
            if (!special.isEmpty()) t.put("Special", special.save(c.registryAccess()));
        }
    }

    void load(CompoundTag t) {
        favourites.clear();
        for (Tag x : t.getList("Favourites", Tag.TAG_COMPOUND)) ItemStack.parse(c.registryAccess(), ((CompoundTag) x).getCompound("What")).ifPresent(s -> favourites.add(new Favourite(s, ((CompoundTag) x).getLong("Seen"))));
        if (!t.contains("Day")) return;
        day = t.getLong("Day");
        cooked = t.getLong("Cooked");
        special = ItemStack.parseOptional(c.registryAccess(), t.getCompound("Special"));
    }
}
