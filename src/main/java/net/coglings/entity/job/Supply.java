package net.coglings.entity.job;

import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.function.Predicate;
import javax.annotation.Nullable;
import net.coglings.card.WorkPoint;
import net.coglings.entity.Cogling;
import net.coglings.entity.CoglingStatus;
import net.coglings.entity.ItemPort;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

/** Gets what a job needs out of the inventories marked for it. */
final class Supply {
    private final Cogling c;
    private final WorkJob job;
    private final List<WorkPoint> stores;
    @Nullable private WorkPoint store;

    Supply(Cogling c, WorkJob job, List<WorkPoint> stores) {
        this.c = c;
        this.job = job;
        this.stores = stores;
    }

    void forget() { store = null; }
    List<WorkPoint> stores() { return stores; }

    boolean hasStores() { return !stores.isEmpty(); }

    int held(Predicate<ItemStack> what) {
        int n = 0;
        for (ItemStack s : c.load().getItems()) if (!s.isEmpty() && what.test(s)) n += s.getCount();
        return n;
    }

    @Nullable
    WorkPoint with(Predicate<ItemStack> what) {
        for (WorkPoint p : stores) if (job.usable(p.pos()) && c.port(p) instanceof ItemPort port) for (int k = 0; k < port.slots(); k++) {
            ItemStack s = port.peek(k, 1);
            if (!s.isEmpty() && what.test(s)) return p;
        }
        return null;
    }

    /** Whether there is any to be had: in an inventory, or from a mate with a Crew Toolbox. */
    boolean any(Predicate<ItemStack> what) { return with(what) != null || net.coglings.entity.Toolbox.has(c, what); }

    /** The most of this that lies in one of the inventories. */
    int most(Predicate<ItemStack> what) {
        int best = 0;
        for (WorkPoint p : stores) if (job.usable(p.pos()) && c.port(p) instanceof ItemPort port) {
            int n = 0;
            for (int k = 0; k < port.slots(); k++) {
                ItemStack s = port.peek(k, 64);
                if (!s.isEmpty() && what.test(s)) n += s.getCount();
            }
            best = Math.max(best, n);
        }
        return best;
    }

    /** To a chest, or with a HOIST only so near that its crane reaches it. */
    private net.coglings.entity.Travel.Result to(WorkPoint p) { return Crane.hoists(c) ? c.travel().near(p.pos(), Crane.reach(c)) : c.travel().to(p.pos()); }

    /** Everything it could get at: in its arms and in the inventories. */
    void count(it.unimi.dsi.fastutil.objects.Object2IntMap<Item> into) {
        for (ItemStack s : c.load().getItems()) if (!s.isEmpty()) into.mergeInt(s.getItem(), s.getCount(), Integer::sum);
        for (WorkPoint p : stores) if (job.usable(p.pos()) && c.port(p) instanceof ItemPort port) for (int k = 0; k < port.slots(); k++) {
            ItemStack s = port.peek(k, Integer.MAX_VALUE);
            if (!s.isEmpty()) into.mergeInt(s.getItem(), s.getCount(), Integer::sum);
        }
        net.coglings.entity.Toolbox.count(c, into);
    }

    /** One of the first kind that there are at least two of, all inventories taken together. */
    ItemStack pair(Predicate<ItemStack> what) {
        Set<Item> once = new HashSet<>();
        for (WorkPoint p : stores) if (job.usable(p.pos()) && c.port(p) instanceof ItemPort port) for (int k = 0; k < port.slots(); k++) {
            ItemStack s = port.peek(k, 2);
            if (!s.isEmpty() && what.test(s) && (s.getCount() > 1 || !once.add(s.getItem()))) return s.copyWithCount(1);
        }
        return net.coglings.entity.Toolbox.find(c, what, 2);
    }

