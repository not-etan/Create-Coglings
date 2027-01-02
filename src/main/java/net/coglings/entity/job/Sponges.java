package net.coglings.entity.job;

import it.unimi.dsi.fastutil.longs.LongArrayFIFOQueue;
import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.function.Predicate;
import javax.annotation.Nullable;
import net.coglings.CoglingsConfig;
import net.coglings.card.PointMode;
import net.coglings.card.WorkCard;
import net.coglings.card.WorkPoint;
import net.coglings.entity.Cogling;
import net.coglings.entity.CoglingStatus;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.BucketPickup;
import net.minecraft.world.level.block.state.BlockState;

/**
 * Dries out a flooded room. Only a swimmer with a sponge on its head does it, so that nobody loses a pond to a chest with sponges in it, and only where the water
 * at its mark is closed in: if it reaches beyond the area it would come back for ever. It goes from the top down and row by row, because water fills every gap that has water on two sides.
 */
final class Sponges {
    private static final int SOAK = 64, ARMFUL = 4, DOWN = 3, UP = 5, LOOK_EVERY = 100, WITHOUT = 600, WRING = 15, PAUSE = 15;
    private static final Predicate<ItemStack> DRY = s -> s.is(Items.SPONGE), WET = s -> s.is(Items.WET_SPONGE), ANY = DRY.or(WET);
    private final Cogling c;
    private final WorkJob job;
    private final WorkCard card;
    private final List<WorkPoint> work, stores;
    private final Supply supply;
    /** What is left to dry, the next to go first. */
    private List<BlockPos> room = List.of();
    /** The mark that the room belongs to, and all of the water it had: once the top is dry the rest may not reach the mark any more. */
    @Nullable private BlockPos mark;
    private final LongOpenHashSet whole = new LongOpenHashSet(), stubborn = new LongOpenHashSet();
    private long lookAt;
    private int pause;
    private boolean told;

    Sponges(Cogling c, WorkJob job, WorkCard card) {
        this.c = c;
        this.job = job;
        this.card = card;
        work = card.points(PointMode.WORK);
        stores = card.points(PointMode.TAKE);
        supply = new Supply(c, job, stores);
    }

    boolean needs(ItemStack s) { return !room.isEmpty() && ANY.test(s); }

    void interrupt() {
        room = List.of();
        lookAt = 0;
        pause = 0;
        supply.forget();
    }

    /** Null when there is nothing to dry, or nothing to dry it with. */
    @Nullable
    CoglingStatus tick(ServerLevel level) {
        if (!CoglingsConfig.SPONGES.get() || !c.swims() || !(card.trade() == net.coglings.card.Trade.MOPPER || c.onHead().is(Items.SPONGE))) {
            tell(false);
            return null;
        }
        long now = level.getGameTime();
        if (room.isEmpty()) {
            if (now < lookAt) return null;
            lookAt = now + LOOK_EVERY;
            look(level);
            if (room.isEmpty()) {
                if (pause > 0) {
                    pause--;
                    lookAt = 0;
                    return CoglingStatus.WORKING;
                }
                CoglingStatus s = supply.held(WET) > 0 ? wring(level) : null;
                if (s == null || s == CoglingStatus.UNREACHABLE) s = supply.giveBack(ANY);
                if (s != null) lookAt = 0;
                return s;
            }
        }
        if (pause > 0) {
            pause--;
            return CoglingStatus.WORKING;
        }
        if (supply.held(DRY) == 0) {
            CoglingStatus s = supply.held(WET) > 0 ? wring(level) : supply.fetch(ANY, x -> true, 1, ARMFUL);
            if (s == CoglingStatus.STUCK || s == CoglingStatus.UNREACHABLE) {
                interrupt();
                lookAt = now + WITHOUT;
                return null;
            }
            return s == null ? CoglingStatus.WORKING : s;
        }
        BlockPos spot = room.get(0);
        switch (c.travel().near(spot, CoglingsConfig.TOSS.get())) {
            case MOVING -> { return CoglingStatus.WALKING; }
            case FAILED -> {
                interrupt();
                lookAt = now + WITHOUT;
                return CoglingStatus.UNREACHABLE;
            }
            case ARRIVED -> { }
        }
        soak(level, spot);
        pause = PAUSE;
        look(level);
        return CoglingStatus.WORKING;
    }

    /** At the chest the sponges came from. */
    @Nullable
    private CoglingStatus wring(ServerLevel level) {
        for (WorkPoint p : stores) {
            if (!job.usable(p.pos())) continue;
            switch (c.travel().to(p.pos())) {
                case MOVING -> { return CoglingStatus.WALKING; }
                case FAILED -> { continue; }
                case ARRIVED -> { }
            }
            int n = supply.held(WET);
            supply.use(WET, n);
            ItemStack over = c.pickUp(new ItemStack(Items.SPONGE, n));
            if (!over.isEmpty()) c.spawnAtLocation(over);
            c.act(p.pos());
            level.playSound(null, c.blockPosition(), SoundEvents.WET_SPONGE_PLACE, SoundSource.NEUTRAL, 0.8F, 1.1F);
            level.sendParticles(ParticleTypes.FALLING_WATER, c.getX(), c.getY() + 0.8, c.getZ(), 6 * n, 0.25, 0.1, 0.25, 0);
            pause = WRING * n;
            return CoglingStatus.WORKING;
        }
        return CoglingStatus.UNREACHABLE;
    }

