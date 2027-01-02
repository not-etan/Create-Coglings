package net.coglings.entity.job;

import java.util.HashMap;
import java.util.Map;
import net.coglings.CoglingsConfig;
import net.coglings.Upgrade;
import net.coglings.card.WorkPoint;
import net.coglings.entity.Cogling;
import net.minecraft.core.BlockPos;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;

/** A Throwing Arm: what has to go far away is thrown there, as long as that is quicker than to walk there and back. A place that it can't walk to at all is thrown to as well. */
final class Slinger {
    /** Items of one kind in a throw, and ticks for one. */
    static final int LOAD = 16, TIME = 30;
    /** Ticks it takes to walk a block and back again. */
    private static final int WALK = 15;
    private static final int KNOWN = 20 * 60;
    private final WorkJob job;
    private final Cogling c;
    /** How much longer than the straight line the way to a place is, or 0 when there is none, and until when that is taken for granted. */
    private record Way(double detour, long until) {}
    private final Map<BlockPos, Way> ways = new HashMap<>();

    Slinger(WorkJob job, Cogling c) {
        this.job = job;
        this.c = c;
    }

    private Way way(WorkPoint p) {
        Way w = ways.get(p.pos());
        return w == null || w.until < c.level().getGameTime() ? null : w;
    }

    private double far(BlockPos pos) { return Math.sqrt(pos.distToCenterSqr(c.travel().seenFrom(pos).add(0, 0.8, 0))); }
    private boolean sees(WorkPoint p) {
        boolean fine = c.has(Upgrade.PRECISION_ARM);
        return far(p.pos()) <= (fine ? CoglingsConfig.PRECISION_ARM_RANGE : CoglingsConfig.ARM_RANGE).get() && (c.travel().sees(p.pos()) || fine && lobs(p.pos()));
    }

    /** The last place it has looked for an arc from, and to, and whether there was one. */
    private BlockPos lobFrom, lobTo;
    private boolean lob;
    private long lobUntil;

    /** Over a wall, with the better arm. It doesn't look again at every step. */
    private boolean lobs(BlockPos pos) {
        Vec3 eye = net.coglings.ships.Ships.toLocal(c.level(), pos, c.getEyePosition());
        BlockPos at = BlockPos.containing(eye);
        long now = c.level().getGameTime();
        if (at.equals(lobFrom) && pos.equals(lobTo) && now < lobUntil) return lob;
        lobFrom = at;
        lobTo = pos.immutable();
        lobUntil = now + 40;
        return lob = net.coglings.entity.Lob.high(c.level(), c, eye, pos) > 0;
    }

    /** Whether it throws from here. Only once it knows whether there is a way: then it can tell what is quicker. */
    boolean throwsTo(WorkPoint p) {
        if (!c.has(Upgrade.ARM) || c.travel().inReach(p.pos())) return false;
        boolean walks = !c.getNavigation().isDone();
        if (walks && (c.tickCount + c.getId()) % 4 != 0) return false;
        Way w = way(p);
        if (w == null || w.detour > 0 && throwing() >= WALK * (w.detour * far(p.pos()) - 2) / c.stride().haste()) return false;
        if (w.detour == 0 && job instanceof HaulJob && far(p.pos()) <= CoglingsConfig.TOSS.get()) return false; // near enough to toss it all over at once: a ship has come closer
        return sees(p);
    }

    /** What it takes to throw away all that it carries. */
    private int throwing() {
        Map<WorkJob.ItemKey, Integer> all = new HashMap<>();
        for (ItemStack s : c.load().getItems()) if (!s.isEmpty() && !job.holdBack.test(s)) all.merge(new WorkJob.ItemKey(s), s.getCount(), Integer::sum);
        int n = 0;
        for (int k : all.values()) n += (k + LOAD - 1) / LOAD;
        return n * TIME;
    }

    /** On foot, and there is a way. */
    void walks(WorkPoint p) {
        var path = c.getNavigation().getPath();
        if (!c.has(Upgrade.ARM) || path == null || path.isDone() || way(p) != null) return;
        double line = Math.max(1, far(p.pos()));
        ways.put(p.pos().immutable(), new Way(Math.max(1, (path.getNodeCount() - path.getNextNodeIndex()) / line), c.level().getGameTime() + KNOWN));
    }

    /** There is no way. True if it can throw from where it is. */
    boolean throwsAnyway(WorkPoint p) {
        if (!c.has(Upgrade.ARM) || !sees(p)) return false;
        ways.put(p.pos().immutable(), new Way(0, c.level().getGameTime() + KNOWN));
        c.travel().forgive(p.pos());
        return true;
    }

    void fling(WorkPoint p, ItemStack what) { c.fling(p.pos(), what, TIME); }
}
