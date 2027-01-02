package net.coglings.entity.job;

import com.simibubi.create.foundation.utility.BlockHelper;
import java.util.ArrayList;
import java.util.List;
import javax.annotation.Nullable;
import net.coglings.CoglingsConfig;
import net.coglings.Specialty;
import net.coglings.Talent;
import net.coglings.card.Job;
import net.coglings.entity.Claims;
import net.coglings.entity.Cogling;
import net.coglings.entity.CoglingStatus;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;

/** A Builder with an Earth Scoop: what the plan needs room for, and is only earth and rock, goes before it builds. And where the house would stand on nothing, some of it goes back. */
final class Terrain {
    private static final int FULL = 400, DEEP = 4;
    private final Cogling c;
    private final Plan plan;
    private final Supply supply;
    final Ground ground;
    private final Swing swing;
    @Nullable private BlockPos spot, hole;
    private int blows;
    /** Until when none of its chests has room for more earth. */
    private long full;
    private boolean emptying;

    Terrain(Cogling c, Plan plan, Supply supply) {
        this.c = c;
        this.plan = plan;
        this.supply = supply;
        ground = new Ground(c);
        swing = new Swing(c);
    }

    void interrupt() {
        if (spot != null) Claims.release(c.level(), spot, c.getUUID());
        spot = hole = null;
        blows = 0;
        emptying = false;
    }

    boolean isBusy() { return spot != null || hole != null || emptying; }

    /** With the same look around as for what is to be built. */
    boolean choose(ServerLevel level, WorkJob job) {
        interrupt();
        if (!c.is(Specialty.EARTH_SCOOP) || !plan.exists()) return false;
        if (c.knows(Talent.FILL_IN)) for (BlockPos p : plan.under()) {
            BlockPos low = null;
            for (int d = 1; d <= DEEP; d++) {
                BlockPos q = p.below(d);
                if (!level.isLoaded(q) || !level.getBlockState(q).canBeReplaced()) break;
                low = d == DEEP && level.getBlockState(q.below()).canBeReplaced() ? null : q; // too deep to fill
            }
            if (low == null || !job.usable(low) || !level.mayInteract(c.hands(), low) || Ground.earthIn(supply) == null) continue;
            if (hole == null || low.distSqr(c.blockPosition()) < hole.distSqr(c.blockPosition())) hole = low;
        }
        if (level.getGameTime() >= full) {
            double least = Double.MAX_VALUE;
            for (BlockPos p : plan.natural(level)) {
                double d = -1000.0 * p.getY() + Math.sqrt(p.distToCenterSqr(c.position())) + (p.equals(c.blockPosition().below()) ? 50 : 0);
                if (d >= least || !job.usable(p) || !Claims.isFree(level, p, c.getUUID()) || !ground.mayDig(level, p)) continue;
                least = d;
                spot = p;
            }
        }
        if (spot != null) hole = null;
        return isBusy();
    }

    /** Null when that is done. */
    @Nullable
    CoglingStatus tick(ServerLevel level, WorkJob job) {
        if (emptying) {
            CoglingStatus s = supply.giveBack(x -> true);
            if (s != null) return s;
            emptying = false;
            if (c.isCarrying()) full = level.getGameTime() + FULL;
            return null;
        }
        if (hole != null) return fill(level);
        BlockPos p = spot;
        BlockState state = level.getBlockState(p);
        if (!Claims.claim(level, p, c.getUUID()) || !ground.mayDig(level, p)) {
            interrupt();
            return null;
        }
        if (c.isFull() || c.roomFor(Ground.tool(state).is(net.minecraft.world.item.Items.IRON_SHOVEL) ? new ItemStack(state.getBlock()) : new ItemStack(net.minecraft.world.item.Items.COBBLESTONE)) == 0) {
            interrupt();
            emptying = true;
            return CoglingStatus.WORKING;
        }
        switch (c.travel().near(p, 4)) {
            case MOVING -> { return CoglingStatus.WALKING; }
            case FAILED -> {
                interrupt();
                return CoglingStatus.UNREACHABLE;
            }
            case ARRIVED -> { }
        }
        c.travel().stop();
        if (blows % 9 == 0) {
            c.face(p);
            c.swing(p);
            level.levelEvent(2001, p, Block.getId(state));
        }
        ItemStack tool = Ground.tool(state);
        if (++blows < swing.time(Ground.ticks(level, p, state, tool))) return CoglingStatus.WORKING;
        if (!take(level, p, state, tool)) c.travel().avoid(p);
        else if (c.knows(Talent.WIDE_SCOOP)) {
            int more = 0;
            List<BlockPos> natural = new ArrayList<>(plan.natural(level));
            for (BlockPos q : natural) if (more < 2 && !c.isFull() && q.distManhattan(p) <= 2 && q.getY() >= p.getY() && !q.equals(c.blockPosition().below()) && job.usable(q) && ground.mayDig(level, q) && Claims.isFree(level, q, c.getUUID()) && take(level, q, level.getBlockState(q), Ground.tool(level.getBlockState(q)))) more++;
        }
        ground.lights(level, supply.stores(), true);
        interrupt();
        return null;
    }

    private boolean take(ServerLevel level, BlockPos p, BlockState state, ItemStack tool) {
        BlockHelper.destroyBlockAs(level, p, c.hands(), tool, 1F, this::keep);
        if (level.getBlockState(p) == state) return false; // a protection mod said no
        ground.finds(p, state, this::keep);
        swing.blow();
        c.act(p);
        c.spend(CoglingsConfig.ACTION_COST.get());
        c.service().add(Job.MAINTAIN, 1);
        c.award("step/scoop");
        return true;
    }

    private void keep(ItemStack s) {
        ItemStack over = c.pickUp(s);
        if (!over.isEmpty()) c.spawnAtLocation(over);
    }

    private CoglingStatus fill(ServerLevel level) {
        BlockPos p = hole;
        if (!level.getBlockState(p).canBeReplaced()) {
            hole = null;
            return null;
        }
        CoglingStatus s = supply.fetch(Ground::isEarth, Ground::isEarth, 1, 16);
        if (s == CoglingStatus.STUCK || s == CoglingStatus.UNREACHABLE) hole = null;
        if (s != null) return hole == null ? null : s;
        switch (c.travel().near(p, 4)) {
            case MOVING -> { return CoglingStatus.WALKING; }
            case FAILED -> { hole = null; return CoglingStatus.UNREACHABLE; }
            case ARRIVED -> { }
        }
        if (!level.isUnobstructed(null, net.minecraft.world.phys.shapes.Shapes.create(new net.minecraft.world.phys.AABB(p))) || !ground.fill(level, p, supply)) c.travel().avoid(p);
        else {
            c.service().add(Job.MAINTAIN, 1);
            BlockPos up = p.above();
            if (plan.under().contains(up) || !level.getBlockState(up).canBeReplaced() || plan.wants(up)) up = null;
            hole = up;
            return CoglingStatus.WORKING;
        }
        hole = null;
        return null;
    }
}
