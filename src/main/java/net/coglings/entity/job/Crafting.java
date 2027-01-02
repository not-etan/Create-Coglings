package net.coglings.entity.job;

import com.simibubi.create.content.logistics.BigItemStack;
import com.simibubi.create.content.logistics.box.PackageItem;
import com.simibubi.create.content.logistics.filter.FilterItemStack;
import com.simibubi.create.content.logistics.packager.PackagerBlockEntity;
import com.simibubi.create.content.logistics.packagerLink.LogisticallyLinkedBehaviour;
import com.simibubi.create.content.logistics.packagerLink.LogisticsManager;
import com.simibubi.create.content.logistics.stockTicker.PackageOrderWithCrafts;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;
import java.util.WeakHashMap;
import javax.annotation.Nullable;
import net.coglings.Specialty;
import net.coglings.Talent;
import net.coglings.Upgrade;
import net.coglings.card.PointMode;
import net.coglings.card.WorkPoint;
import net.coglings.entity.Claims;
import net.coglings.entity.Cogling;
import net.coglings.entity.CoglingStatus;
import net.coglings.entity.ItemPort;
import net.coglings.entity.Travel;
import net.coglings.machine.Hatch;
import net.coglings.order.Cookbook;
import net.coglings.order.Cookbook.Bench;
import net.coglings.order.Dishes;
import net.coglings.order.Pots;
import net.coglings.order.Plan;
import net.coglings.order.Returns;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.CraftingRecipe;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.AbstractFurnaceBlockEntity;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.items.IItemHandler;
import net.neoforged.neoforge.items.ItemStackHandler;

/**
 * Makes what is ordered with an Order Pad: gets what it takes from the storage behind a Packager, as one package, brings it to a bench, and brings back what comes out of it. Each round
 * begins with a new look at the stock, so there is nothing to remember, and nothing goes wrong if somebody else has taken a piece. In the end the result is sent for like any other order.
 */
public final class Crafting {
    private static final int SLOTS = 9, STACK = 64, MOST_ORDERS = 8, PATIENCE = 20 * 60;
    public static final int MOST = 576;
    /** Everyone who has the tools for it, and when they were last seen at work. */
    private static final Map<Cogling, Crafting> SHOPS = new WeakHashMap<>();

    /** An order from a pad has a network, one from a steward only the place in the pantry where it is to be put. */
    private record Wanted(UUID id, @Nullable UUID network, UUID player, String name, String address, int shelf, ItemStack what, int count, int[] made) {}
    private enum Phase { IDLE, FETCH, BRING, MAKE, WAIT }

    private final HaulJob job;
    private final Cogling c;
    private final List<WorkPoint> packagers, benches;
    private final Larder larder;
    private final Deque<Wanted> orders = new ArrayDeque<>();
    private Phase phase = Phase.IDLE;
    private long seen;
    private int rest, timer, left;
    /** Every bench it could go on at was taken: it is no use asking before one of these is free. */
    private final List<Bench> waits = new ArrayList<>();
    // the round it is in
    @Nullable private Cookbook.Entry entry;
    @Nullable private WorkPoint bench;
    private int times;
    /** For a table: what goes into each place, one row for each piece of work. */
    private final List<List<ItemStack>> grids = new ArrayList<>();
    private final List<BigItemStack> needs = new ArrayList<>();
    private final List<ItemStack> inBox = new ArrayList<>();
    private ItemStack input = ItemStack.EMPTY;

    Crafting(HaulJob job, Cogling c) {
        this.job = job;
        this.c = c;
        larder = new Larder(job, c);
        packagers = job.card.points(PointMode.TAKE);
        benches = job.card.points(PointMode.WORK); // and tables, which are for a steward
    }

    // ------------------------------------------------------------------------------------------------ orders

    boolean isFitted() { return c.has(Upgrade.KIT) && job.card.sorts() && !packagers.isEmpty() && (hasStove() || benches.stream().anyMatch(p -> c.level().isLoaded(p.pos()) && Bench.at(c.level(), p.pos()) != null)); }

    void isHere() {
        if (c.tickCount % 20 != 0 || !isFitted()) return;
        seen = c.level().getGameTime();
        SHOPS.put(c, this);
    }

    private static List<Crafting> shops(Level level, @Nullable UUID network) {
        List<Crafting> l = new ArrayList<>();
        for (var e : SHOPS.entrySet()) {
            Crafting s = e.getValue();
            if (!e.getKey().isRemoved() && e.getKey().level().getServer() == level.getServer() && Math.abs(s.c.level().getGameTime() - s.seen) < 600 && s.c.keeps(s.job) && s.packagers.stream().anyMatch(p -> store(s.job, p, network) != null)) l.add(s);
        }
        return l;
    }

    /** What can be made for this network at the moment: a bit for each kind of bench, or 0 if nobody has the tools for it. */
    public static int benches(Level level, UUID network) {
        int all = 0;
        for (Crafting s : shops(level, network)) all |= s.benches();
        return all;
    }

    private int benches() {
        int all = 0;
        for (WorkPoint p : benches) if (job.usable(p.pos()) && Bench.at(c.level(), p.pos()) instanceof Bench b && b.runs(c.level(), p.pos())) all |= b.bit();
        if (hasStove()) all |= Bench.SMOKER.bit();
        if (isWarm()) all &= ~(Bench.FURNACE.bit() | Bench.BLAST.bit()); // those do need fuel
        return all;
    }

    // ------------------------------------------------------------------------------------------------ with a stove of its own

    /** How many pieces it cooks in one go, and what its spring has to give for a tick of warmth. */
    private static final int PAN = 8, WARMTH = 1;

    private boolean hasStove() { return c.is(Specialty.CAMP_STOVE); }
    /** Its own spring heats the stove. */
    private boolean isWarm() { return hasStove() && c.knows(Talent.SIMMERING); }
    /** At the pantry, without a bench. */
    private boolean isOnStove() { return entry != null && bench != null && entry.bench() == Bench.SMOKER && hasStove() && Bench.at(c.level(), bench.pos()) != Bench.SMOKER; }

