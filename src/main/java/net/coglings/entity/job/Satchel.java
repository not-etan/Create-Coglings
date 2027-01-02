package net.coglings.entity.job;

import java.util.HashSet;
import java.util.List;
import java.util.Set;
import javax.annotation.Nullable;
import net.coglings.Specialty;
import net.coglings.Talent;
import net.coglings.Upgrade;
import net.coglings.card.WorkPoint;
import net.coglings.entity.Cogling;
import net.coglings.entity.CoglingStatus;
import net.coglings.entity.ItemPort;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import com.simibubi.create.content.logistics.box.PackageItem;

/** A Sorting Satchel or a Sorting Rack: things of more than one kind, so that there are fewer trips when there is a little of everything. Four kinds go into its arms, eight into the rack. */
final class Satchel {
    /** How many slots it looks through in a tick when it puts things right, and how long it is content once everything is in its place. */
    private static final int SLOTS = 32, CONTENT = 400, CHEST = 5;
    private final HaulJob job;
    private final Cogling c;
    private final List<WorkPoint> sources, deposits;
    /** It still has room, and looks for a second place on this trip. */
    private boolean more;
    private ItemStack found = ItemStack.EMPTY;

    Satchel(HaulJob job, Cogling c, List<WorkPoint> sources, List<WorkPoint> deposits) {
        this.job = job;
        this.c = c;
        this.sources = sources;
        this.deposits = deposits;
    }

    void interrupt() {
        more = false;
        wrong = right = null;
    }

    private boolean hasPlace() {
        return !c.isFull();
    }

    private boolean holds(ItemStack what) {
        for (ItemStack s : c.load().getItems()) if (ItemStack.isSameItemSameComponents(s, what)) return true;
        return false;
    }

    private boolean holdsMail() { return c.load().getItems().stream().anyMatch(PackageItem::isPackage); }

    /** Whatever else lies there that it can bring somewhere. Packages and loose things don't go together: they are brought in different ways. */
    void fill(WorkPoint at, @Nullable ItemPort port) {
        boolean second = more, mail = holdsMail();
        more = false;
        if (port == null || !c.is(Specialty.SORTING_SATCHEL) && (mail || !c.has(Upgrade.RACK) || !Specialty.SORTING_SATCHEL.trades.contains(c.trade()))) return; // a merchant or a cook has its own mind about what comes together
        Set<WorkJob.ItemKey> no = new HashSet<>();
        for (int i = 0; i < port.slots() && hasPlace(); i++) {
            ItemStack seen = port.peek(i, c.loadLimit());
            if (seen.isEmpty() || holds(seen) || PackageItem.isPackage(seen) != mail || no.contains(new WorkJob.ItemKey(seen))) continue;
            int n = fits(at, port, seen);
            ItemStack got = n <= 0 ? ItemStack.EMPTY : port.take(i, n);
            if (got.isEmpty()) {
                no.add(new WorkJob.ItemKey(seen.copyWithCount(1)));
                continue;
            }
            ItemStack over = c.pickUp(got);
            if (!over.isEmpty()) c.spawnAtLocation(over);
        }
        more = !second && !mail && hasPlace() && c.knows(Talent.TWO_STOPS);
    }

    private int fits(WorkPoint at, ItemPort port, ItemStack seen) {
        return job.lets(seen) && !job.isUnsold(seen) && !job.keepsForPost(at, seen) && (job.findDeposit(seen, at.pos()) != null || job.reader(seen, at) != null) ? lots(seen, job.spare(at, port, seen), true) : 0;
    }

    /** A peddler takes as much as makes whole trades, so that there is room for other goods. @param only nothing at all if it isn't enough for one */
    int lots(ItemStack what, int n, boolean only) {
        int most = Math.min(n, c.roomFor(what)), lot = c.is(Specialty.SORTING_SATCHEL) && !holds(what) ? job.lot(what) : 0;
        return lot <= 0 ? most : most >= lot ? most / lot * lot : only ? 0 : most;
    }

    boolean wantsMore(@Nullable WorkPoint chosen) { return more; }

    /** Another place on this trip, if there is anything to get. */
    @Nullable
    WorkPoint next(@Nullable WorkPoint last) {
        if (job.allowed()) for (WorkPoint p : sources) {
            if (p.equals(last) || !job.usable(p.pos()) || !(c.port(p) instanceof ItemPort port)) continue;
            Set<WorkJob.ItemKey> no = new HashSet<>();
            for (int i = 0; i < port.slots(); i++) {
                ItemStack seen = port.peek(i, c.loadLimit());
                if (seen.isEmpty() || PackageItem.isPackage(seen) || !no.add(new WorkJob.ItemKey(seen.copyWithCount(1))) || fits(p, port, seen) <= 0) continue;
                found = seen.copy();
                return p;
            }
        }
        more = false;
        return null;
    }

