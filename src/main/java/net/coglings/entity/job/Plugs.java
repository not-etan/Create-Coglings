package net.coglings.entity.job;

import it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap;
import it.unimi.dsi.fastutil.longs.LongArrayFIFOQueue;
import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.function.Predicate;
import javax.annotation.Nullable;
import net.coglings.CoglingsConfig;
import net.coglings.Talent;
import net.coglings.entity.Cogling;
import net.coglings.entity.CoglingStatus;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.EmptyBlockGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.FallingBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.phys.AABB;

/**
 * A mopper with a Bung Bag: where a flooded room has a narrow hole, it plugs that first. A hole is a gap in one layer of blocks that is closed all around.
 * Looking from the outside, the first ones on the way to the mark are those to be plugged, so the room stays as large as it is.
 */
final class Plugs {
    private static final int STEP = 8, ALL = 6, ALL_WIDE = 18;
    /** One gap: its cells, and the direction that leads through it. */
    private record Hole(List<BlockPos> cells, Direction.Axis through) {}
    private final Cogling c;
    private final Supply supply;
    private final ArrayDeque<BlockPos> plan = new ArrayDeque<>();
    /** A hole for a door: its lower half, and which way it leads. */
    @Nullable private Hole door;

    Plugs(Cogling c, Supply supply) {
        this.c = c;
        this.supply = supply;
    }

    boolean isBusy() { return !plan.isEmpty() || door != null; }

    void interrupt() {
        plan.clear();
        door = null;
    }

    private static boolean isPlant(BlockState s) { return s.is(Blocks.KELP) || s.is(Blocks.KELP_PLANT) || s.is(Blocks.SEAGRASS) || s.is(Blocks.TALL_SEAGRASS); }
    /** What water goes through. */
    private static boolean isOpen(ServerLevel level, BlockPos p) {
        BlockState s = level.getBlockState(p);
        return s.getFluidState().is(FluidTags.WATER) || s.canBeReplaced();
    }
    private static boolean canFill(ServerLevel level, BlockPos p) {
        BlockState s = level.getBlockState(p);
        return s.canBeReplaced() || isPlant(s);
    }