    /** What there is to work with. Whoever needs no fuel has always enough of it. */
    private List<BigItemStack> means(@Nullable UUID network) { return warm(stock(job, network)); }
    private List<BigItemStack> warm(List<BigItemStack> l) {
        if (!isWarm()) return l;
        l = new ArrayList<>(l);
        l.add(new BigItemStack(new ItemStack(net.minecraft.world.item.Items.COAL), STACK));
        return l;
    }

    private CoglingStatus simmer() {
        if (isWarm()) c.spend(WARMTH);
        net.coglings.entity.Stove.burns(c, timer);
        if (timer-- > 0) return CoglingStatus.WORKING;
        List<ItemStack> out = new ArrayList<>();
        ItemStack made = entry.out().copyWithCount(times * entry.out().getCount());
        Wanted w = orders.peek();
        made = net.coglings.entity.Stove.round(c, made, w == null ? c.getUUID() : w.player);
        if (!made.isEmpty()) out.add(made);
        for (ItemStack s : inBox) if (!ItemStack.isSameItemSameComponents(s, input) && s.hasCraftingRemainingItem()) out.add(s.getCraftingRemainingItem().copyWithCount(s.getCount()));
        if (out.isEmpty()) { // everybody was hungry
            c.load().clearContent();
            c.loadChanged();
            end();
            return CoglingStatus.WORKING;
        }
        return done(out);
    }

    /** Gives it to whoever has the fewest orders and can do it. Returns what to tell the player. */
    public static Component order(ServerPlayer p, UUID network, ItemStack what, int count, String address) {
        Crafting best = null;
        List<BigItemStack> missing = List.of();
        boolean full = false;
        for (Crafting s : shops(p.level(), network)) {
            full |= s.orders.size() >= MOST_ORDERS;
            if (s.orders.size() >= MOST_ORDERS || best != null && best.orders.size() <= s.orders.size()) continue;
            Plan plan = new Plan(Cookbook.of(s.c.level()), s.means(network), s.benches(), what, count);
            if (plan.isGood()) best = s;
            else missing = plan.missing;
        }
        if (best == null) return (!missing.isEmpty() ? Component.translatable("create_coglings.craft.missing", names(missing)) : Component.translatable(full ? "create_coglings.craft.queue" : "create_coglings.craft.nobody")).withStyle(ChatFormatting.GOLD);
        best.orders.add(new Wanted(UUID.randomUUID(), network, p.getUUID(), p.getGameProfile().getName(), address, -1, what.copyWithCount(1), count, new int[1]));
        best.pattern = what.copyWithCount(Math.min(count, what.getMaxStackSize()));
        return Component.translatable("create_coglings.craft.taken", best.c.getDisplayName(), count, what.getHoverName()).withStyle(ChatFormatting.GREEN);
    }

    public static Component names(List<BigItemStack> l) {
        var t = Component.empty();
        for (int i = 0; i < l.size() && i < 4; i++) t.append(i == 0 ? "" : ", ").append(l.get(i).count + " ").append(l.get(i).stack.getHoverName());
        return l.size() > 4 ? t.append(", …") : t;
    }

    private void drop(Component why) {
        Wanted w = orders.poll();
        if (w == null || w.network == null) return; // the steward sees that nobody is at it any more, and tells the guest
        ServerPlayer p = c.level().getServer() == null ? null : c.level().getServer().getPlayerList().getPlayer(w.player);
        if (p != null) p.displayClientMessage(Component.translatable("create_coglings.craft.stopped", w.made[0], w.count, w.what.getHoverName(), why).withStyle(ChatFormatting.GOLD), false);
    }

    /** Nobody should wait for what won't come any more. */
    void abandon() { while (!orders.isEmpty()) drop(Component.translatable("create_coglings.craft.away", c.getDisplayName())); }

    /** There is no room in the storage, and what it had goes to the player. */
    void noRoom() { if (!orders.isEmpty()) drop(Component.translatable("create_coglings.craft.no_room")); }

    // ------------------------------------------------------------------------------------------------ the storage

    /** What is behind a mark: for a network only behind its Packagers, for a kitchen in any container as well. */
    @Nullable
    static IItemHandler store(HaulJob job, WorkPoint p, @Nullable UUID network) {
        Level level = job.c.level();
        if (!job.usable(p.pos())) return null;
        if (level.getBlockEntity(p.pos()) instanceof PackagerBlockEntity b) return (network == null || Returns.belongs(level, p.pos(), network)) && b.targetInventory != null ? b.targetInventory.getInventory() : null;
        return network == null ? ItemPort.handler(level, p.pos(), p.side()) : null;
    }

    /** One and the same place for two Packagers on one chest, or a Packager and the chest itself. */
    static BlockPos place(Level level, WorkPoint p) { return Hatch.place(level, level.getBlockEntity(p.pos()) instanceof PackagerBlockEntity b && b.targetInventory != null ? b.targetInventory.getTarget().getConnectedPos() : p.pos()); }

    static List<BigItemStack> stock(HaulJob job, @Nullable UUID network) {
        var all = new com.simibubi.create.content.logistics.packager.InventorySummary();
        List<BlockPos> done = new ArrayList<>();
        for (WorkPoint p : job.card.points(PointMode.TAKE)) if (store(job, p, network) instanceof IItemHandler h) {
            BlockPos at = place(job.c.level(), p);
            if (done.contains(at)) continue;
            done.add(at);
            for (int i = 0; i < h.getSlots(); i++) if (!h.getStackInSlot(i).isEmpty()) all.add(h.extractItem(i, h.getStackInSlot(i).getCount(), true)); // what can't be taken out is not in stock
        }
        return all.getStacks();
    }