    ItemStack found() { return found; }

    /** Which of the packages in its arms comes first: the one it took first, or the one whose reader is nearest. */
    int first() {
        int first = -1;
        double least = Double.MAX_VALUE;
        for (int i = 0; i < c.load().getContainerSize(); i++) {
            ItemStack s = c.load().getItem(i);
            if (s.isEmpty()) continue;
            if (first < 0) first = i;
            if (!c.knows(Talent.SHORT_WAY)) break;
            if (job.reader(s, job.from) instanceof ServerPlayer p && p.distanceToSqr(c) < least) {
                least = p.distanceToSqr(c);
                first = i;
            }
        }
        return Math.max(0, first);
    }

    // ------------------------------------------------------------------------------------------------ everything in its place

    @Nullable private WorkPoint wrong, right;
    private ItemStack lost = ItemStack.EMPTY;
    private int chest, slot, clean;
    private long content;

    /** With nothing else to do it goes through the places it delivers to, a few slots at a time. True once it has found something that belongs elsewhere. */
    boolean tidiesUp() {
        if (wrong != null) return true;
        if (deposits.size() < 2 || !c.knows(Talent.PUTS_RIGHT) || !job.sorts() || c.level().getGameTime() < content) return false;
        for (int budget = SLOTS; budget > 0; budget--) {
            if (clean >= deposits.size()) {
                clean = 0;
                content = c.level().getGameTime() + CONTENT;
                return false;
            }
            WorkPoint p = deposits.get(chest % deposits.size());
            ItemPort port = p.amount() == 0 && job.usable(p.pos()) ? c.port(p) : null;
            if (port == null || port.slots() < CHEST || slot >= port.slots()) {
                chest = (chest + 1) % deposits.size();
                slot = 0;
                clean++;
                continue;
            }
            int at = slot++;
            ItemStack s = port.peek(at, c.loadLimit());
            if (s.isEmpty() || !job.lets(s) || isKnown(port, at, s)) continue;
            budget -= 7;
            WorkPoint to = home(p, port, s);
            if (to == null) continue;
            wrong = p;
            right = to;
            lost = s.copyWithCount(1);
            clean = 0;
            return true;
        }
        return false;
    }

    /** It asked about the same thing one slot before. */
    private static boolean isKnown(ItemPort port, int at, ItemStack s) { return at > 0 && ItemStack.isSameItemSameComponents(port.look(at - 1), s); }

    /** Where this belongs rather than here: a package to its address, anything else to where there is more of it. So it always goes from less to more, and comes to an end. */
    @Nullable
    private WorkPoint home(WorkPoint here, ItemPort port, ItemStack s) {
        boolean box = PackageItem.isPackage(s);
        if (box && Mail.fits(c.level(), here.pos(), s) >= 0) return null;
        int most = box ? 0 : WorkJob.count(port, s, Integer.MAX_VALUE);
        WorkPoint best = null;
        for (WorkPoint p : deposits) {
            if (p.equals(here) || p.amount() > 0 || !job.usable(p.pos()) || !(c.port(p) instanceof ItemPort to) || to.slots() < CHEST || !WorkJob.accepts(to, s)) continue;
            if (box) {
                if (Mail.fits(c.level(), p.pos(), s) > 0) return p;
                continue;
            }
            int n = WorkJob.count(to, s, Integer.MAX_VALUE);
            if (n <= most) continue;
            most = n;
            best = p;
        }
        return best;
    }

    /** Only after {@link #tidiesUp} has found something. */
    CoglingStatus putRight() {
        WorkPoint at = wrong;
        switch (job.reach(at)) {
            case MOVING -> { return CoglingStatus.WALKING; }
            case FAILED -> {
                interrupt();
                return CoglingStatus.WORKING;
            }
            case ARRIVED -> { }
        }
        WorkPoint to = right;
        interrupt();
        if (!(c.port(at) instanceof ItemPort port) || !to.equals(home(at, port, lost))) return CoglingStatus.WORKING; // somebody else was quicker
        boolean took = false;
        for (int i = 0; i < port.slots() && c.roomFor(lost) > 0; i++) {
            if (!ItemStack.isSameItemSameComponents(port.look(i), lost)) continue;
            ItemStack got = port.take(i, c.roomFor(lost));
            if (got.isEmpty()) continue;
            ItemStack over = c.pickUp(got);
            if (!over.isEmpty()) c.spawnAtLocation(over);
            took = true;
        }
        if (!took) return CoglingStatus.WORKING;
        job.forget();
        job.sent = to;
        job.handle(at, lost, true);
        return CoglingStatus.WORKING;
    }
}
