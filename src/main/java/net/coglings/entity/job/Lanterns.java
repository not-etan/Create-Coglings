package net.coglings.entity.job;

import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Predicate;
import javax.annotation.Nullable;
import net.coglings.CoglingsConfig;
import net.coglings.Talent;
import net.coglings.card.WorkPoint;
import net.coglings.entity.Cogling;
import net.coglings.entity.CoglingStatus;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.LightLayer;
import net.minecraft.world.level.block.AbstractCandleBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.ChainBlock;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.FenceBlock;
import net.minecraft.world.level.block.LanternBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.phys.AABB;

/** A lamplighter with a Lantern Hook: lanterns hang from the ceiling, and outdoors they stand on posts. */
final class Lanterns {
    static final Predicate<ItemStack> LANTERN = s -> s.getItem() instanceof BlockItem b && b.getBlock() instanceof LanternBlock;
    private static final Predicate<ItemStack> FENCE = s -> s.getItem() instanceof BlockItem b && b.getBlock() instanceof FenceBlock, CHAIN = s -> s.getItem() instanceof BlockItem b && b.getBlock() instanceof ChainBlock, FLOWER = s -> s.getItem() instanceof BlockItem b && s.is(ItemTags.SMALL_FLOWERS);
    private static final Predicate<ItemStack> MINE = LANTERN.or(FENCE).or(CHAIN).or(FLOWER);
    private static final int CEILING = 5, HIGH = 10, HANGS = 3, ROUND = 2, STEP = 6, CELLS = 96, FLICK = 6, GLOWS = 60, BRIGHT = 8, NEAR = 7;
    /** One block of a lamp, and what it takes for it. */
    private record Piece(BlockPos at, BlockState state, Item costs) {}
    private final Cogling c;
    private final WorkJob job;
    private final List<WorkPoint> work;
    private final int radius;
    private final Supply supply;
    private final ArrayDeque<Piece> plan = new ArrayDeque<>();
    private final LongOpenHashSet candles = new LongOpenHashSet();
    @Nullable private BlockPos candle;
    private int cursor;
    private boolean round;

    Lanterns(Cogling c, WorkJob job, List<WorkPoint> work, int radius, Supply supply) {
        this.c = c;
        this.job = job;
        this.work = work;
        this.radius = radius;
        this.supply = supply;
    }

    private boolean isPlanned(ItemStack s) {
        for (Piece p : plan) if (s.is(p.costs)) return true;
        return false;
    }

    boolean needs(ItemStack s) { return !plan.isEmpty() && MINE.test(s); }
    boolean isMine(ItemStack s) { return MINE.test(s); }
    boolean isBusy() { return !plan.isEmpty(); }

    void interrupt() {
        plan.clear();
        candle = null;
    }

    private int all(Predicate<ItemStack> what) {
        it.unimi.dsi.fastutil.objects.Object2IntOpenHashMap<Item> m = new it.unimi.dsi.fastutil.objects.Object2IntOpenHashMap<>();
        supply.count(m);
        int n = 0;
        for (var e : m.object2IntEntrySet()) if (what.test(new ItemStack(e.getKey()))) n += e.getIntValue();
        return n;
    }

    /** Of one kind, so that a post is of one wood. */
    @Nullable
    private Item kind(Predicate<ItemStack> what, int n) {
        it.unimi.dsi.fastutil.objects.Object2IntOpenHashMap<Item> m = new it.unimi.dsi.fastutil.objects.Object2IntOpenHashMap<>();
        supply.count(m);
        Item best = null;
        for (var e : m.object2IntEntrySet()) if (e.getIntValue() >= n && what.test(new ItemStack(e.getKey())) && (best == null || e.getIntValue() > m.getInt(best))) best = e.getKey();
        return best;
    }

    boolean hasAny() { return supply.held(LANTERN) > 0 || supply.with(LANTERN) != null; }