    /** Puts what is in a package into a container that can't unpack by itself. False if there is no room for all of it: the rest stays in the package. */
    boolean unpack(WorkPoint at, int slot) {
        IItemHandler h = store(job, at, null);
        if (h == null) return false;
        ItemStack box = c.load().getItem(slot);
        List<ItemStack> over = new ArrayList<>();
        for (ItemStack s : com.simibubi.create.foundation.item.ItemHelper.getNonEmptyStacks(PackageItem.getContents(box))) {
            ItemStack rest = net.neoforged.neoforge.items.ItemHandlerHelper.insertItemStacked(h, s.copy(), false);
            if (!rest.isEmpty()) over.add(rest);
        }
        if (over.isEmpty()) {
            c.load().setItem(slot, ItemStack.EMPTY);
            c.loadChanged();
        } else pack(over);
        return over.isEmpty();
    }

    // ------------------------------------------------------------------------------------------------ for a steward

    /** Cooks who have a place in common with this steward's pantry. */
    private static List<Crafting> cooks(HaulJob steward) {
        List<Crafting> l = new ArrayList<>();
        for (Crafting s : shops(steward.c.level(), null)) if (s.c.level() == steward.c.level() && s.shelf(steward) >= 0) l.add(s);
        return l;
    }

    /** The first mark of the cook's that leads to the steward's pantry, by its place on the card, or -1. */
    private int shelf(HaulJob steward) {
        List<BlockPos> theirs = new ArrayList<>();
        for (WorkPoint p : steward.card.points(PointMode.TAKE)) if (store(steward, p, null) != null) theirs.add(place(c.level(), p));
        for (WorkPoint p : packagers) if (store(job, p, null) != null && theirs.contains(place(c.level(), p))) return job.card.points().indexOf(p);
        return -1;
    }

    static List<ItemStack> fresh(HaulJob steward) {
        List<ItemStack> l = new ArrayList<>();
        for (Crafting s : cooks(steward)) if (s.orders.size() < MOST_ORDERS) l.addAll(Dishes.fresh(s.c.level(), s.means(null), s.benches()));
        return l;
    }

    /** Has it made by whoever has the least to do. Null if nobody can. */
    @Nullable
    static UUID cook(HaulJob steward, ServerPlayer guest, ItemStack what, int count) {
        Crafting best = null;
        for (Crafting s : cooks(steward)) if (s.orders.size() < MOST_ORDERS && (best == null || s.orders.size() < best.orders.size()) && new Plan(Cookbook.of(s.c.level()), s.means(null), s.benches(), what, count).isGood()) best = s;
        if (best == null) return null;
        UUID id = UUID.randomUUID();
        best.orders.add(new Wanted(id, null, guest.getUUID(), guest.getGameProfile().getName(), "", best.shelf(steward), what.copyWithCount(1), count, new int[1]));
        if (best.c.is(Specialty.RECIPE_BOX)) best.larder.remember(what);
        return id;
    }

    static boolean isCooking(UUID id) {
        for (var e : SHOPS.entrySet()) if (!e.getKey().isRemoved() && e.getKey().keeps(e.getValue().job)) for (Wanted w : e.getValue().orders) if (w.id.equals(id)) return true;
        return false;
    }

    /** Somebody who watches over a network has more of this made, for its storage. */
    public static boolean more(Cogling keeper, UUID network, ItemStack what, int count) {
        for (Crafting s : shops(keeper.level(), network)) {
            if (s.orders.size() >= MOST_ORDERS || !Objects.equals(s.c.getOwnerUUID(), keeper.getOwnerUUID()) || s.orders.stream().anyMatch(w -> ItemStack.isSameItemSameComponents(w.what, what))) continue;
            int shelf = -1, n = count;
            for (WorkPoint p : s.packagers) if (shelf < 0 && store(s.job, p, network) != null) shelf = s.job.card.points().indexOf(p);
            while (n > 0 && !new Plan(Cookbook.of(s.c.level()), s.means(network), s.benches(), what, n).isGood()) n /= 2;
            if (shelf < 0 || n == 0) continue;
            s.orders.add(new Wanted(UUID.randomUUID(), null, keeper.getUUID(), "", "", shelf, what.copyWithCount(1), n, new int[1]));
            return true;
        }
        return false;
    }

    // ------------------------------------------------------------------------------------------------ unasked

    private static final int LOOK = 200, LATER = 1200, KEPT = 16, NEAR = 16, LOOSE = 64, CREW = 32;
    private static final float FADES = 0.985F;
    /** Something to make without an order, and the mark where it belongs. */
    record Wish(ItemStack what, int count, int shelf) {}
    private long later;

    /** It has thought of that by itself. */
    private boolean isAhead(Wanted w) { return w.player.equals(c.getUUID()); }

    /** What it makes when nobody has ordered anything, the most urgent first. Each specialty that works ahead has its own wishes. */
    private List<Wish> wishes() {
        if (c.is(Specialty.TALLY_BOARD)) return tally();
        if (c.is(Specialty.BLUEPRINT_ROLL)) return crew();
        if (c.is(Specialty.RECIPE_BOX)) return larder.wishes(stock(job, null), () -> Dishes.fresh(c.level(), spare(), benches()), shelf());
        return List.of();
    }

    /** With no order waiting it looks every few seconds whether there is something to do anyway. */
    private void ahead() {
        long now = c.level().getGameTime();
        if (now < later || (now + c.getId()) % LOOK != 0 || !isFitted()) return;
        for (Wish w : wishes()) {
            if (w.count <= 0 || isMade(w) || !canMake(w, 1)) continue;
            int n = w.count;
            while (n > 1 && !canMake(w, n)) n /= 2; // as many as there is something for
            orders.add(new Wanted(UUID.randomUUID(), null, c.getUUID(), c.getUUID().toString().substring(0, 8), "", w.shelf, w.what.copyWithCount(1), n, new int[1]));
            return;
        }
    }

    private boolean canMake(Wish w, int n) { return new Plan(Cookbook.of(c.level()), spare(), benches(), w.what, n).isGood(); }

    /** Somebody else at the same storage has the same idea. */
    private boolean isMade(Wish w) {
        BlockPos here = place(c.level(), job.card.points().get(w.shelf));
        for (var e : SHOPS.entrySet()) if (e.getValue() != this && !e.getKey().isRemoved() && e.getKey().level() == c.level() && e.getKey().workJob() == e.getValue().job)
            for (Wanted o : e.getValue().orders) if (o.network == null && o.shelf >= 0 && ItemStack.isSameItemSameComponents(o.what, w.what) && place(c.level(), e.getValue().job.card.points().get(o.shelf)).equals(here)) return true;
        return false;
    }