    /** Takes what it doesn't need any more back to the first of the inventories that has room for it. Null when that is done, or there is no such place. */
    @Nullable
    CoglingStatus giveBack(Predicate<ItemStack> what) {
        if (held(what) == 0) return null;
        for (WorkPoint p : stores) {
            if (!job.usable(p.pos()) || !(c.port(p) instanceof ItemPort port)) continue;
            boolean fits = false;
            for (ItemStack s : c.load().getItems()) fits |= !s.isEmpty() && what.test(s) && port.insert(s, true).getCount() < s.getCount();
            if (!fits) continue;
            switch (to(p)) {
                case MOVING -> { return CoglingStatus.WALKING; }
                case FAILED -> { continue; }
                case ARRIVED -> { }
            }
            for (int i = 0; i < c.load().getContainerSize(); i++) {
                ItemStack s = c.load().getItem(i);
                if (!s.isEmpty() && what.test(s)) c.load().setItem(i, port.insert(s, false));
            }
            c.loadChanged();
            c.act(p.pos());
            return CoglingStatus.WORKING;
        }
        return null;
    }

    /** Null as soon as it holds as much as it wants. STUCK when there is none to be had. */
    @Nullable
    CoglingStatus fetch(Predicate<ItemStack> what, int want) { return fetch(what, what, want, want); }

    /** Goes when it has less than the least, and then brings as many as it wants. It keeps what belongs to the same work. */
    @Nullable
    CoglingStatus fetch(Predicate<ItemStack> what, Predicate<ItemStack> keep, int least, int want) {
        int has = held(what);
        if (has >= least) {
            store = null;
            return null;
        }
        if (job.usable(c.blockPosition()) && net.coglings.entity.Toolbox.has(c, what)) { // without going anywhere
            has += net.coglings.entity.Toolbox.give(c, what, want - has);
            if (has >= least) {
                store = null;
                return null;
            }
        }
        if (store == null) store = with(what);
        if (store == null || !job.usable(store.pos())) {
            store = null;
            return CoglingStatus.STUCK;
        }
        switch (to(store)) {
            case MOVING -> { return CoglingStatus.WALKING; }
            case FAILED -> { store = null; return CoglingStatus.UNREACHABLE; }
            case ARRIVED -> { }
        }
        ItemPort port = c.port(store);
        putBack(port, keep);
        boolean got = false;
        if (port != null) for (int k = 0; k < port.slots() && has < want; k++) {
            ItemStack s = port.peek(k, 1);
            if (s.isEmpty() || !what.test(s)) continue;
            ItemStack taken = port.take(k, Math.min(want - has, c.roomFor(s)));
            has += taken.getCount();
            got |= !taken.isEmpty();
            ItemStack over = c.pickUp(taken);
            if (!over.isEmpty()) c.spawnAtLocation(over);
        }
        if (Crane.hoists(c) && !c.travel().inReach(store.pos()) && !c.load().isEmpty()) c.toss(store.pos(), c.load().getItem(0), true);
        else c.act(store.pos());
        store = null;
        return has >= least ? null : got ? CoglingStatus.WORKING : CoglingStatus.STUCK;
    }

    /** What it still has from something else goes back where the supplies come from. */
    private void putBack(@Nullable ItemPort port, Predicate<ItemStack> what) {
        boolean moved = false;
        for (int i = 0; i < c.load().getContainerSize(); i++) {
            ItemStack s = c.load().getItem(i);
            if (s.isEmpty() || what.test(s)) continue;
            ItemStack rest = port == null ? s : port.insert(s, false);
            if (!rest.isEmpty()) c.spawnAtLocation(rest);
            c.load().setItem(i, ItemStack.EMPTY);
            moved = true;
        }
        if (moved) c.loadChanged();
    }

    /** Uses up some of what it holds. */
    void use(Predicate<ItemStack> what, int n) {
        for (int i = 0; i < c.load().getContainerSize() && n > 0; i++) {
            ItemStack s = c.load().getItem(i);
            if (s.isEmpty() || !what.test(s)) continue;
            int k = Math.min(n, s.getCount());
            s.shrink(k);
            n -= k;
            if (s.isEmpty()) c.load().setItem(i, ItemStack.EMPTY);
        }
        c.loadChanged();
    }
}