    /** What belongs to a dark place: a lamp from the ceiling, a post, or a lantern on the floor. */
    void plan(ServerLevel level, BlockPos dark) {
        plan.clear();
        Item lamp = kind(LANTERN, 1);
        if (lamp == null) return;
        BlockState lantern = Block.byItem(lamp).defaultBlockState(), hanging = lantern.setValue(LanternBlock.HANGING, true);
        int high = c.knows(Talent.LONG_CHAIN) ? HIGH : CEILING;
        Item chain = high > CEILING ? kind(CHAIN, 1) : null;
        int chains = chain == null ? 0 : all(s -> s.is(chain));
        for (BlockPos p : BlockPos.withinManhattan(dark, ROUND, 0, ROUND)) {
            int h = 0;
            while (h <= high && level.getBlockState(p.above(h)).isAir()) h++;
            if (h < 3 || h > high || !isFree(level, p, 0, h) || !Block.canSupportCenter(level, p.above(h), Direction.DOWN)) continue;
            int long_ = h > HANGS + 1 ? Math.min(h - 1 - HANGS, chain == null ? 0 : h - 1 - HANGS) : 0;
            if (long_ > chains || h > CEILING && long_ == 0) continue;
            for (int k = 0; k < long_; k++) plan.add(new Piece(p.above(h - 1 - k), Block.byItem(chain).defaultBlockState(), chain));
            plan.add(new Piece(p.above(h - 1 - long_), hanging, lamp));
            return;
        }
        boolean tall = c.knows(Talent.TALL_POSTS);
        Item fence = level.canSeeSky(dark) && isGround(level, dark) ? kind(FENCE, tall ? 4 : 2) : null;
        if (fence != null && isFree(level, dark, 0, tall ? 4 : 3) && !isInTheWay(level, dark)) {
            BlockState post = Block.byItem(fence).defaultBlockState();
            for (int k = 0; k < (tall ? 3 : 2); k++) plan.add(new Piece(dark.above(k), post, fence));
            Direction arm = null;
            if (tall) { // over the road: towards what it was marked for
                Direction first = Direction.getNearest(work.get(0).pos().getX() - dark.getX() + 0.01, 0, work.get(0).pos().getZ() - dark.getZ());
                for (Direction d : new Direction[]{first, first.getClockWise(), first.getCounterClockWise(), first.getOpposite()}) if (arm == null && d.getAxis().isHorizontal() && isFree(level, dark.relative(d), 1, 3)) arm = d;
            }
            if (arm != null) {
                plan.add(new Piece(dark.above(2).relative(arm), post, fence));
                plan.add(new Piece(dark.above(1).relative(arm), hanging, lamp));
            } else plan.add(new Piece(dark.above(tall ? 3 : 2), lantern, lamp));
            if (c.knows(Talent.FLOWER_BEDS)) {
                int n = 0;
                List<Item> kinds = flowers(dark);
                for (Direction d : Direction.Plane.HORIZONTAL) {
                    BlockPos p = dark.relative(d);
                    if (kinds.isEmpty() || n >= 3 || !level.getBlockState(p).isAir()) continue;
                    if (n >= kinds.size()) break;
                    Item f = kinds.get(n);
                    BlockState s = Block.byItem(f).defaultBlockState();
                    if (!s.canSurvive(level, p)) continue;
                    plan.add(new Piece(p, s, f));
                    n++;
                }
            }
            return;
        }
        if (lantern.canSurvive(level, dark)) plan.add(new Piece(dark.immutable(), lantern, lamp));
    }

    /** Up to three, of two kinds at most: it has no more room in its arms. Another two at the next post. */
    private List<Item> flowers(BlockPos at) {
        it.unimi.dsi.fastutil.objects.Object2IntOpenHashMap<Item> m = new it.unimi.dsi.fastutil.objects.Object2IntOpenHashMap<>();
        supply.count(m);
        List<Item> all = new ArrayList<>(), l = new ArrayList<>();
        for (Item i : m.keySet()) if (FLOWER.test(new ItemStack(i))) all.add(i);
        java.util.Collections.shuffle(all, new java.util.Random(at.asLong()));
        for (int turn = 0; turn < 3; turn++) for (Item i : all.subList(0, Math.min(2, all.size()))) if (m.getInt(i) > turn) l.add(i);
        return l;
    }