    /** What it may use for its own ideas: some leave a little of everything. */
    private List<BigItemStack> spare() {
        List<BigItemStack> l = stock(job, null);
        int KEPT = c.is(Specialty.RECIPE_BOX) ? Larder.LEAVES : c.knows(Talent.KEEPS_SOME) ? Crafting.KEPT : 0;
        if (KEPT == 0) return warm(l);
        List<BigItemStack> rest = new ArrayList<>();
        for (BigItemStack b : l) if (b.count > KEPT) rest.add(new BigItemStack(b.stack, b.count - KEPT));
        return warm(rest);
    }

    /** The first of its marks that there is a storage behind, or -1. */
    private int shelf() {
        for (WorkPoint p : packagers) if (store(job, p, null) != null) return job.card.points().indexOf(p);
        return -1;
    }

    private static int count(List<BigItemStack> stock, ItemStack what) {
        int n = 0;
        for (BigItemStack b : stock) if (ItemStack.isSameItemSameComponents(b.stack, what)) n += b.count;
        return n;
    }

    /** What is on the card's filter, as many as its mark says. */
    private List<Wish> tally() {
        int shelf = shelf(), most = packagers.stream().mapToInt(WorkPoint::amount).filter(n -> n > 0).findFirst().orElse(STACK);
        if (shelf < 0) return List.of();
        List<Wish> l = new ArrayList<>();
        List<BigItemStack> stock = stock(job, null);
        List<ItemStack> list = listed();
        ItemStack best = bestSeller(stock, list);
        for (ItemStack s : list) {
            int there = count(stock, s), goal = most * (c.knows(Talent.NIGHT_SHIFT) && c.level().isNight() || ItemStack.isSameItemSameComponents(s, best) ? 2 : 1);
            if (c.knows(Talent.ON_THE_DOT) ? there < goal : 4 * there < 3 * goal) l.add(new Wish(s, Math.min(STACK, goal - there), shelf));
        }
        if (c.knows(Talent.PACKS_BLOCKS) && blocks(stock, list, shelf) instanceof Wish w) l.add(w);
        return l;
    }

    private record Sale(ItemStack what, int there, float gone) {}
    private final List<Sale> sales = new ArrayList<>();

    /** Of all on the list, what has been taken out most lately. */
    private ItemStack bestSeller(List<BigItemStack> stock, List<ItemStack> list) {
        if (!c.knows(Talent.BEST_SELLERS)) return ItemStack.EMPTY;
        List<Sale> now = new ArrayList<>();
        Sale best = null;
        for (ItemStack s : list) {
            int there = count(stock, s);
            float gone = 0;
            for (Sale old : sales) if (ItemStack.isSameItemSameComponents(old.what, s)) gone = old.gone * FADES + Math.max(0, old.there - there);
            Sale sale = new Sale(s, there, gone);
            now.add(sale);
            if (gone >= 1 && (best == null || gone > best.gone)) best = sale;
        }
        sales.clear();
        sales.addAll(now);
        return best == null ? ItemStack.EMPTY : best.what;
    }

    private List<ItemStack> listed() {
        List<ItemStack> l = new ArrayList<>();
        FilterItemStack f = CardFilter.of(job.card);
        if (f instanceof FilterItemStack.ListFilterItemStack many) {
            if (!many.isBlacklist) for (FilterItemStack one : many.containedItems) if (!one.isFilterItem() && !one.item().isEmpty()) l.add(one.item().copyWithCount(1));
        } else if (!f.isFilterItem() && !f.item().isEmpty()) l.add(f.item().copyWithCount(1));
        return l;
    }

    /** When the storage is nearly full: nine of a kind become a block, if that can be undone. At most one stack stays loose, so there is always room for the blocks. */
    @Nullable
    private Wish blocks(List<BigItemStack> stock, List<ItemStack> keep, int shelf) {
        int free = 0;
        for (WorkPoint p : packagers) if (store(job, p, null) instanceof IItemHandler h) for (int i = 0; i < h.getSlots(); i++) if (h.getStackInSlot(i).isEmpty()) free++;
        if (free > 2) return null;
        Cookbook book = Cookbook.of(c.level());
        for (BigItemStack b : stock) {
            if (b.count < 2 * LOOSE || keep.stream().anyMatch(k -> ItemStack.isSameItemSameComponents(k, b.stack))) continue;
            for (Cookbook.Entry back : book.making(b.stack)) {
                if (back.out().getCount() != 9 || back.in().stream().filter(i -> !i.isEmpty()).count() != 1) continue;
                for (ItemStack block : back.in().stream().filter(i -> !i.isEmpty()).findFirst().get().getItems())
                    for (Cookbook.Entry e : book.making(block)) if (e.bench() == Bench.TABLE && e.out().getCount() == 1 && e.in().size() == 9 && e.in().stream().allMatch(i -> i.test(b.stack))) return new Wish(block.copyWithCount(1), Math.min(STACK, (b.count - LOOSE + 8) / 9), shelf);
            }
        }
        return null;
    }