    private void tell(boolean leaks) {
        if (leaks) c.setAt(Component.translatable("create_coglings.goggles.leaks"));
        else if (told) c.setAt(Component.empty());
        told = leaks;
    }

    // ------------------------------------------------------------------------------------------------ the room

    private void look(ServerLevel level) {
        room = List.of();
        boolean leaks = false;
        for (WorkPoint p : work) {
            if (!job.usable(p.pos())) continue;
            boolean same = p.pos().equals(mark);
            LongArrayFIFOQueue next = new LongArrayFIFOQueue();
            LongOpenHashSet water = new LongOpenHashSet();
            for (BlockPos q : BlockPos.betweenClosed(p.pos().offset(-1, -DOWN, -1), p.pos().offset(1, UP, 1))) if (isWater(level, q) && water.add(q.asLong())) next.enqueue(q.asLong());
            if (same) for (long l : whole) if (isWater(level, BlockPos.of(l)) && water.add(l)) next.enqueue(l);
            if (water.isEmpty()) {
                if (same) mark = null;
                continue;
            }
            if (!fill(level, p.pos(), next, water)) {
                leaks = true;
                continue;
            }
            List<BlockPos> l = new ArrayList<>();
            for (long w : water) {
                BlockPos q = BlockPos.of(w);
                if (level.getFluidState(q).isSource() && !stubborn.contains(w)) l.add(q);
            }
            if (l.isEmpty()) continue; // what still flows runs dry by itself
            l.sort(Comparator.<BlockPos>comparingInt(q -> -q.getY()).thenComparingInt(BlockPos::getX).thenComparingInt(BlockPos::getZ));
            if (!same) whole.clear();
            whole.addAll(water);
            mark = p.pos();
            room = l;
            leaks = false;
            break;
        }
        tell(leaks);
    }

    private static boolean isWater(ServerLevel level, BlockPos p) { return level.isLoaded(p) && level.getFluidState(p).is(FluidTags.WATER); }

    /** All the water that belongs together. False as soon as some of it is outside the area. */
    private boolean fill(ServerLevel level, BlockPos middle, LongArrayFIFOQueue next, LongOpenHashSet water) {
        int r = card.radius();
        while (!next.isEmpty()) {
            BlockPos p = BlockPos.of(next.dequeueLong());
            if (Math.abs(p.getX() - middle.getX()) > r || Math.abs(p.getZ() - middle.getZ()) > r || p.getY() < middle.getY() - DOWN || p.getY() > middle.getY() + UP) return false;
            for (Direction d : Direction.values()) {
                BlockPos q = p.relative(d);
                if (!level.isLoaded(q)) return false;
                if (isWater(level, q) && water.add(q.asLong())) next.enqueue(q.asLong());
            }
        }
        return true;
    }

    /** One sponge full, and then to the end of the row. */
    private void soak(ServerLevel level, BlockPos spot) {
        int n = 0;
        BlockPos last = spot;
        for (BlockPos p : room) {
            if (n >= SOAK && (p.getX() != last.getX() || p.getY() != last.getY())) break;
            last = p;
            if (may(level, p) && dry(level, p)) n++;
            else stubborn.add(p.asLong());
        }
        if (n == 0) return;
        supply.use(DRY, 1);
        ItemStack over = c.pickUp(new ItemStack(Items.WET_SPONGE));
        if (!over.isEmpty()) c.spawnAtLocation(over);
        c.toss(spot, new ItemStack(Items.SPONGE), false);
        level.playSound(null, spot, SoundEvents.SPONGE_ABSORB, SoundSource.BLOCKS, 1F, 1F);
        c.service().add(net.coglings.card.Job.MAINTAIN, 1);
        c.award("job/dry");
    }

    /** Land claims have their say, as if a player took the water away. */
    private boolean may(ServerLevel level, BlockPos p) { return level.mayInteract(c.hands(), p) && !net.neoforged.neoforge.common.NeoForge.EVENT_BUS.post(new net.neoforged.neoforge.event.level.BlockEvent.BreakEvent(level, p, level.getBlockState(p), c.hands())).isCanceled(); }

    /** As the sponge of the game does it. */
    private boolean dry(ServerLevel level, BlockPos p) {
        BlockState s = level.getBlockState(p);
        if (s.getBlock() instanceof BucketPickup b) b.pickupBlock(null, level, p, s);
        else if (s.is(Blocks.KELP) || s.is(Blocks.KELP_PLANT) || s.is(Blocks.SEAGRASS) || s.is(Blocks.TALL_SEAGRASS)) {
            Block.dropResources(s, level, p, null);
            level.setBlock(p, Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
        }
        return level.getFluidState(p).isEmpty();
    }
}
