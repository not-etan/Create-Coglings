package net.coglings.entity.job;

import it.unimi.dsi.fastutil.longs.LongArrayFIFOQueue;
import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import java.util.ArrayDeque;
import java.util.List;
import java.util.function.Predicate;
import javax.annotation.Nullable;
import net.coglings.Talent;
import net.coglings.card.WorkPoint;
import net.coglings.entity.Cogling;
import net.coglings.entity.CoglingStatus;
import net.coglings.entity.Noise;
import net.coglings.entity.Travel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.common.Tags;

/** A lamplighter with a Torch Quiver: it doesn't keep to a box, it follows the floor down into the dark. Outdoors it keeps to its area. */
final class Caves {
    static final int ARMFUL = 32;
    private static final int WIDE = 48, DOWN = 24, DEEP = 48, UP = 16, CELLS = 48, MOST = 20000, REST = 200, DROP = 3;
    private static final int SCARED = 600, FLARES = 40, BURNS = 60, GLOWS = 200;
    private static final int LID = 3, ORE = 7, SHORE = 2, LAKE = 400, ARM = 6;
    private static final double SEES = 8;
    private final Cogling c;
    private final WorkJob job;
    private final List<WorkPoint> work;
    private final int radius;
    private final Supply supply;
    private final LongArrayFIFOQueue queue = new LongArrayFIFOQueue();
    private final LongOpenHashSet seen = new LongOpenHashSet(), told = new LongOpenHashSet();
    private final ArrayDeque<BlockPos> lava = new ArrayDeque<>();
    /** Whoever got a torch a moment ago, and until when that will do. */
    private final java.util.Map<Integer, Long> flared = new java.util.HashMap<>();
    private BlockPos from = BlockPos.ZERO;
    private int mark;
    private long restUntil, hideUntil, flareAt;

    Caves(Cogling c, WorkJob job, List<WorkPoint> work, int radius, Supply supply) {
        this.c = c;
        this.job = job;
        this.work = work;
        this.radius = radius;
        this.supply = supply;
    }

    /** The next cell of the floor for which the question holds, a few cells per tick. Null when there is none yet. */
    @Nullable
    BlockPos search(ServerLevel level, Predicate<BlockPos> dark) {
        if (level.getGameTime() < restUntil) return null;
        for (int n = 0; n < CELLS; n++) {
            if (queue.isEmpty() || seen.size() > MOST) {
                queue.clear();
                seen.clear();
                if (mark >= work.size()) { // all marks are done: the next round after a while
                    mark = 0;
                    restUntil = level.getGameTime() + REST;
                    return null;
                }
                from = work.get(mark++).pos();
                for (BlockPos p : BlockPos.betweenClosed(from.offset(-1, -1, -1), from.offset(1, 2, 1))) if (isFloor(level, p) && seen.add(p.asLong())) queue.enqueue(p.asLong());
                continue;
            }
            BlockPos p = BlockPos.of(queue.dequeueLong());
            for (Direction d : Direction.Plane.HORIZONTAL) {
                BlockPos.MutableBlockPos q = p.mutable().move(d).move(0, 1, 0);
                for (int k = 0; k <= DROP + 1; k++, q.move(0, -1, 0)) {
                    if (!level.isLoaded(q)) break;
                    if (isFloor(level, q)) {
                        if (isNear(level, q) && seen.add(q.asLong())) queue.enqueue(q.asLong());
                        break;
                    }
                    if (k > 0 && !isOpen(level, q)) break;
                }
            }
            if (c.knows(Talent.LAVA_LID)) shore(level, p);
            if (dark.test(p)) return p;
        }
        return null;
    }

    /** In the middle of a round. */
    boolean isSearching() { return !queue.isEmpty(); }

    private boolean isOpen(ServerLevel level, BlockPos p) {
        BlockState s = level.getBlockState(p);
        return s.getFluidState().isEmpty() && s.getCollisionShape(level, p).isEmpty();
    }