    /** What the crew has looked for in the same chests. */
    private List<Wish> crew() {
        List<Wish> l = new ArrayList<>();
        for (WorkPoint p : packagers) if (store(job, p, null) != null) {
            BlockPos at = place(c.level(), p);
            List<BigItemStack> stock = stock(job, null);
            for (ItemStack s : Wishes.at(c, at)) {
                int n = c.knows(Talent.THINKS_AHEAD) ? s.getMaxStackSize() : s.getCount();
                if (count(stock, s) < s.getCount()) l.add(new Wish(s.copyWithCount(1), n - Math.min(n - 1, count(stock, s)), job.card.points().indexOf(p)));
            }
        }
        int shelf = shelf();
        if (shelf < 0) return l;
        List<BigItemStack> stock = stock(job, null);
        if (c.knows(Talent.PATTERN_BOOK) && !pattern.isEmpty() && count(stock, pattern) < pattern.getCount()) l.add(new Wish(pattern.copyWithCount(1), pattern.getCount() - count(stock, pattern), shelf));
        if (c.knows(Talent.SPARE_TOOL)) for (Cogling o : c.level().getEntitiesOfClass(Cogling.class, c.getBoundingBox().inflate(CREW), o -> Objects.equals(o.getOwnerUUID(), c.getOwnerUUID()))) {
            ItemStack tool = o.getMainHandItem();
            if (!tool.isDamageableItem() || 4 * tool.getDamageValue() < 3 * tool.getMaxDamage() || stock.stream().anyMatch(b -> b.stack.is(tool.getItem()))) continue;
            l.add(new Wish(new ItemStack(tool.getItem()), 1, shelf));
        }
        return l;
    }

    /** What was ordered last, and how many of it. */
    private ItemStack pattern = ItemStack.EMPTY;

    /** On its way through the storage for the last time, to bring what was ordered by hand. */
    private boolean handing, byPost;

    private boolean canHandOver(Wanted w) {
        if (byPost || !c.knows(Talent.HAND_DELIVERY) || stacks(List.of(new BigItemStack(w.what, w.count))) > SLOTS) {
            byPost = false;
            return false;
        }
        ServerPlayer p = c.level().getServer().getPlayerList().getPlayer(w.player);
        return p != null && p.level() == c.level() && p.isAlive() && p.distanceToSqr(c) < NEAR * NEAR;
    }

    private CoglingStatus handOver(Wanted w) {
        needs.clear();
        needs.add(new BigItemStack(w.what, w.count));
        inBox.clear();
        entry = null;
        bench = null;
        handing = true;
        phase = Phase.FETCH;
        return fetch();
    }

    // ------------------------------------------------------------------------------------------------ work

    /** It has something of an order in its arms. */
    boolean holds() { return phase == Phase.BRING || phase == Phase.MAKE || phase == Phase.FETCH; }

    /** At work on something that it can't leave lying there. */
    boolean isBusy() { return phase != Phase.IDLE; }

    /** While it fills its spare time with something else: there is an order that it can go on with. */
    boolean isCalled() {
        if (phase != Phase.IDLE) return bench == null || job.usable(bench.pos());
        if (orders.isEmpty() || packagers.stream().noneMatch(p -> store(job, p, orders.peek().network) != null && !job.holdsBox(p))) return false;
        return waits.isEmpty() || waits.stream().anyMatch(k -> free(k) != null);
    }

    String owner() { return orders.isEmpty() ? "" : orders.peek().network == null ? "" : orders.peek().name; }

    /** Null when there is nothing to make. */
    @Nullable
    CoglingStatus tick() {
        if (phase == Phase.IDLE && orders.isEmpty()) ahead();
        if (phase == Phase.IDLE && orders.isEmpty()) return null;
        if (phase != Phase.IDLE && phase != Phase.FETCH && phase != Phase.WAIT && !c.isCarrying()) end(); // somebody took it away
        if (bench != null && phase != Phase.IDLE && !isOnStove()) Claims.claim(c.level(), bench.pos(), c.getUUID());
        return switch (phase) {
            case IDLE -> rest-- > 0 ? null : begin();
            case FETCH -> fetch();
            case BRING -> bring();
            case MAKE -> make();
            case WAIT -> await();
        };
    }

    private CoglingStatus begin() {
        Wanted w = orders.peek();
        rest = 20;
        waits.clear();
        if (w.made[0] >= w.count) {
            if (w.network == null) orders.poll();
            else if (canHandOver(w)) return handOver(w);
            else if (LogisticsManager.broadcastPackageRequest(w.network, LogisticallyLinkedBehaviour.RequestType.PLAYER, PackageOrderWithCrafts.simple(List.of(new BigItemStack(w.what, w.count))), null, w.address)) orders.poll();
            return CoglingStatus.WORKING;
        }
        if (packagers.stream().noneMatch(p -> store(job, p, w.network) != null)) return null; // out of reach, or not loaded
        if (packagers.stream().anyMatch(p -> store(job, p, w.network) != null && job.holdsBox(p))) return null; // what was made last goes out first
        Plan plan = new Plan(Cookbook.of(c.level()), isAhead(w) ? spare() : means(w.network), benches(), w.what, w.count - w.made[0]);
        if (!plan.isGood()) {
            if (isAhead(w)) later = c.level().getGameTime() + LATER;
            drop(Component.translatable("create_coglings.craft.ran_out", names(plan.missing)));
            return CoglingStatus.WORKING;
        }
        Plan.Step step = null;
        for (Plan.Step s : plan.steps) if (step == null && free(s.entry().bench()) instanceof WorkPoint p) { // while one furnace is taken, something else may be ready
            if (s != plan.steps.get(0) && !isReady(s, w.network)) continue;
            step = s;
            bench = p;
        }
        if (step == null) {
            for (Plan.Step s : plan.steps) waits.add(s.entry().bench());
            return CoglingStatus.BLOCKED;
        }
        entry = step.entry();
        cut(step);
        if (times == 0) {
            drop(Component.translatable("create_coglings.craft.too_big"));
            return CoglingStatus.WORKING;
        }
        inBox.clear();
        phase = Phase.FETCH;
        rest = 0;
        return fetch();
    }

    /** Everything for it is there already, without the steps before it. */
    private boolean isReady(Plan.Step s, UUID network) {
        List<BigItemStack> all = new ArrayList<>(isWarm() ? List.of() : s.fuel()), stock = stock(job, network);
        for (List<BigItemStack> l : s.picks()) for (BigItemStack b : l) add(all, b.stack, b.count);
        for (BigItemStack b : all) if (stock.stream().noneMatch(t -> ItemStack.isSameItemSameComponents(t.stack, b.stack) && t.count >= b.count)) return false;
        return true;
    }

