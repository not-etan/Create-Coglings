package net.coglings.entity.job;

import com.simibubi.create.content.logistics.filter.FilterItemStack;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import net.coglings.CoglingsConfig;
import net.coglings.Upgrade;
import net.coglings.card.PointMode;
import net.coglings.card.WorkCard;
import net.coglings.card.WorkPoint;
import net.coglings.entity.Cogling;
import net.coglings.entity.CoglingStatus;
import net.coglings.entity.Flow;
import net.coglings.entity.ItemPort;
import net.coglings.entity.Toss;
import net.coglings.entity.Travel;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import javax.annotation.Nullable;

/** Moves items from the "take" blocks to the "deposit" blocks, one kind of item per trip. */
public class HaulJob extends WorkJob {
    private static final int SLOTS_PER_TICK = 32;
    private final List<WorkPoint> sources;
    private final FilterItemStack filter;
    private final Set<ItemKey> refused = new HashSet<>();
    private WorkPoint source;
    private ItemStack wanted = ItemStack.EMPTY;
    private int point, slot, sincePoint, rest;
    /** What goes into a Tank Pack and a Battery Pack. */
    private final List<Pouring> packs;

    public HaulJob(Cogling c, WorkCard card) {
        super(c, card);
        sources = card.points(PointMode.TAKE);
        filter = CardFilter.of(card);
        mixed = card.points().stream().map(WorkPoint::ship).distinct().count() > 1;
        packs = List.of(new Pouring(Pouring.Kind.FLUID, this, c, sources, deposits, filter), new Pouring(Pouring.Kind.ENERGY, this, c, sources, deposits, filter));
    }

    @Override
    public void interrupt() {
        super.interrupt();
        source = null;
        refused.clear();
        sincePoint = slot = rest = throwing = 0;
        poured = false;
        packs.forEach(Pouring::interrupt);
    }

    @Override
    public CoglingStatus tick() {
        if (throwing > 0) {
            throwing--;
            return CoglingStatus.WORKING;
        }
        if (c.isCarrying()) return deliver();
        for (Pouring p : packs) if (p.isBusy()) return p.tick();
        if (source == null && !poured) { // items, fluid and energy take turns; what is in a pack already goes out even when the lookout says stop
            poured = true;
            for (Pouring p : packs) if (p.begin(allowed())) {
                flows = true;
                return p.tick();
            }
        }
        if (!allowed()) {
            source = null;
            if (rest-- <= 0) pause(20);
            return unreachableOr(CoglingStatus.WATCHING);
        }
        if (sources.isEmpty() || deposits.isEmpty()) return CoglingStatus.NOTHING;
        if (source == null) {
            if (rest-- > 0) return unreachableOr(needs != null ? CoglingStatus.UNFIT : stuck ? CoglingStatus.BLOCKED : CoglingStatus.NOTHING);
            if (!search()) return c.status().isStationed() ? CoglingStatus.NOTHING : c.status();
        }
        switch (reach(source)) {
            case MOVING -> { return CoglingStatus.WALKING; }
            case FAILED -> { source = null; return unreachableOr(CoglingStatus.UNREACHABLE); }
            case ARRIVED -> { }
        }
        ItemPort port = c.port(source);
        boolean took = false;
        // leave behind what no deposit has room for, so nothing gets stuck in the Cogling's arms
        if (port != null && findDeposit(wanted, source.pos()) != null) for (int i = 0; i < port.slots() && c.roomFor(wanted) > 0; i++) {
            ItemStack seen = port.peek(i, c.roomFor(wanted));
            if (seen.isEmpty() || !ItemStack.isSameItemSameComponents(seen, wanted)) continue;
            ItemStack got = port.take(i, c.roomFor(wanted));
            if (got.isEmpty()) continue;
            ItemStack over = c.pickUp(got);
            if (!over.isEmpty()) c.spawnAtLocation(over);
            took = true;
        }
        if (took) {
            noRoom = false;
            rounds = 0;
            handle(source, wanted, true);
        }
        source = null;
        slot = sincePoint = 0;
        poured = false;
        return CoglingStatus.WORKING;
    }

    // ------------------------------------------------------------------------------------------------ over the rail

    private static final int GAP_KNOWN = 20 * 60;
    /** Marks with no way to them, but within a throw, and until when that is taken for granted. */
    private final Map<BlockPos, Long> gaps = new HashMap<>();
    /** The marks are on more than one side: ship and shore, or two ships. */
    private final boolean mixed;
    private int throwing;