    private boolean isFree(ServerLevel level, BlockPos p, int from, int to) {
        for (int k = from; k < to; k++) if (!level.getBlockState(p.above(k)).isAir()) return false;
        return job.usable(p) && level.getEntitiesOfClass(LivingEntity.class, new AABB(p).expandTowards(0, to - 1, 0), e -> e != c).isEmpty();
    }

    /** Earth, sand, gravel or plain stone, but no path, field or floor that somebody has laid. */
    private static boolean isGround(ServerLevel level, BlockPos p) {
        BlockState s = level.getBlockState(p.below());
        return s.is(BlockTags.DIRT) || s.is(BlockTags.SAND) || s.is(BlockTags.BASE_STONE_OVERWORLD) || s.is(net.neoforged.neoforge.common.Tags.Blocks.GRAVELS) || s.is(BlockTags.SNOW);
    }

    /** Nobody wants a post in front of the door, on the rails or in a gap to walk through. */
    private static boolean isInTheWay(ServerLevel level, BlockPos p) {
        for (BlockPos q : BlockPos.betweenClosed(p.offset(-2, -1, -2), p.offset(2, 1, 2))) {
            BlockState s = level.getBlockState(q);
            if (s.getBlock() instanceof DoorBlock || s.is(BlockTags.FENCE_GATES) || s.is(BlockTags.RAILS)) return true;
        }
        for (Direction.Axis a : new Direction.Axis[]{Direction.Axis.X, Direction.Axis.Z}) {
            Direction d = Direction.get(Direction.AxisDirection.POSITIVE, a);
            if (!level.getBlockState(p.relative(d)).getCollisionShape(level, p.relative(d)).isEmpty() && !level.getBlockState(p.relative(d.getOpposite())).getCollisionShape(level, p.relative(d.getOpposite())).isEmpty()) return true;
        }
        return false;
    }

    /** Null when the lamp stands. STUCK when it can't be built here. */
    @Nullable
    CoglingStatus build(ServerLevel level) {
        Piece next = plan.peek();
        if (next == null) return null;
        for (Piece p : plan) {
            int n = 0;
            for (Piece q : plan) if (q.costs == p.costs) n++;
            CoglingStatus s = supply.fetch(i -> i.is(p.costs), this::isPlanned, n, n);
            if (s == null) continue;
            if (s == CoglingStatus.STUCK || s == CoglingStatus.UNREACHABLE) plan.clear();
            return s;
        }
        BlockPos foot = next.at;
        switch (c.travel().near(foot, Math.max(CEILING + 1, CoglingsConfig.TOSS.get()) + (c.knows(Talent.LONG_CHAIN) ? HIGH - CEILING : 0))) {
            case MOVING -> { return CoglingStatus.WALKING; }
            case FAILED -> { plan.clear(); return CoglingStatus.UNREACHABLE; }
            case ARRIVED -> { }
        }
        if (c.tickCount % STEP != 0) return CoglingStatus.WORKING;
        plan.poll();
        BlockState s = Block.updateFromNeighbourShapes(next.state, level, next.at);
        if (!level.getBlockState(next.at).isAir() || !s.canSurvive(level, next.at) || !Placing.put(c, level, next.at, s)) {
            plan.clear();
            c.travel().avoid(next.at);
            return CoglingStatus.STUCK;
        }
        c.toss(next.at, new ItemStack(next.costs), false);
        supply.use(i -> i.is(next.costs), 1);
        return plan.isEmpty() ? null : CoglingStatus.WORKING;
    }

    /** Somebody puts these out in the morning, so the dark beside them is as it should be. */
    boolean isByCandle(BlockPos p) {
        if (!c.knows(Talent.CANDLES)) return false;
        for (long l : candles) if (Math.abs(BlockPos.getX(l) - p.getX()) + Math.abs(BlockPos.getY(l) - p.getY()) + Math.abs(BlockPos.getZ(l) - p.getZ()) <= NEAR) return true;
        return false;
    }
    /** It has to know where the candles are before it looks for dark places. */
    boolean isReady() { return round || !c.knows(Talent.CANDLES); }

