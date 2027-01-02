package net.coglings.entity.job;

import com.simibubi.create.AllSoundEvents;
import com.simibubi.create.content.fluids.spout.SpoutBlockEntity;
import com.simibubi.create.content.logistics.filter.FilterItemStack;
import java.util.List;
import net.coglings.Talent;
import net.coglings.Upgrade;
import net.coglings.card.WorkPoint;
import net.coglings.entity.Cogling;
import net.coglings.entity.CoglingStatus;
import net.coglings.entity.Flow;
import net.coglings.entity.Packs;
import net.coglings.entity.Travel;
import net.coglings.ships.Ships;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.FluidType;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import javax.annotation.Nullable;

/**
 * The part of hauling that goes into a pack: fluid with a Tank Pack. It fills up at a "take" block and empties at the "deposit" blocks.
 * A Spout is a loading station: the Cogling stands under it and the Spout pours as it does for buckets.
 */
final class Pouring {
    /** Ticks for a whole pack, and how long it waits at a source that is filling up again itself. */
    private static final int TIME = 80, PATIENCE = 60, TELL_EVERY = 10;
    private final WorkJob job;
    private final Cogling c;
    private final List<WorkPoint> sources, deposits;
    private final FilterItemStack filter;
    @Nullable private WorkPoint at;
    private boolean filling;
    private int waited, from, to, beat;

    Pouring(WorkJob job, Cogling c, List<WorkPoint> sources, List<WorkPoint> deposits, FilterItemStack filter) {
        this.job = job;
        this.c = c;
        this.sources = sources;
        this.deposits = deposits;
        this.filter = filter;
    }

    void interrupt() {
        at = null;
        filling = false;
        waited = beat = 0;
    }

    boolean isFitted() { return c.has(Upgrade.TANK); }
    private int loaded() { return c.packs().tank().getFluidAmount(); }
    /** What may go: a Milker with a Fire Bucket always keeps a bucket for that, or its tank would mostly be empty. */
    private int spare() { return Math.max(0, loaded() - (job instanceof HerdJob && c.knows(Talent.FIRE_BUCKET) ? FluidType.BUCKET_VOLUME : 0)); }
    private int limit() { return c.packs().tank().getCapacity(); }

    /** On its way to a block for this, or pouring. */
    boolean isBusy() { return at != null; }

    /** Has something that belongs into one of the marked blocks, and none of them takes it now. */
    boolean isStuck() { return at == null && isFitted() && spare() > 0 && hasPlace(); }

    /** Whether anything could be poured into one of the deposits at all. */
    boolean hasPlace() {
        for (WorkPoint p : deposits) if (flow(p, false) != null) return true;
        return false;
    }

    @Nullable
    private Flow flow(WorkPoint p, boolean out) {
        if (!job.usable(p.pos()) || job.isAcross(p) && !c.knows(Talent.HOSE)) return null; // items can be thrown, water can't, unless there is a hose for it
        IFluidHandler h = out ? Flow.source(c.level(), p.pos(), p.side()) : Flow.fluids(c.level(), p.pos(), p.side());
        return h == null ? null : new Flow.Fluid(h, f -> filter.test(c.level(), f));
    }

    /** What is in the pack goes out first. A new load is only fetched when there may be one. True when there is something to do. */
    boolean begin(boolean more) {
        if (at == null && isFitted()) choose(more);
        return at != null;
    }

