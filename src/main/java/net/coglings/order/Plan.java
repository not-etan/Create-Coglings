package net.coglings.order;

import com.simibubi.create.content.logistics.BigItemStack;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import net.coglings.order.Cookbook.Bench;
import net.coglings.order.Cookbook.Entry;
import net.minecraft.core.component.DataComponents;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.RecipeType;

/**
 * How to make something from what is in stock: backwards from the result, and whatever is missing on the way is made first, if that can be done. The pad shows it before anything is
 * ordered, and the Cogling works it out again after every round, from what is really there.
 */
public final class Plan {
    private static final int DEPTH = 8, BUDGET = 400, CHOICES = 8;

    /** One thing to do. What each place in the recipe gets, and the fuel for all of it. */
    public record Step(Entry entry, int times, List<List<BigItemStack>> picks, List<BigItemStack> fuel) {}

    private record Key(ItemStack s) {
        @Override public boolean equals(Object o) { return o instanceof Key k && ItemStack.isSameItemSameComponents(s, k.s); }
        @Override public int hashCode() { return ItemStack.hashItemAndComponents(s); }
    }

    private record Change(Key key, int by) {}

    private final Cookbook book;
    private final int benches;
    private final Map<Key, Integer> pool = new LinkedHashMap<>();
    private final List<Change> journal = new ArrayList<>();
    private final Set<Key> busy = new HashSet<>();
    private final Map<Key, Integer> stock = new LinkedHashMap<>();
    private int budget = BUDGET;
    public final List<Step> steps = new ArrayList<>();
    /** What there is neither enough of nor a way to make. Empty if the plan is good. */
    public final List<BigItemStack> missing = new ArrayList<>();
    /** What it takes out of the stock. */
    public final List<BigItemStack> used = new ArrayList<>();

    public Plan(Cookbook book, Collection<BigItemStack> stock, int benches, ItemStack target, int count) {
        this.book = book;
        this.benches = benches;
        Key goal = new Key(target.copyWithCount(1));
        for (BigItemStack s : stock) if (!s.stack.isEmpty() && !ItemStack.isSameItemSameComponents(s.stack, target) && isSpare(s.stack)) pool.merge(new Key(s.stack.copyWithCount(1)), Math.min(s.count, 1_000_000), Integer::sum);
        this.stock.putAll(pool);
        busy.add(goal);
        for (Entry e : book.making(target)) if (e.bench().isIn(benches) && attempt(e, times(e, count), 0, null)) {
            for (int j = 1; j < steps.size(); j++) if (joined(j)) j--;
            this.stock.forEach((k, n) -> { if (pool.getOrDefault(k, 0) < n) used.add(new BigItemStack(k.s, n - pool.getOrDefault(k, 0))); });
            return;
        }
        int tried = 0;
        for (Entry e : book.making(target)) if (e.bench().isIn(benches) && tried++ < 4) { // tell what it is that the best of them lacks
            List<BigItemStack> lacks = new ArrayList<>();
            int mark = journal.size();
            budget = BUDGET / 4;
            attempt(e, times(e, count), 0, lacks);
            undo(mark, 0);
            if (missing.isEmpty() || lacks.size() < missing.size()) {
                missing.clear();
                missing.addAll(lacks);
            }
        }
        if (missing.isEmpty()) missing.add(new BigItemStack(target.copyWithCount(1), count)); // no recipe at all
    }

    public boolean isGood() { return missing.isEmpty() && !steps.isEmpty(); }

    private static int times(Entry e, int n) { return (n + e.out().getCount() - 1) / e.out().getCount(); }

    /** Nobody wants their own sword in the furnace, or a box with things in it in a recipe. */
    private static boolean isSpare(ItemStack s) {
        return !s.isDamaged() && !s.isEnchanted() && !s.has(DataComponents.CUSTOM_NAME) && !(s.has(DataComponents.CONTAINER) && s.get(DataComponents.CONTAINER).nonEmptyItems().iterator().hasNext());
    }

    private void change(Key k, int by) {
        pool.merge(k, by, Integer::sum);
        journal.add(new Change(k, by));
    }