    private static void add(List<BigItemStack> to, ItemStack what, int n) {
        for (int i = 0; i < to.size(); i++) if (ItemStack.isSameItemSameComponents(to.get(i).stack, what)) {
            to.set(i, new BigItemStack(what, to.get(i).count + n));
            return;
        }
        to.add(new BigItemStack(what.copyWithCount(1), n));
    }

    @Nullable
    private WorkPoint free(Bench kind) {
        for (WorkPoint p : benches) if (job.usable(p.pos()) && Bench.at(c.level(), p.pos()) == kind && kind.runs(c.level(), p.pos()) && Claims.isFree(c.level(), p.pos(), c.getUUID()) && isEmpty(kind, p.pos())) if (kind != Bench.SMOKER || !isWarm()) return p;
        if (kind == Bench.SMOKER && hasStove()) for (WorkPoint p : packagers) if (store(job, p, null) != null) return p;
        return null;
    }

    private boolean isEmpty(Bench kind, BlockPos pos) {
        if (kind == Bench.TABLE) return true;
        if (c.level().getBlockEntity(pos) instanceof AbstractFurnaceBlockEntity f) return f.getItem(0).isEmpty(); // what lies there finished comes along
        IItemHandler h = kind == Bench.POT ? Pots.inventory(c.level().getBlockEntity(pos)) : c.level().getCapability(Capabilities.ItemHandler.BLOCK, pos, null);
        if (h == null) return false;
        for (int i = 0; i < h.getSlots(); i++) if (!h.getStackInSlot(i).isEmpty()) return false;
        return true;
    }

    /** As much of a step as goes into one package, there and back. */
    private void cut(Plan.Step s) {
        List<List<ItemStack>> rows = new ArrayList<>();
        int most = Math.min(s.times(), isOnStove() ? c.knows(Talent.BIG_PAN) ? 2 * PAN : PAN : STACK);
        for (int k = 0; k < most; k++) {
            List<ItemStack> row = new ArrayList<>();
            for (List<BigItemStack> l : s.picks()) {
                ItemStack one = ItemStack.EMPTY;
                int at = k;
                for (BigItemStack b : l) {
                    if (at >= 0 && at < b.count) one = b.stack.copyWithCount(1);
                    at -= b.count;
                }
                row.add(one);
            }
            rows.add(row);
        }
        for (times = most; times > 0; times--) {
            needs.clear();
            List<BigItemStack> back = new ArrayList<>();
            add(back, entry.out(), times * entry.out().getCount());
            for (List<ItemStack> row : rows.subList(0, times)) for (ItemStack i : row) if (!i.isEmpty()) {
                add(needs, i, 1);
                if (i.hasCraftingRemainingItem()) add(back, i.getCraftingRemainingItem(), i.getCraftingRemainingItem().getCount());
            }
            if (entry.bench() == Bench.POT ? !isEven(rows.subList(0, times)) : entry.bench() != Bench.TABLE && needs.size() > 1) continue; // one kind at a time
            if (!isWarm()) for (BigItemStack f : s.fuel()) add(needs, f.stack, Plan.fuelFor(entry, f.stack, times));
            if (stacks(needs) <= SLOTS && stacks(back) <= SLOTS - (entry.bench().burns() ? 3 : 0) && (entry.bench() == Bench.TABLE || times * entry.out().getCount() <= entry.out().getMaxStackSize() && times <= rows.get(0).get(0).getMaxStackSize())) break;
        }
        grids.clear();
        if (times == 0) return;
        grids.addAll(rows.subList(0, times));
        input = rows.get(0).get(0);
    }

    /** For a pot, where each ingredient has to fill a place of its own. */
    private static boolean isEven(List<List<ItemStack>> rows) {
        for (List<ItemStack> row : rows) for (int i = 0; i < row.size(); i++) if (rows.size() > row.get(i).getMaxStackSize() || !ItemStack.isSameItemSameComponents(row.get(i), rows.get(0).get(i))) return false;
        return true;
    }

    private static int stacks(List<BigItemStack> l) {
        int n = 0;
        for (BigItemStack b : l) n += (b.count + b.stack.getMaxStackSize() - 1) / b.stack.getMaxStackSize();
        return n;
    }

    /** From one Packager to the next until everything is together. */
    private CoglingStatus fetch() {
        Wanted w = orders.peek();
        WorkPoint at = null;
        if (w != null) for (WorkPoint p : packagers) if (at == null && store(job, p, w.network) instanceof IItemHandler h && has(h)) at = p;
        if (at == null) return needs.isEmpty() ? carryOn() : giveUp();
        switch (c.travel().to(at.pos())) {
            case MOVING -> { return CoglingStatus.WALKING; }
            case FAILED -> { return giveUp(); }
            case ARRIVED -> { }
        }
        IItemHandler h = store(job, at, w.network);
        for (int i = needs.size() - 1; i >= 0; i--) {
            BigItemStack b = needs.get(i);
            int want = b.count;
            for (int k = 0; k < h.getSlots() && want > 0; k++) if (ItemStack.isSameItemSameComponents(h.getStackInSlot(k), b.stack)) {
                ItemStack got = h.extractItem(k, want, false);
                want -= got.getCount();
                if (!got.isEmpty()) inBox.add(got);
            }
            if (want == 0) needs.remove(i);
            else needs.set(i, new BigItemStack(b.stack, want));
        }
        c.act(at.pos());
        job.from = at;
        pack(inBox);
        return needs.isEmpty() ? carryOn() : CoglingStatus.WORKING;
    }

    private boolean has(IItemHandler h) {
        for (int i = 0; i < h.getSlots(); i++) for (BigItemStack b : needs) if (ItemStack.isSameItemSameComponents(h.getStackInSlot(i), b.stack) && !h.extractItem(i, 1, true).isEmpty()) return true;
        return false;
    }

    private CoglingStatus carryOn() {
        if (handing) { // from here on it goes the way of any package that is for someone
            handing = false;
            Wanted w = orders.poll();
            PackageItem.addAddress(c.load().getItem(0), w.name);
            end();
            rest = 5;
            return CoglingStatus.WORKING;
        }
        phase = Phase.BRING;
        timer = 0;
        return CoglingStatus.WORKING;
    }