    @Override protected boolean isAcross(WorkPoint p) { return mixed && super.isAcross(p); }

    /** It never changes ships. What is on the other side is tossed over, or caught. */
    @Override
    protected Travel.Result reach(WorkPoint p) {
        int range = CoglingsConfig.TOSS.get();
        if (isAcross(p)) return c.travel().across(p.pos(), range);
        long now = c.level().getGameTime();
        if (gaps.getOrDefault(p.pos(), 0L) < now) {
            Travel.Result r = c.travel().to(p.pos());
            if (r != Travel.Result.FAILED) return r;
            gaps.put(p.pos(), now + GAP_KNOWN);
        }
        Travel.Result r = c.travel().across(p.pos(), range);
        if (r == Travel.Result.FAILED) gaps.remove(p.pos());
        return r;
    }

    @Override
    protected void handle(WorkPoint p, ItemStack what, boolean taken) {
        if (c.travel().inReach(p.pos())) super.handle(p, what, taken);
        else {
            c.toss(p.pos(), what, taken);
            throwing = Toss.TIME; // one thing in the air at a time
        }
    }

    @Override
    protected CoglingStatus unreachableOr(CoglingStatus other) {
        if (mixed) for (WorkPoint p : card.points()) if (p.mode() != PointMode.WATCH && isAcross(p) && !usable(p.pos())) return CoglingStatus.AWAY;
        return super.unreachableOr(other);
    }

    private boolean poured, flows, stuck;
    @Nullable private Upgrade needs;

    /** Then every source is asked again. */
    private void pause(int ticks) {
        rest = ticks;
        poured = false;
    }

    /** The part without which nothing on this card can be hauled. */
    @Nullable
    private Upgrade lacks() {
        boolean fluid = false, energy = false;
        for (WorkPoint p : sources) if (usable(p.pos())) {
            if (c.port(p) != null) return null;
            fluid |= Flow.fluids(c.level(), p.pos(), p.side()) != null;
            energy |= Flow.energy(c.level(), p.pos(), p.side(), true) != null;
        }
        return fluid && !c.has(Upgrade.TANK) ? Upgrade.TANK : !fluid && energy && !c.has(Upgrade.BATTERY) ? Upgrade.BATTERY : null;
    }

    /** Looks through a few slots per tick, so huge storages cost no more than small ones. True once a source was chosen. */
    private boolean search() {
        for (int budget = SLOTS_PER_TICK; budget > 0; budget--) {
            if (sincePoint >= sources.size()) { // every source looked at: nothing to do for a second
                sincePoint = 0;
                List<ItemKey> kept = List.copyOf(refused);
                refused.clear();
                pause(flows ? 1 : 20);
                flows = false;
                stuck = false;
                for (Pouring p : packs) stuck |= p.isStuck();
                needs = lacks();
                noRoom = !kept.isEmpty() && (noRoom || rounds++ % 5 == 0 && isNoRoom(kept));
                c.setAt(needs == null ? Component.empty() : needs.item().getDescription());
                return false;
            }
            WorkPoint p = sources.get(point % sources.size());
            ItemPort port = usable(p.pos()) ? c.port(p) : null;
            if (port == null || slot >= port.slots()) {
                nextPoint();
                continue;
            }
            ItemStack seen = port.peek(slot++, c.loadLimit());
            if (seen.isEmpty() || !filter.test(c.level(), seen)) continue;
            ItemKey key = new ItemKey(seen);
            if (refused.contains(key)) continue;
            if (findDeposit(seen, p.pos()) == null) {
                refused.add(key);
                budget -= 7; // asking every deposit is the expensive part
                continue;
            }
            source = p;
            wanted = seen.copy();
            refused.clear();
            nextPoint();
            sincePoint = 0;
            return true;
        }
        return false;
    }

    /** At the end of a round: there would be something to bring, and it is only that everything is full. */
    private boolean noRoom;
    private int rounds;
    @Override public boolean lacksRoom() { return noRoom; }

    private boolean isNoRoom(List<ItemKey> kept) {
        for (ItemKey k : kept.subList(0, Math.min(4, kept.size()))) if (filled(k.stack())) return true;
        return isAllFull();
    }

    private void nextPoint() {
        point = (point + 1) % sources.size();
        slot = 0;
        sincePoint++;
    }

}