    /** Only while it is busy. */
    CoglingStatus tick() {
        SpoutBlockEntity spout = filling && c.level().getBlockEntity(at.pos()) instanceof SpoutBlockEntity s ? s : null;
        BlockPos under = spout == null ? null : under(at.pos());
        switch (under != null ? c.travel().onto(under) : walk()) {
            case MOVING -> { return CoglingStatus.WALKING; }
            case FAILED -> {
                if (under != null) c.travel().avoid(at.pos());
                interrupt();
                return CoglingStatus.UNREACHABLE;
            }
            case ARRIVED -> { }
        }
        Flow flow = flow(at, filling);
        if (flow == null) {
            interrupt();
            return CoglingStatus.WORKING;
        }
        if (under != null) {
            if (stepUnder(under) > 0.25 && spout.processingTicks < 0 && ++waited < 20) return CoglingStatus.WALKING; // not a drop before it stands right
        } else if (beat == 0) c.act(at.pos());
        boolean far = under == null && !c.travel().inReach(at.pos());
        int most = Math.max(1, limit() * (c.knows(Talent.STRONG_PUMP) ? 2 : 1) / TIME / (far ? 3 : 1));
        int moved = under != null ? spout(spout, flow) : filling ? flow.take(c.packs(), most) : flow.give(c.packs(), Math.min(most, spare()));
        if (!filling && under == null && c.knows(Talent.WIDE_NOZZLE)) moved += others(flow, most);
        if (far && moved > 0) Hose.show(c, at, filling, beat);
        if (moved > 0) {
            waited = 0;
            if (!filling) brought += moved;
            if (under == null && !far && beat % 15 == 0) splash(at.pos());
        } else waited++;
        if (beat++ % TELL_EVERY == 0) c.setAt(at(c.packs()));
        if (filling ? loaded() >= limit() || waited > PATIENCE : spare() == 0 || waited > 5) done();
        return CoglingStatus.WORKING;
    }

    /** With a hose it needn't go all the way, if there is none or if it can see it from here. */
    private Travel.Result walk() {
        if (!c.knows(Talent.HOSE)) return c.travel().to(at.pos());
        if (c.travel().inReach(at.pos())) return c.travel().to(at.pos());
        return job.reach(at);
    }

    private static final int WIDE = 4;

    /** A wide nozzle fills every tank around it at the same time. */
    private int others(Flow first, int most) {
        int all = 0;
        for (WorkPoint p : deposits) {
            if (p.equals(at) || spare() == 0 || Ships.centre(c.level(), p.pos()).distanceToSqr(c.position().add(0, 0.5, 0)) > WIDE * WIDE) continue;
            Flow f = flow(p, false);
            if (f == null || f.storage() == first.storage() || f.room(c.packs()) <= 0) continue;
            int n = f.give(c.packs(), Math.min(most, spare()));
            if (n <= 0) continue;
            all += n;
            if (beat % 15 == 7) splash(p.pos());
        }
        return all;
    }

    /** On this trip, in mB. */
    private int brought;

    private void done() {
        if (!filling && c.workCard().job() == net.coglings.card.Job.HAUL) c.service().add(net.coglings.card.Job.HAUL, brought / 1000); // a bucket counts as one item
        brought = 0;
        boolean full = filling && loaded() > 0;
        if (!filling && deposits.contains(at)) to = (deposits.indexOf(at) + 1) % deposits.size();
        if (full) from = (sources.indexOf(at) + 1) % sources.size();
        interrupt();
        c.setAt(Component.empty());
        if (full) choose(false);
    }

    private void choose(boolean more) {
        Packs p = c.packs();
        interrupt();
        if (spare() > 0) at = target(f -> f.room(p) > 0);
        if (at != null || !more || loaded() >= limit()) return;
        for (int i = 0; i < sources.size(); i++) {
            WorkPoint s = sources.get((from + i) % sources.size());
            Flow flow = flow(s, true);
            if (flow == null || flow.available(p) <= 0) continue;
            // what nobody takes would stay in the pack for good; a cauldron takes a whole bucket or nothing, so what is there already counts too
            FluidStack all = flow instanceof Flow.Fluid f ? f.offer(p, Integer.MAX_VALUE).copy() : FluidStack.EMPTY;
            if (!all.isEmpty()) all.grow(loaded());
            if (target(d -> d.storage() != flow.storage() && d instanceof Flow.Fluid f && f.room(all) > 0) == null) continue;
            filling = true;
            at = s;
            return;
        }
    }