    /** Takes what it has back to the storage, and looks at it anew. */
    private CoglingStatus giveUp() {
        if (handing) byPost = true;
        handing = false;
        if (c.isCarrying()) job.sendBack(owner());
        end();
        rest = 40;
        return CoglingStatus.WORKING;
    }

    private void end() {
        if (bench != null) Claims.release(c.level(), bench.pos(), c.getUUID());
        bench = null;
        phase = Phase.IDLE;
        handing = false;
    }

    /** One package with all of this in its arms. */
    private void pack(List<ItemStack> all) {
        ItemStackHandler box = new ItemStackHandler(SLOTS);
        for (ItemStack s : all) {
            ItemStack over = net.neoforged.neoforge.items.ItemHandlerHelper.insertItemStacked(box, s.copy(), false);
            if (!over.isEmpty()) c.spawnAtLocation(over);
        }
        ItemStack old = c.load().getItem(0);
        ItemStack now = PackageItem.containing(box);
        if (PackageItem.isPackage(old)) { // the same box all the way
            now = old.copyWithCount(1);
            now.set(com.simibubi.create.AllDataComponents.PACKAGE_CONTENTS, com.simibubi.create.foundation.item.ItemHelper.containerContentsFromHandler(box));
        }
        c.load().setItem(0, now);
        c.loadChanged();
    }

    private CoglingStatus bring() {
        if (bench == null || entry == null || Bench.at(c.level(), bench.pos()) != entry.bench() && !isOnStove() || !job.usable(bench.pos())) return giveUp();
        switch (c.travel().to(bench.pos())) {
            case MOVING -> { return CoglingStatus.WALKING; }
            case FAILED -> { return giveUp(); }
            case ARRIVED -> { }
        }
        if (isOnStove()) {
            phase = Phase.MAKE;
            timer = net.coglings.entity.Stove.time(c, times);
            return CoglingStatus.WORKING;
        }
        if (entry.bench() == Bench.TABLE) {
            phase = Phase.MAKE;
            timer = Math.min(60, 12 + 2 * times);
            return CoglingStatus.WORKING;
        }
        if (!isEmpty(entry.bench(), bench.pos())) return timer++ > PATIENCE ? giveUp() : CoglingStatus.BLOCKED; // somebody else uses it
        List<ItemStack> over = new ArrayList<>();
        for (ItemStack s : inBox) over.add(s.copy());
        if (entry.bench() == Bench.POT) {
            ItemStackHandler pot = Pots.inventory(c.level().getBlockEntity(bench.pos()));
            List<ItemStack> row = grids.get(0);
            int n = entry.recipe().getIngredients().size();
            for (int i = 0; i < n; i++) pot.setStackInSlot(i, pull(over, row.get(i), times));
            if (row.size() > n) pot.setStackInSlot(Pots.DISH, pull(over, row.get(n), times * (row.size() - n)));
        } else if (c.level().getBlockEntity(bench.pos()) instanceof AbstractFurnaceBlockEntity f) {
            if (!f.getItem(2).isEmpty()) over.add(f.removeItem(2, STACK)); // from someone who never came back for it
            f.setItem(0, pull(over, input, times));
            ItemStack fuel = f.getItem(1);
            for (ItemStack s : over) if (!s.isEmpty()) {
                if (!fuel.isEmpty() && !ItemStack.isSameItemSameComponents(fuel, s)) { // what lies there makes room, and comes along
                    over.add(fuel);
                    fuel = ItemStack.EMPTY;
                }
                int n = Math.min(s.getCount(), s.getMaxStackSize() - fuel.getCount());
                f.setItem(1, s.copyWithCount(fuel.getCount() + n));
                s.shrink(n);
                break;
            }
        } else {
            IItemHandler h = c.level().getCapability(Capabilities.ItemHandler.BLOCK, bench.pos(), null);
            if (h != null) over.add(h.insertItem(0, pull(over, input, times), false));
        }
        over.removeIf(ItemStack::isEmpty);
        inBox.clear();
        inBox.addAll(over); // stays with it until the work is done
        if (over.isEmpty()) c.load().clearContent();
        else pack(over);
        c.loadChanged();
        c.act(bench.pos());
        phase = Phase.WAIT;
        timer = 0;
        left = -1;
        return CoglingStatus.WORKING;
    }

    private static ItemStack pull(List<ItemStack> from, ItemStack what, int n) {
        int got = 0;
        for (ItemStack s : from) if (ItemStack.isSameItemSameComponents(s, what)) {
            int m = Math.min(n - got, s.getCount());
            s.shrink(m);
            got += m;
        }
        return what.copyWithCount(got);
    }

    private CoglingStatus make() {
        if (isOnStove()) return simmer();
        if (timer % 8 == 0) c.act(bench.pos());
        if (timer-- > 0) return CoglingStatus.WORKING;
        List<ItemStack> out = new ArrayList<>();
        for (List<ItemStack> row : grids) {
            CraftingInput in = CraftingInput.of(entry.width(), entry.height(), row);
            CraftingRecipe r = (CraftingRecipe) entry.recipe();
            ItemStack made = r.matches(in, c.level()) ? r.assemble(in, c.level().registryAccess()) : ItemStack.EMPTY;
            if (made.isEmpty()) { // a recipe that isn't what it seems: everything that is left goes back
                row.stream().filter(s -> !s.isEmpty()).forEach(s -> out.add(s.copy()));
                continue;
            }
            out.add(made);
            for (ItemStack s : r.getRemainingItems(in)) if (!s.isEmpty()) out.add(s.copy());
        }
        return done(out);
    }