    private boolean isFloor(ServerLevel level, BlockPos p) {
        if (!level.isLoaded(p) || !isOpen(level, p) || !isOpen(level, p.above())) return false;
        BlockPos under = p.below();
        BlockState s = level.getBlockState(under);
        return s.getFluidState().isEmpty() && !s.getCollisionShape(level, under).isEmpty();
    }

    /** Under the open sky it stays in its area, or it would light the whole country. */
    private boolean isNear(ServerLevel level, BlockPos p) {
        int dx = Math.abs(p.getX() - from.getX()), dz = Math.abs(p.getZ() - from.getZ()), dy = p.getY() - from.getY();
        if (dx > WIDE || dz > WIDE || dy > UP || dy < -(c.knows(Talent.DEEP_CAVES) ? DEEP : DOWN)) return false;
        return dx <= radius && dz <= radius || !level.canSeeSky(p);
    }

    /** It is no fighter. Null when nobody is about. */
    @Nullable
    CoglingStatus beware(ServerLevel level) {
        long now = level.getGameTime();
        if (c.tickCount % 10 == 0) {
            Mob foe = null;
            for (Mob m : level.getEntitiesOfClass(Mob.class, c.getBoundingBox().inflate(SEES, SEES / 2, SEES), m -> GuardJob.isFoe(c, m) && c.hasLineOfSight(m))) if ((foe == null || c.distanceToSqr(m) < c.distanceToSqr(foe)) && !(c.knows(Talent.FLARE) && flared.getOrDefault(m.getId(), 0L) > now)) foe = m;
            if (foe != null) {
                if (!c.knows(Talent.FLARE) || supply.held(Lamps.TORCHES) == 0) hideUntil = now + SCARED;
                else if (now >= flareAt) {
                    flareAt = now + FLARES;
                    flared.values().removeIf(t -> t <= now);
                    flared.put(foe.getId(), now + GLOWS);
                    c.toss(foe.blockPosition(), new ItemStack(Items.TORCH), false);
                    supply.use(Lamps.TORCHES, 1);
                    foe.igniteForTicks(BURNS);
                    foe.addEffect(new MobEffectInstance(MobEffects.GLOWING, GLOWS, 0, true, false), c);
                    level.sendParticles(ParticleTypes.FLAME, foe.getX(), foe.getY() + foe.getBbHeight() / 2, foe.getZ(), 20, 0.3, 0.4, 0.3, 0.03);
                    level.playSound(null, foe.blockPosition(), SoundEvents.FIRECHARGE_USE, SoundSource.NEUTRAL, 0.5F, 1.4F);
                }
            }
        }
        if (now >= hideUntil) return null;
        BlockPos home = work.get(0).pos();
        return c.distanceToSqr(home.getX() + 0.5, home.getY() + 1, home.getZ() + 0.5) > 9 && c.travel().upTo(home) == Travel.Result.MOVING ? CoglingStatus.WALKING : CoglingStatus.NOTHING;
    }

    /** What else there is to see and to do where it has just put a torch. */
    void lit(ServerLevel level, BlockPos p) {
        if (c.knows(Talent.PROSPECTOR)) prospect(level, p);
    }

    /** Lava right beside the way. Its own lids don't count as a way, or a lake would be gone in the end. */
    private void shore(ServerLevel level, BlockPos p) {
        if (lava.size() > LAKE || level.getBlockState(p.below()).is(Blocks.COBBLESTONE)) return;
        for (Direction d : Direction.Plane.HORIZONTAL) for (int k = 1; k <= SHORE; k++) for (int h = -1; h <= 0; h++) {
            BlockPos q = p.relative(d, k).above(h);
            if (isLava(level, q) && !lava.contains(q)) lava.add(q);
        }
    }

    private static boolean isLava(ServerLevel level, BlockPos p) { return level.getFluidState(p).is(FluidTags.LAVA) && level.getBlockState(p).getBlock() == Blocks.LAVA && level.getBlockState(p.above()).isAir(); }