    private void undo(int mark, int stepsBefore) {
        while (journal.size() > mark) {
            Change c = journal.remove(journal.size() - 1);
            pool.merge(c.key, -c.by, Integer::sum);
        }
        while (steps.size() > stepsBefore) steps.remove(steps.size() - 1);
    }

    /** Works out one recipe with everything that has to come before it. With a list for what is missing it goes through to the end, whatever fails. */
    private boolean attempt(Entry e, int times, int depth, List<BigItemStack> lacks) {
        if (budget-- <= 0 || depth > DEPTH) return false;
        int mark = journal.size(), before = steps.size();
        Map<Ingredient, Integer> groups = new LinkedHashMap<>(); // the same thing in several places is made in one go
        for (Ingredient i : e.in()) if (!i.isEmpty()) groups.merge(i, times, Integer::sum);
        Map<Ingredient, List<BigItemStack>> got = new LinkedHashMap<>();
        for (var g : groups.entrySet()) {
            List<BigItemStack> l = take(g.getKey(), g.getValue(), e.bench(), depth, lacks);
            if (l == null && lacks == null) {
                undo(mark, before);
                return false;
            }
            got.put(g.getKey(), l == null ? new ArrayList<>() : l);
        }
        List<BigItemStack> fuel = e.bench().burns() ? fuel(e, times) : new ArrayList<>();
        if (fuel == null) {
            if (lacks == null) {
                undo(mark, before);
                return false;
            }
            lacks.add(new BigItemStack(new ItemStack(Items.COAL), Math.max(1, times / 8)));
        }
        if (lacks != null) return false;
        List<List<BigItemStack>> picks = new ArrayList<>();
        for (Ingredient i : e.in()) {
            List<BigItemStack> mine = new ArrayList<>();
            List<BigItemStack> from = got.get(i);
            for (int left = i.isEmpty() ? 0 : times; left > 0; ) {
                BigItemStack b = from.get(0);
                int n = Math.min(left, b.count);
                mine.add(new BigItemStack(b.stack, n));
                left -= n;
                b.count -= n;
                if (b.count == 0) from.remove(0);
                if (e.bench() == Bench.TABLE && b.stack.hasCraftingRemainingItem()) change(new Key(b.stack.getCraftingRemainingItem().copyWithCount(1)), n * Math.max(1, b.stack.getCraftingRemainingItem().getCount()));
            }
            picks.add(mine);
        }
        steps.add(new Step(e, times, picks, fuel));
        change(new Key(e.out().copyWithCount(1)), times * e.out().getCount());
        return true;
    }

    /** Does the same work in one go with an earlier step, unless it needs something that only comes after that. */
    private boolean joined(int later) {
        Step b = steps.get(later);
        for (int i = 0; i < later; i++) {
            Step a = steps.get(i);
            if (a.entry != b.entry) continue;
            for (Step between : steps.subList(i, later)) for (List<BigItemStack> l : b.picks) for (BigItemStack s : l) if (ItemStack.isSameItemSameComponents(s.stack, between.entry.out())) return false;
            List<BigItemStack> fuel = new ArrayList<>(a.fuel);
            if (!fuel.isEmpty()) {
                BigItemStack f = a.fuel.get(0), g = b.fuel.get(0);
                if (!ItemStack.isSameItemSameComponents(f.stack, g.stack)) return false;
                int n = fuelFor(a.entry, f.stack, a.times + b.times);
                change(new Key(f.stack), f.count + g.count - n);
                fuel = List.of(new BigItemStack(f.stack, n));
            }
            List<List<BigItemStack>> picks = new ArrayList<>();
            for (int k = 0; k < a.picks.size(); k++) {
                List<BigItemStack> l = new ArrayList<>(a.picks.get(k));
                l.addAll(b.picks.get(k));
                picks.add(l);
            }
            steps.set(i, new Step(a.entry, a.times + b.times, picks, fuel));
            steps.remove(later);
            return true;
        }
        return false;
    }