    private static boolean isNight(ServerLevel level) { long t = level.getDayTime() % 24000; return t > 12300 && t < 23500; }

    /** Candles are lit at dusk and put out at dawn. Null when that is done. */
    @Nullable
    CoglingStatus candles(ServerLevel level) {
        if (!c.knows(Talent.CANDLES)) return null;
        boolean night = isNight(level);
        if (candle == null) for (BlockPos p : cells(CELLS)) {
            if (!level.isLoaded(p)) continue;
            BlockState s = level.getBlockState(p);
            if (!(s.getBlock() instanceof AbstractCandleBlock)) {
                candles.remove(p.asLong());
                continue;
            }
            candles.add(p.asLong());
            if (s.getValue(AbstractCandleBlock.LIT) != night && !(s.hasProperty(BlockStateProperties.WATERLOGGED) && s.getValue(BlockStateProperties.WATERLOGGED)) && job.usable(p) && level.mayInteract(c.hands(), p)) {
                candle = p.immutable();
                break;
            }
        }
        if (candle == null) return null;
        BlockState s = level.getBlockState(candle);
        if (!(s.getBlock() instanceof AbstractCandleBlock) || s.getValue(AbstractCandleBlock.LIT) == night) {
            candle = null;
            return CoglingStatus.WORKING;
        }
        switch (c.travel().near(candle, CoglingsConfig.TOSS.get())) {
            case MOVING -> { return CoglingStatus.WALKING; }
            case FAILED -> { c.travel().avoid(candle); candle = null; return CoglingStatus.UNREACHABLE; }
            case ARRIVED -> { }
        }
        if (c.tickCount % FLICK != 0) return CoglingStatus.WORKING;
        c.act(candle);
        level.setBlock(candle, s.setValue(AbstractCandleBlock.LIT, night), Block.UPDATE_ALL);
        level.sendParticles(night ? ParticleTypes.SMALL_FLAME : ParticleTypes.SMOKE, candle.getX() + 0.5, candle.getY() + 0.6, candle.getZ() + 0.5, 3, 0.1, 0.1, 0.1, 0.005);
        level.playSound(null, candle, night ? SoundEvents.FLINTANDSTEEL_USE : SoundEvents.CANDLE_EXTINGUISH, SoundSource.BLOCKS, 0.5F, 1.2F);
        candle = null;
        return CoglingStatus.WORKING;
    }

    /** Some more cells of its areas, in turn. */
    private Iterable<BlockPos> cells(int n) {
        int side = 2 * radius + 1, high = Lamps.DOWN + Lamps.UP + 1, per = side * side * high, total = per * work.size();
        List<BlockPos> l = new ArrayList<>(n);
        for (int k = 0; k < Math.min(n, total); k++) {
            if (cursor >= total) {
                cursor = 0;
                round = true;
            }
            int i = cursor % per;
            l.add(work.get(cursor / per).pos().offset(i % side - radius, i / (side * side) - Lamps.DOWN, i / side % side - radius));
            cursor++;
        }
        return l;
    }

    /** By night nobody sneaks past its lamps. A guard has an easier time with whoever glows. */
    void watch(ServerLevel level) {
        if (!c.knows(Talent.SEARCHLIGHT) || c.tickCount % 20 != 0 || c.tension() <= 0 || !isNight(level)) return;
        for (WorkPoint w : work) for (Mob m : level.getEntitiesOfClass(Mob.class, new AABB(w.pos()).inflate(radius + NEAR, 6, radius + NEAR), m -> GuardJob.isFoe(c, m) && level.getBrightness(LightLayer.BLOCK, m.blockPosition()) >= BRIGHT)) m.addEffect(new MobEffectInstance(MobEffects.GLOWING, GLOWS, 0, true, false));
    }
}