    /** A furnace or a press works by itself. */
    private CoglingStatus await() {
        if (bench == null || !job.usable(bench.pos())) {
            if (++timer < PATIENCE) return CoglingStatus.BLOCKED;
            end();
            return CoglingStatus.WORKING;
        }
        switch (c.travel().to(bench.pos())) {
            case MOVING -> { return CoglingStatus.WALKING; }
            case FAILED -> { if (++timer < PATIENCE) return CoglingStatus.BLOCKED; end(); return giveUp(); }
            case ARRIVED -> { }
        }
        if (c.tickCount % 10 != 0) return CoglingStatus.WORKING;
        timer += 10;
        List<ItemStack> out = new ArrayList<>(inBox);
        if (c.level().getBlockEntity(bench.pos()) instanceof AbstractFurnaceBlockEntity f) {
            if (f.getItem(0).getCount() != left) timer = 0;
            left = f.getItem(0).getCount();
            if (left > 0 && timer < PATIENCE) return CoglingStatus.WORKING;
            for (int i : new int[] {2, 0}) if (!f.getItem(i).isEmpty()) out.add(f.removeItem(i, STACK));
        } else if (Bench.at(c.level(), bench.pos()) == Bench.POT) {
            ItemStackHandler pot = Pots.inventory(c.level().getBlockEntity(bench.pos()));
            int n = 0;
            for (int i = 0; i <= Pots.MEAL; i++) n += pot.getStackInSlot(i).getCount();
            if (n != left) timer = 0;
            left = n;
            if (n > 0 && timer < PATIENCE) return CoglingStatus.WORKING;
            for (int i = 0; i <= Pots.OUT; i++) if (i != Pots.MEAL && !pot.getStackInSlot(i).isEmpty()) out.add(pot.extractItem(i, STACK, false));
            if (entry != null) for (var e : c.level().getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class, new net.minecraft.world.phys.AABB(bench.pos()).inflate(1.5))) { // empty buckets and bottles jump out of it
                if (e.isAlive() && grids.stream().anyMatch(r -> r.stream().anyMatch(i -> i.hasCraftingRemainingItem() && i.getCraftingRemainingItem().is(e.getItem().getItem())))) {
                    out.add(e.getItem().copy());
                    e.discard();
                }
            }
        } else if (c.level().getCapability(Capabilities.ItemHandler.BLOCK, bench.pos(), null) instanceof IItemHandler h) {
            int n = 0;
            for (int i = 0; i < h.getSlots(); i++) if (input.isEmpty() ? i == 0 : ItemStack.isSameItemSameComponents(h.getStackInSlot(i), input)) n += h.getStackInSlot(i).getCount();
            if (n != left) timer = 0;
            left = n;
            if (n > 0 && timer < (input.isEmpty() ? 200 : PATIENCE)) return CoglingStatus.WORKING;
            for (int i = 0; i < h.getSlots(); i++) if (!h.getStackInSlot(i).isEmpty()) out.add(h.extractItem(i, STACK, false));
        }
        return done(out);
    }

    /** Back to the storage with it, also when there is more to be done with it. */
    private CoglingStatus done(List<ItemStack> out) {
        c.act(bench.pos());
        Wanted w = orders.peek();
        String owner = owner();
        boolean right = entry == null;
        for (ItemStack s : out) {
            right |= entry != null && s.is(entry.out().getItem());
            if (w != null && ItemStack.isSameItem(s, w.what)) {
                w.made[0] += s.getCount();
                larder.made(s);
                c.award(w.shelf >= 0 && !isAhead(w) ? "job/cook" : "job/craft");
            }
        }
        if (!right) drop(Component.translatable("create_coglings.craft.odd", entry.out().getHoverName()));
        if (!out.isEmpty()) {
            pack(out);
            if (w != null && w.shelf >= 0 && w.shelf < job.card.points().size() && w.made[0] > 0) job.from = job.card.points().get(w.shelf);
            job.sendBack(owner);
        }
        end();
        rest = w != null && w.made[0] >= w.count ? 25 : 5; // the network looks at its stock once a second
        return CoglingStatus.WORKING;
    }

    // ------------------------------------------------------------------------------------------------ after a restart

    void save(CompoundTag t) {
        larder.save(t);
        if (!pattern.isEmpty()) t.put("Pattern", pattern.save(c.registryAccess()));
        ListTag l = new ListTag();
        for (Wanted w : orders) {
            CompoundTag o = new CompoundTag();
            o.putUUID("Id", w.id);
            if (w.network != null) o.putUUID("Network", w.network);
            o.putInt("Shelf", w.shelf);
            o.putUUID("Player", w.player);
            o.putString("Name", w.name);
            o.putString("Address", w.address);
            o.put("Item", w.what.save(c.registryAccess()));
            o.putInt("Count", w.count);
            o.putInt("Made", w.made[0]);
            l.add(o);
        }
        if (!l.isEmpty()) t.put("Orders", l);
        if (phase == Phase.WAIT && bench != null) t.putInt("Bench", job.card.points().indexOf(bench)); // the place on the card, because the block may be on a ship
    }

    void load(CompoundTag t) {
        larder.load(t);
        pattern = ItemStack.parseOptional(c.registryAccess(), t.getCompound("Pattern"));
        orders.clear();
        for (Tag x : t.getList("Orders", Tag.TAG_COMPOUND)) {
            CompoundTag o = (CompoundTag) x;
            ItemStack.parse(c.registryAccess(), o.getCompound("Item")).ifPresent(s -> orders.add(new Wanted(o.hasUUID("Id") ? o.getUUID("Id") : UUID.randomUUID(), o.hasUUID("Network") ? o.getUUID("Network") : null, o.getUUID("Player"), o.getString("Name"), o.getString("Address"), o.contains("Shelf") ? o.getInt("Shelf") : -1, s, o.getInt("Count"), new int[] {o.getInt("Made")})));
        }
        int b = t.contains("Bench") ? t.getInt("Bench") : -1;
        if (b < 0 || b >= job.card.points().size()) return;
        bench = job.card.points().get(b);
        phase = Phase.WAIT;
        left = -1;
        for (ItemStack s : c.load().getItems()) if (PackageItem.isPackage(s)) for (ItemStack i : com.simibubi.create.foundation.item.ItemHelper.getNonEmptyStacks(PackageItem.getContents(s))) inBox.add(i);
    }
}