    /** So many of an ingredient, from stock as far as that goes. Null if that can't be done. */
    private List<BigItemStack> take(Ingredient what, int n, Bench bench, int depth, List<BigItemStack> lacks) {
        List<BigItemStack> got = new ArrayList<>();
        for (Key k : List.copyOf(pool.keySet())) {
            if (n <= 0) break;
            int there = pool.get(k);
            if (there <= 0 || !what.test(k.s) || busy.contains(k) || bench.burns() && k.s.isDamageableItem()) continue;
            int m = Math.min(n, there);
            change(k, -m);
            got.add(new BigItemStack(k.s, m));
            n -= m;
        }
        if (n <= 0) return got;
        ItemStack[] choices = what.getItems();
        int tried = 0;
        for (ItemStack choice : choices) {
            Key k = new Key(choice.copyWithCount(1));
            List<Entry> ways = busy.contains(k) ? List.of() : book.making(k.s);
            if (ways.isEmpty() || tried++ >= CHOICES) continue;
            busy.add(k);
            boolean made = false;
            for (Entry e : ways) if (!made && e.bench().isIn(benches)) made = attempt(e, times(e, n), depth + 1, null);
            busy.remove(k);
            if (!made) continue;
            change(k, -n);
            got.add(new BigItemStack(k.s, n));
            return got;
        }
        if (lacks != null) lacks.add(new BigItemStack(choices[0].copyWithCount(1), n));
        return null;
    }

    /** One kind of fuel for all of it: coal if there is any, or else whatever there is the most of. */
    private List<BigItemStack> fuel(Entry e, int times) {
        Key best = null;
        int need = 0;
        for (var p : pool.entrySet()) {
            int n = fuelFor(e, p.getKey().s, times);
            if (n == 0 || p.getValue() < n || busy.contains(p.getKey()) || best != null && rank(p.getKey().s) * 1e9 + p.getValue() <= rank(best.s) * 1e9 + pool.get(best)) continue;
            best = p.getKey();
            need = n;
        }
        if (best == null) return null;
        change(best, -need);
        return List.of(new BigItemStack(best.s, need));
    }

    private static int rank(ItemStack s) { return s.is(ItemTags.COALS) ? 2 : s.is(Items.COAL_BLOCK) || s.is(Items.DRIED_KELP_BLOCK) ? 1 : 0; }

    /** How many of it burn long enough, or 0 if it is no fuel to throw in lightly. */
    public static int fuelFor(Entry e, ItemStack s, int times) {
        int burns = s.getMaxStackSize() == 1 || s.hasCraftingRemainingItem() ? 0 : s.getBurnTime(e.bench().type());
        if (burns < 100) return 0;
        return (int) Math.max(1, Math.ceil((double) times * e.time() * (e.bench() == Bench.FURNACE ? 1 : 2) / burns)); // the quick ones burn it up twice as fast
    }

    /** Everything that might come out of this stock, by kind alone, without counting. */
    public static List<ItemStack> ideas(Cookbook book, Collection<BigItemStack> stock, int benches) {
        Set<Item> have = new HashSet<>();
        boolean fire = false;
        for (BigItemStack s : stock) if (isSpare(s.stack)) {
            have.add(s.stack.getItem());
            fire |= s.stack.getBurnTime(RecipeType.SMELTING) >= 100;
        }
        Map<Key, ItemStack> can = new LinkedHashMap<>();
        Set<Entry> open = java.util.Collections.newSetFromMap(new java.util.IdentityHashMap<>()); // each of them opens something only once
        boolean more = true;
        for (int round = 0; round < DEPTH && more; round++) {
            more = false;
            for (Entry e : book.all) {
                if (!e.bench().isIn(benches) || e.bench().burns() && !fire || open.contains(e)) continue;
                boolean ok = true;
                for (Ingredient i : e.in()) ok = ok && (i.isEmpty() || any(i, have));
                if (!ok) continue;
                open.add(e);
                more |= have.add(e.out().getItem());
                can.putIfAbsent(new Key(e.out()), e.out());
            }
        }
        return List.copyOf(can.values());
    }

    private static boolean any(Ingredient i, Set<Item> have) {
        for (ItemStack s : i.getItems()) if (have.contains(s.getItem())) return true;
        return false;
    }
}