    /** True when it knows how to make the room around this mark tight. */
    boolean find(ServerLevel level, BlockPos mark, int r, int down, int up, LongOpenHashSet inside) {
        interrupt();
        int side = c.knows(Talent.WIDE_PLUGS) ? 3 : 2, most = c.knows(Talent.WIDE_PLUGS) ? 9 : 2;
        Long2ObjectOpenHashMap<Hole>[] holes = new Long2ObjectOpenHashMap[]{new Long2ObjectOpenHashMap<Hole>(), new Long2ObjectOpenHashMap<Hole>(), new Long2ObjectOpenHashMap<Hole>()};
        BlockPos low = mark.offset(-r, -down, -r), high = mark.offset(r, up, r);
        if (!level.hasChunksAt(low.offset(-1, 0, -1), high.offset(1, 0, 1))) return false;
        for (BlockPos p : BlockPos.betweenClosed(low, high)) if (level.getFluidState(p).is(FluidTags.WATER)) for (Direction.Axis a : Direction.Axis.values()) {
            if (holes[a.ordinal()].containsKey(p.asLong())) continue;
            Hole h = gap(level, p.immutable(), a, side, most);
            if (h != null) for (BlockPos q : h.cells) holes[a.ordinal()].put(q.asLong(), h);
        }
        // from outside inwards, up to the first hole
        LongArrayFIFOQueue next = new LongArrayFIFOQueue();
        LongOpenHashSet out = new LongOpenHashSet();
        Set<Hole> first = new LinkedHashSet<>();
        BlockPos lower = low.offset(-1, -1, -1), upper = high.offset(1, 1, 1);
        for (BlockPos p : BlockPos.betweenClosed(lower, upper)) {
            boolean rim = p.getX() == lower.getX() || p.getX() == upper.getX() || p.getZ() == lower.getZ() || p.getZ() == upper.getZ() || p.getY() == lower.getY() || p.getY() == upper.getY();
            if (rim && level.getFluidState(p).is(FluidTags.WATER) && out.add(p.asLong())) next.enqueue(p.asLong());
        }
        while (!next.isEmpty()) {
            BlockPos p = BlockPos.of(next.dequeueLong());
            for (Direction d : Direction.values()) {
                BlockPos q = p.relative(d);
                if (!isWithin(q, low, high) || !level.getFluidState(q).is(FluidTags.WATER)) continue;
                Hole h = holes[d.getAxis().ordinal()].get(q.asLong());
                if (h != null) first.add(h);
                else if (out.add(q.asLong())) next.enqueue(q.asLong());
            }
        }
        // from the mark outwards: only holes that this room has
        LongOpenHashSet room = new LongOpenHashSet(), shut = new LongOpenHashSet();
        for (Hole h : first) for (BlockPos q : h.cells) shut.add(q.asLong());
        for (long l : inside) if (near(BlockPos.of(l), mark) && !shut.contains(l)) {
            if (out.contains(l)) return false;
            if (room.add(l)) next.enqueue(l);
        }
        if (room.isEmpty()) return false;
        Set<Hole> needed = new LinkedHashSet<>();
        while (!next.isEmpty()) {
            BlockPos p = BlockPos.of(next.dequeueLong());
            for (Direction d : Direction.values()) {
                BlockPos q = p.relative(d);
                if (shut.contains(q.asLong())) {
                    for (Hole h : first) if (h.cells.contains(q)) needed.add(h);
                    continue;
                }
                if (!level.getFluidState(q).is(FluidTags.WATER)) continue;
                if (!isWithin(q, low, high) || out.contains(q.asLong())) return false;
                if (room.add(q.asLong())) next.enqueue(q.asLong());
            }
        }
        int n = 0;
        for (Hole h : needed) n += h.cells.size();
        if (n == 0 || n > (c.knows(Talent.WIDE_PLUGS) ? ALL_WIDE : ALL)) return false;
        boolean hangs = c.knows(Talent.DOORMAN) && (supply.held(DOOR) > 0 || supply.with(DOOR) != null);
        for (Hole h : needed) {
            if (hangs && door == null && isDoorway(level, h)) door = h;
            else plan.addAll(h.cells);
        }
        return true;
    }

    private static boolean near(BlockPos p, BlockPos mark) { return Math.abs(p.getX() - mark.getX()) <= 1 && Math.abs(p.getZ() - mark.getZ()) <= 1 && Math.abs(p.getY() - mark.getY()) <= 3; }
    private static boolean isWithin(BlockPos p, BlockPos a, BlockPos b) { return p.getX() >= a.getX() && p.getX() <= b.getX() && p.getY() >= a.getY() && p.getY() <= b.getY() && p.getZ() >= a.getZ() && p.getZ() <= b.getZ(); }

    /** The gap in this layer that a cell belongs to, or null when it is too large or can't be filled. */
    @Nullable
    private static Hole gap(ServerLevel level, BlockPos p, Direction.Axis through, int side, int most) {
        List<BlockPos> l = new ArrayList<>(List.of(p));
        BlockPos min = p, max = p;
        for (int i = 0; i < l.size(); i++) {
            if (!canFill(level, l.get(i))) return null;
            for (Direction d : Direction.values()) if (d.getAxis() != through) {
                BlockPos q = l.get(i).relative(d);
                if (l.contains(q) || !isOpen(level, q)) continue;
                l.add(q);
                min = BlockPos.min(min, q);
                max = BlockPos.max(max, q);
                if (l.size() > most || max.getX() - min.getX() >= side || max.getY() - min.getY() >= side || max.getZ() - min.getZ() >= side) return null;
            }
        }
        return new Hole(l, through);
    }

    private static final Predicate<ItemStack> DOOR = s -> s.getItem() instanceof BlockItem b && b.getBlock() instanceof DoorBlock d && d.type().canOpenByHand();
    private static final Predicate<ItemStack> BLOCK = s -> s.getItem() instanceof BlockItem b && !(b.getBlock() instanceof EntityBlock) && !(b.getBlock() instanceof FallingBlock) && !s.is(net.minecraft.world.item.Items.SPONGE) && !s.is(net.minecraft.world.item.Items.WET_SPONGE) && b.getBlock().defaultBlockState().isCollisionShapeFullBlock(EmptyBlockGetter.INSTANCE, BlockPos.ZERO);