    /** The lava beside its torch gets a lid, one block after the other. Null when there is none. */
    @Nullable
    CoglingStatus cover(ServerLevel level) {
        if (lava.isEmpty()) return null;
        BlockPos p = lava.peek();
        if (isLava(level, p)) switch (c.travel().near(p.above(), ARM)) {
            case MOVING -> { return CoglingStatus.WALKING; }
            case FAILED -> { lava.poll(); return CoglingStatus.UNREACHABLE; }
            case ARRIVED -> { }
        }
        if (c.tickCount % LID != 0) return CoglingStatus.WORKING;
        lava.poll();
        if (!isLava(level, p) || !Placing.put(c, level, p, Blocks.COBBLESTONE.defaultBlockState())) return CoglingStatus.WORKING;
        c.toss(p, new ItemStack(Items.COBBLESTONE), false);
        level.sendParticles(ParticleTypes.LARGE_SMOKE, p.getX() + 0.5, p.getY() + 1.1, p.getZ() + 0.5, 4, 0.3, 0, 0.3, 0);
        level.playSound(null, p, SoundEvents.LAVA_EXTINGUISH, SoundSource.BLOCKS, 0.3F, 1.6F);
        return CoglingStatus.WORKING;
    }

    /** Only ore that anybody standing there would see, and each vein once. */
    private void prospect(ServerLevel level, BlockPos p) {
        int r = ORE;
        for (BlockPos q : BlockPos.betweenClosed(p.offset(-r, -2, -r), p.offset(r, r, r))) {
            BlockState s = level.getBlockState(q);
            if (!s.is(Tags.Blocks.ORES_DIAMOND) && !s.is(Tags.Blocks.ORES_EMERALD) && !s.is(Tags.Blocks.ORES_GOLD) && !s.is(Tags.Blocks.ORES_NETHERITE_SCRAP)) continue;
            boolean open = false;
            for (Direction d : Direction.values()) open |= level.getBlockState(q.relative(d)).isAir();
            if (!open) continue;
            level.sendParticles(ParticleTypes.WAX_ON, q.getX() + 0.5, q.getY() + 0.5, q.getZ() + 0.5, 12, 0.5, 0.5, 0.5, 0);
            if (!told.add(BlockPos.asLong(q.getX() >> 3, q.getY() >> 3, q.getZ() >> 3)) || c.getOwnerUUID() == null || !(level.getServer().getPlayerList().getPlayer(c.getOwnerUUID()) instanceof ServerPlayer o)) continue;
            o.sendSystemMessage(Component.translatable("create_coglings.prospector", c.getDisplayName(), s.getBlock().getName(), q.getX(), q.getY(), q.getZ()));
            c.say(Noise.WORK);
        }
    }

    private static final Predicate<ItemStack> COAL = s -> s.is(Items.COAL) || s.is(Items.CHARCOAL), STICK = s -> s.is(Items.STICK);

    /** Whether there is coal and a stick for it to make torches of. */
    boolean canMake() { return c.knows(Talent.OWN_TORCHES) && (supply.held(COAL) > 0 || supply.with(COAL) != null) && (supply.held(STICK) > 0 || supply.with(STICK) != null); }

    /** Null when it has made some. */
    @Nullable
    CoglingStatus make(ServerLevel level) {
        Predicate<ItemStack> keep = COAL.or(STICK);
        CoglingStatus s = supply.fetch(COAL, keep, 1, ARMFUL / 4);
        if (s == null) s = supply.fetch(STICK, keep, 1, ARMFUL / 4);
        if (s != null) return s;
        int n = Math.min(Math.min(supply.held(COAL), supply.held(STICK)), ARMFUL / 4);
        supply.use(COAL, n);
        supply.use(STICK, n);
        ItemStack over = c.pickUp(new ItemStack(Items.TORCH, 4 * n));
        if (!over.isEmpty()) c.spawnAtLocation(over);
        c.act(c.blockPosition());
        level.playSound(null, c.blockPosition(), SoundEvents.FLINTANDSTEEL_USE, SoundSource.NEUTRAL, 0.5F, 1.2F);
        level.sendParticles(ParticleTypes.FLAME, c.getX(), c.getY() + 0.8, c.getZ(), 6, 0.2, 0.1, 0.2, 0.01);
        return null;
    }

    void interrupt() { lava.clear(); }
}