    @Nullable
    private WorkPoint target(java.util.function.Predicate<Flow> takes) {
        for (int i = 0; i < deposits.size(); i++) {
            WorkPoint d = deposits.get((to + i) % deposits.size());
            Flow f = flow(d, false);
            if (f != null && takes.test(f)) return d;
        }
        return null;
    }

    // ------------------------------------------------------------------------------------------------ under a Spout

    /** Where a depot would stand, or the floor right under the nozzle. */
    @Nullable
    private BlockPos under(BlockPos spout) {
        for (int down = 2; down >= 1; down--) if (Travel.canStand(c.level(), spout.below(down)) && c.level().getBlockState(spout.below()).getCollisionShape(c.level(), spout.below()).isEmpty()) return spout.below(down);
        return null;
    }

    /** The last step, so that the jet goes into the pack and not beside it. */
    private double stepUnder(BlockPos under) {
        Vec3 off = Vec3.atBottomCenterOf(under).subtract(c.travel().seenFrom(under)).multiply(1, 0, 1);
        double left = off.length();
        if (left > 0.05) c.shuffle(Ships.turned(c.level(), under, off.scale(Math.min(1, 0.09 / left))));
        return left;
    }

    private int inSpout;

    /** Up to a bucket each time. The Spout pours the way it does into blocks of other mods, with its own jet, splash and sound, and asks the pack how much of it went in. */
    private int spout(SpoutBlockEntity s, Flow flow) {
        if (s.processingTicks > -1 || s.customProcess != null) return s.processingTicks > -1 ? 1 : 0;
        int there = flow.available(c.packs()), before = inSpout;
        inSpout = there;
        if (there <= 0 || there < Math.min(250, c.packs().tank().getSpace()) && there > before) return 0; // still filling up: better wait than pour drop by drop
        WorkPoint here = at;
        s.customProcess = (level, below, spout, fluid, simulate) -> {
            if (!c.isAlive() || at != here || !filling || c.travel().seenFrom(spout.getBlockPos()).multiply(1, 0, 1).distanceToSqr(Vec3.atBottomCenterOf(spout.getBlockPos()).multiply(1, 0, 1)) > 1) return 0; // called away, or pushed aside
            return c.packs().tank().fill(fluid.copyWithAmount(Math.min(fluid.getAmount(), 1000)), simulate ? IFluidHandler.FluidAction.SIMULATE : IFluidHandler.FluidAction.EXECUTE);
        };
        s.processingTicks = SpoutBlockEntity.FILLING_TIME;
        s.notifyUpdate();
        AllSoundEvents.SPOUTING.playOnServer(c.level(), s.getBlockPos(), 0.75F, 0.9F + 0.2F * c.getRandom().nextFloat());
        return 1;
    }

    // ------------------------------------------------------------------------------------------------ what players notice

    private void splash(BlockPos pos) {
        ServerLevel l = (ServerLevel) c.level();
        Vec3 v = Ships.centre(l, pos);
        FluidStack f = c.packs().tank().getFluid();
        var sound = f.isEmpty() ? null : f.getFluidType().getSound(f, filling ? net.neoforged.neoforge.common.SoundActions.BUCKET_FILL : net.neoforged.neoforge.common.SoundActions.BUCKET_EMPTY);
        l.playSound(null, v.x, v.y, v.z, sound != null ? sound : filling ? SoundEvents.BUCKET_FILL : SoundEvents.BUCKET_EMPTY, SoundSource.NEUTRAL, 0.4F, 1.1F);
    }

    private Component at(Packs p) {
        FluidStack f = p.tank().getFluid();
        return f.isEmpty() ? Component.empty() : Component.translatable("create_coglings.goggles.fluid", f.getHoverName(), f.getAmount(), p.tank().getCapacity());
    }
}