    private static boolean isDoorway(ServerLevel level, Hole h) {
        if (h.through == Direction.Axis.Y || h.cells.size() != 2) return false;
        BlockPos low = BlockPos.min(h.cells.get(0), h.cells.get(1)), high = BlockPos.max(h.cells.get(0), h.cells.get(1));
        return high.equals(low.above()) && level.getBlockState(low.below()).isFaceSturdy(level, low.below(), Direction.UP);
    }

    /** The same as the wall around the hole, if there is some of it. */
    private Predicate<ItemStack> wall(ServerLevel level, BlockPos p) {
        for (Direction d : Direction.values()) {
            Item i = level.getBlockState(p.relative(d)).getBlock().asItem();
            Predicate<ItemStack> same = s -> s.is(i);
            if (BLOCK.test(new ItemStack(i)) && (supply.held(same) > 0 || supply.with(same) != null)) return same;
        }
        return BLOCK;
    }

    /** Null when all holes are shut. STUCK when it has nothing to fill them with. */
    @Nullable
    CoglingStatus tick(ServerLevel level) {
        boolean hangs = plan.isEmpty();
        BlockPos p = hangs ? BlockPos.min(door.cells.get(0), door.cells.get(1)) : plan.peek();
        Predicate<ItemStack> what = hangs ? DOOR : wall(level, p);
        CoglingStatus s = supply.fetch(what, x -> what.test(x) || BLOCK.test(x) || DOOR.test(x), 1, hangs ? 1 : plan.size());
        if (s == CoglingStatus.STUCK || s == CoglingStatus.UNREACHABLE) interrupt();
        if (s != null) return s;
        switch (c.travel().near(p, CoglingsConfig.TOSS.get())) {
            case MOVING -> { return CoglingStatus.WALKING; }
            case FAILED -> { interrupt(); return CoglingStatus.UNREACHABLE; }
            case ARRIVED -> { }
        }
        if (c.tickCount % STEP != 0 || !level.getEntitiesOfClass(LivingEntity.class, hangs ? new AABB(p).expandTowards(0, 1, 0) : new AABB(p)).isEmpty()) return CoglingStatus.WORKING; // nobody gets walled in
        ItemStack held = ItemStack.EMPTY;
        for (ItemStack i : c.load().getItems()) if (held.isEmpty() && what.test(i)) held = i;
        Item kind = held.getItem();
        BlockState state = Block.byItem(kind).defaultBlockState();
        boolean done;
        if (hangs) {
            Direction way = Direction.get(Direction.AxisDirection.POSITIVE, door.through);
            state = state.setValue(DoorBlock.FACING, way);
            done = Placing.put(c, level, p, state);
            if (done) level.setBlock(p.above(), state.setValue(DoorBlock.HALF, DoubleBlockHalf.UPPER), Block.UPDATE_ALL);
            door = null;
        } else {
            plan.poll();
            done = canFill(level, p) && Placing.put(c, level, p, state);
        }
        if (!done) {
            interrupt();
            return CoglingStatus.STUCK;
        }
        c.toss(p, new ItemStack(kind), false);
        c.service().add(net.coglings.card.Job.MAINTAIN, 1);
        supply.use(i -> i.is(kind), 1);
        level.playSound(null, p, SoundEvents.SLIME_BLOCK_PLACE, SoundSource.BLOCKS, 0.6F, 0.8F);
        level.sendParticles(ParticleTypes.BUBBLE, p.getX() + 0.5, p.getY() + 0.5, p.getZ() + 0.5, 15, 0.5, 0.5, 0.5, 0.05);
        return isBusy() ? CoglingStatus.WORKING : null;
    }

    boolean isMine(ItemStack s) { return BLOCK.test(s) || DOOR.test(s); }
}
