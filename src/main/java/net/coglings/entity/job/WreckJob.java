package net.coglings.entity.job;

import com.simibubi.create.AllDataComponents;
import com.simibubi.create.content.schematics.SchematicPrinter;
import com.simibubi.create.foundation.utility.BlockHelper;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.NavigableMap;
import java.util.TreeMap;
import javax.annotation.Nullable;
import net.coglings.CoglingsConfig;
import net.coglings.Specialty;
import net.coglings.Talent;
import net.coglings.entity.Travel;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.monster.Monster;
import net.neoforged.neoforge.common.Tags;
import net.coglings.card.WorkCard;
import net.coglings.dock.WindingDockBlockEntity;
import net.coglings.entity.Claims;
import net.coglings.entity.Cogling;
import net.coglings.entity.CoglingStatus;
import net.coglings.machine.Touch;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.LiquidBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BedPart;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.phys.AABB;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.items.IItemHandler;

/**
 * The wrecker: takes down what the Schematic in its hand shows, block by block from the top, and sorts it into the marked chests.
 * It only touches a block that is the same as in the Schematic, and never one of its chests or a Winding Dock. The blocks come off whole, as with Silk Touch.
 */
final class WreckJob extends WorkJob {
    private static final int MOST = 32_000, LOOK_EVERY = 40, PAUSE = 2, MANY = 64, REFUSED = 3, NOT_OURS = 12_000;
    private record Site(BlockPos at, Block block) {}

    private final Supply supply;
    private final Scaffold scaffold;
    private final Swing swing;
    private final Ground ground;
    /** Everything that the Schematic shows, by its place. */
    private final Map<BlockPos, Block> plan = new HashMap<>();
    /** What an empty place of it may leave behind: a hole in the ground. */
    private final java.util.ArrayDeque<BlockPos> holes = new java.util.ArrayDeque<>();
    private int lost, pieces, guard;
    private ItemStack read = ItemStack.EMPTY;
    /** What hangs on other blocks comes off first, or it would drop. Both by height. */
    private final NavigableMap<Integer, List<Site>> loose = new TreeMap<>(), solid = new TreeMap<>();
    private int left, all, look, hands, pause;
    private boolean broken, delivers, told;
    private long tooHigh;
    @Nullable private Site now;
    /** Chunks where a land claim said no a few times, and until when it asks no more there. Or it would hammer at every single block of them, over and over. */
    private final Map<Long, Long> closed = new HashMap<>();
    private final Map<Long, Integer> refusals = new HashMap<>();

    WreckJob(Cogling c, WorkCard card) {
        super(c, card);
        supply = new Supply(c, this, deposits);
        scaffold = new Scaffold(c, supply);
        swing = new Swing(c);
        ground = new Ground(c);
    }

    @Override protected boolean sorts() { return true; }

    @Override
    public void interrupt() {
        super.interrupt();
        drop();
        supply.forget();
        scaffold.interrupt();
    }

    private void drop() {
        if (now != null) Claims.release(c.level(), now.at, c.getUUID());
        now = null;
        hands = 0;
    }

    // ------------------------------------------------------------------------------------------------ the plan

    private void read(ServerLevel level) {
        ItemStack tool = c.tool();
        if (ItemStack.matches(tool, read)) return;
        read = tool.copy();
        loose.clear();
        solid.clear();
        plan.clear();
        holes.clear();
        left = all = 0;
        broken = told = false;
        drop();
        if (!Plan.is(tool) || !CoglingsConfig.PLANS.get()) return;
        try {
            SchematicPrinter printer = new SchematicPrinter();
            printer.loadSchematic(tool, level, true);
            if (!printer.isLoaded() || printer.isErrored()) {
                broken = true;
                return;
            }
            while (all < MOST && printer.advanceCurrentPos() && printer.getPrintStage() != SchematicPrinter.PrintStage.ENTITIES)
                printer.handleCurrentTarget((pos, state, be) -> {
                    if (state.isAir() || state.getBlock() instanceof LiquidBlock || isSecondHalf(state)) return;
                    (SchematicPrinter.shouldDeferBlock(state) ? loose : solid).computeIfAbsent(pos.getY(), y -> new ArrayList<>()).add(new Site(pos.immutable(), state.getBlock()));
                    plan.put(pos.immutable(), state.getBlock());
                    all++;
                }, (pos, entity) -> { });
        } catch (RuntimeException | LinkageError e) { // a Schematic from another version of some mod
            broken = true;
            loose.clear();
            solid.clear();
            all = 0;
        }
        left = all;
    }

    private static boolean isSecondHalf(BlockState s) {
        return s.hasProperty(BlockStateProperties.DOUBLE_BLOCK_HALF) && s.getValue(BlockStateProperties.DOUBLE_BLOCK_HALF) == DoubleBlockHalf.UPPER
            || s.hasProperty(BlockStateProperties.BED_PART) && s.getValue(BlockStateProperties.BED_PART) == BedPart.HEAD;
    }

    private boolean isKept(ServerLevel level, BlockPos p) {
        return card.pointAt(p) != null || level.getBlockEntity(p) instanceof WindingDockBlockEntity || c.scaffolds().contains(p) || level.getBlockState(p).getDestroySpeed(level, p) < 0;
    }

    /** The highest layer with something in it that can be got at. What is gone already is crossed off on the way. */
    @Nullable
    private Site choose(ServerLevel level) {
        closed.values().removeIf(t -> t < level.getGameTime());
        if (c.knows(Talent.STRIP_DOWN) && choose(level, s -> isGood(level, s)) instanceof Site s) return s;
        return choose(level, s -> true);
    }

    /** What a house is worth taking down for: machines, chests, lamps, glass and whole blocks of something. */
    private static boolean isGood(ServerLevel level, Site s) {
        BlockState now = level.getBlockState(s.at);
        return now.hasBlockEntity() || now.getLightEmission(level, s.at) > 0 || now.is(Tags.Blocks.GLASS_BLOCKS) || now.is(Tags.Blocks.GLASS_PANES) || now.is(Tags.Blocks.STORAGE_BLOCKS);
    }

    @Nullable
    private Site choose(ServerLevel level, java.util.function.Predicate<Site> which) {
        for (NavigableMap<Integer, List<Site>> layers : List.of(loose, solid)) for (Iterator<List<Site>> it = layers.descendingMap().values().iterator(); it.hasNext(); ) {
            List<Site> layer = it.next();
            Site best = null;
            double least = Double.MAX_VALUE;
            for (Iterator<Site> i = layer.iterator(); i.hasNext(); ) {
                Site s = i.next();
                if (!level.isLoaded(s.at)) continue;
                if (!level.getBlockState(s.at).is(s.block) || isKept(level, s.at)) {
                    i.remove();
                    left--;
                    continue;
                }
                double d = s.at.distToCenterSqr(c.position()) + (s.at.equals(c.blockPosition().below()) ? 1000 : 0); // not the one it stands on, if there is another
                if (d >= least || closed.containsKey(ChunkPos.asLong(s.at)) || !usable(s.at) || !Claims.isFree(level, s.at, c.getUUID()) || !level.mayInteract(c.hands(), s.at) || !which.test(s)) continue;
                least = d;
                best = s;
            }
            if (layer.isEmpty()) it.remove();
            if (best != null) return best;
        }
        return null;
    }

    // ------------------------------------------------------------------------------------------------ the work

    @Override
    public CoglingStatus tick() {
        ServerLevel level = (ServerLevel) c.level();
        if (c.knows(Talent.STAND_BACK) && guard-- <= 0) standBack(level);
        if (pause > 0) {
            pause--;
            return CoglingStatus.WORKING;
        }
        read(level);
        if (broken) c.setAt(Component.translatable("create_coglings.goggles.plan_broken"));
        if (now == null && (delivers || left == 0 && !isFilling()) && c.isCarrying()) {
            delivers = true;
            return deliver();
        }
        delivers = false;
        if (now == null) {
            if (look-- > 0) return left > 0 ? CoglingStatus.STUCK : CoglingStatus.NOTHING;
            now = choose(level);
            if (now != null && !Claims.claim(level, now.at, c.getUUID())) now = null;
            if (now == null) {
                if (left == 0 && scaffold.has()) {
                    CoglingStatus s = scaffold.strike(level);
                    if (s != null) return s;
                }
                look = LOOK_EVERY;
                if (left == 0 && !holes.isEmpty() && c.knows(Talent.FILL_IN)) {
                    CoglingStatus s = fillIn(level);
                    if (s != null) return s;
                }
                if (c.isCarrying()) {
                    delivers = true;
                    return CoglingStatus.WORKING;
                }
                if (left > 0) {
                    c.setAt(Component.translatable("create_coglings.goggles." + (tooHigh > level.getGameTime() ? "needs_scaffolding" : "wreck_waits"), left));
                    return unreachableOr(CoglingStatus.STUCK);
                }
                if (all > 0 && !told) {
                    told = true;
                    c.setAt(Component.translatable("create_coglings.goggles.wreck_done"));
                } else if (all == 0 && !broken) c.setAt(Component.translatable("create_coglings.goggles.wreck_needs_plan"));
                return unreachableOr(CoglingStatus.NOTHING);
            }
            c.setAt(Component.translatable("create_coglings.goggles.rebuild", now.block.getName(), left));
        }
        BlockPos p = now.at;
        if (!level.getBlockState(p).is(now.block) || !Claims.claim(level, p, c.getUUID())) return next();
        if (scaffold.isRaising()) {
            CoglingStatus s = scaffold.raise(level);
            if (s != null) return s;
            if (scaffold.hasGivenUp()) return giveUp(level);
        }
        switch (c.travel().near(p, Crane.reach(c))) {
            case MOVING -> { return CoglingStatus.WALKING; }
            case FAILED -> {
                if (CoglingsConfig.SCAFFOLDS.get() && scaffold.begin(level, p, q -> false)) {
                    c.travel().forgive(p);
                    return CoglingStatus.WORKING;
                }
                return giveUp(level);
            }
            case ARRIVED -> { }
        }
        c.travel().stop();
        c.face(p);
        BlockState state = level.getBlockState(p);
        if (hands++ % 9 == 0) {
            c.swing(p);
            level.levelEvent(2001, p, Block.getId(state));
        }
        boolean alone = level.getBlockEntity(p) != null;
        int takes = Mth.clamp((int) (8 + state.getDestroySpeed(level, p) * 4), 8, 100);
        if (!alone && c.is(Specialty.WRECKING_BALL)) takes = BLOW;
        else if (!alone && c.is(Specialty.PRY_BAR)) takes = takes * 9 / 5;
        else if (Crane.isSwing(c, p)) takes += 4;
        if (hands < swing.time(takes)) return CoglingStatus.WORKING;
        hands = 0;
        if (level.getBlockEntity(p) != null && !Touch.allowed(level, p, Direction.UP, c.hands())) { // what is in there is not for us, either
            refused(level, p);
            return next();
        }
        if (empties(level, p)) { // what is in it goes first
            delivers = true;
            drop();
            return CoglingStatus.WORKING;
        }
        if (c.isCarrying() && !fits(level, p, state)) { // or it would end up on the ground
            delivers = true;
            drop();
            return CoglingStatus.WORKING;
        }
        swing.blow();
        if (alone) take(level, p, state, false);
        else {
            List<BlockPos> more = along(level, p, state);
            boolean ball = c.is(Specialty.WRECKING_BALL);
            take(level, p, state, ball && isLost(state));
            for (BlockPos q : more) {
                BlockState s = level.getBlockState(q);
                if (!c.isCarrying() || fits(level, q, s)) take(level, q, s, ball && isLost(s));
            }
            if (ball) {
                level.playSound(null, p, SoundEvents.ANVIL_LAND, SoundSource.NEUTRAL, 0.4F, 0.6F);
                level.sendParticles(ParticleTypes.EXPLOSION, p.getX() + 0.5, p.getY() + 0.5, p.getZ() + 0.5, 1, 0, 0, 0, 0);
                c.toss(p, net.coglings.ModRegistry.UPGRADES.get(net.coglings.Upgrade.WRECKING_BALL).toStack(), false);
            }
            c.spend(CoglingsConfig.ACTION_COST.get() * (ball ? 3 : c.is(Specialty.PRY_BAR) ? 1 + 0.5 * more.size() : more.size() + (Crane.isSwing(c, p) ? 1 : 0)));
        }
        pause = PAUSE;
        return next();
    }

    private CoglingStatus next() {
        drop();
        look = 0;
        if (c.carried() >= c.loadLimit()) delivers = true;
        return CoglingStatus.WORKING;
    }

    private CoglingStatus giveUp(ServerLevel level) {
        if (scaffold.wasLacking()) tooHigh = level.getGameTime() + 2400;
        c.travel().avoid(now.at);
        next();
        return CoglingStatus.UNREACHABLE;
    }

    private static final int FORGOTTEN = 24;
    private static final net.minecraft.tags.TagKey<net.minecraft.world.item.Item> FORGOTTEN_THINGS = net.minecraft.tags.TagKey.create(Registries.ITEM, net.coglings.Coglings.id("behind_the_wall"));

    /** With a HOIST its chest hangs on the hook as well. */
    @Override protected Travel.Result reach(net.coglings.card.WorkPoint p) { return Crane.hoists(c) ? c.travel().near(p.pos(), Crane.reach(c)) : super.reach(p); }

    /** Takes things out of a chest before it takes the chest. Whether there were any. */
    private boolean empties(ServerLevel level, BlockPos p) {
        if (level.getBlockEntity(p) == null || !(level.getCapability(Capabilities.ItemHandler.BLOCK, p, null) instanceof IItemHandler in)) return false;
        boolean any = false;
        for (int i = 0; i < in.getSlots() && i < MANY; i++) {
            ItemStack there = in.extractItem(i, 64, true);
            int n = there.isEmpty() ? 0 : Math.min(there.getCount(), c.roomFor(there));
            if (n == 0) {
                any |= !there.isEmpty() && c.isCarrying();
                continue;
            }
            any = true;
            ItemStack over = c.pickUp(in.extractItem(i, n, false));
            if (!over.isEmpty()) c.spawnAtLocation(over);
        }
        if (any) c.toss(p, c.load().getItem(0), true);
        return any;
    }

    private static ItemStack tool(ServerLevel level) {
        ItemStack tool = new ItemStack(Items.NETHERITE_PICKAXE);
        tool.enchant(level.registryAccess().lookupOrThrow(Registries.ENCHANTMENT).getOrThrow(Enchantments.SILK_TOUCH), 1);
        return tool;
    }

    private boolean fits(ServerLevel level, BlockPos p, BlockState state) {
        for (ItemStack s : Block.getDrops(state, level, p, level.getBlockEntity(p), c.hands(), tool(level))) if (c.roomFor(s) < s.getCount()) return false;
        return true;
    }

    private void refused(ServerLevel level, BlockPos p) {
        c.travel().avoid(p);
        long chunk = ChunkPos.asLong(p);
        if (refusals.merge(chunk, 1, Integer::sum) < REFUSED) return;
        refusals.remove(chunk);
        closed.put(chunk, level.getGameTime() + NOT_OURS);
    }

    private static final int BLOW = 30, ROW = 3, ROW_LONG = 5;

    /** The ball smashes every other one. With a soft landing only stone. */
    private boolean isLost(BlockState s) {
        if (s.is(Tags.Blocks.STORAGE_BLOCKS) || c.knows(Talent.SOFT_LANDING) && !Ground.isRock(new ItemStack(s.getBlock()))) return false;
        return ++lost % 2 == 0;
    }

    private boolean isOurs(ServerLevel level, BlockPos q) {
        BlockState s = level.getBlockState(q);
        return plan.get(q) instanceof Block b && s.is(b) && !s.hasBlockEntity() && !isKept(level, q) && !closed.containsKey(ChunkPos.asLong(q)) && usable(q) && Claims.isFree(level, q, c.getUUID()) && level.mayInteract(c.hands(), q) && !q.equals(c.blockPosition().below());
    }

    /** What comes down with this one: a square of the wall before the ball, a row of the same kind on the pry bar, or what else hangs on the crane. */
    private List<BlockPos> along(ServerLevel level, BlockPos p, BlockState state) {
        List<BlockPos> l = new ArrayList<>();
        if (c.is(Specialty.WRECKING_BALL)) {
            int r = c.knows(Talent.BIG_SWING) ? 2 : 1;
            for (Direction.Axis into : Direction.Axis.values()) { // flat against the wall, or down on the roof: where it hits the most
                List<BlockPos> hit = new ArrayList<>();
                for (BlockPos q : BlockPos.betweenClosed(p.offset(into == Direction.Axis.X ? 0 : -r, into == Direction.Axis.Y ? 0 : -r, into == Direction.Axis.Z ? 0 : -r), p.offset(into == Direction.Axis.X ? 0 : r, into == Direction.Axis.Y ? 0 : r, into == Direction.Axis.Z ? 0 : r)))
                    if (!q.equals(p) && isOurs(level, q)) hit.add(q.immutable());
                if (hit.size() > l.size()) l = hit;
            }
        } else if (c.is(Specialty.PRY_BAR)) {
            boolean wall = c.knows(Talent.WHOLE_WALL);
            for (Direction.Axis a : new Direction.Axis[] {Direction.Axis.X, Direction.Axis.Z}) {
                List<BlockPos> row = new ArrayList<>();
                for (Direction d : Direction.values()) if (d.getAxis() == a) for (int k = 1; k < (wall ? ROW_LONG : ROW) && row.size() < (wall ? ROW_LONG : ROW) - 1; k++) {
                    BlockPos q = p.relative(d, k);
                    if (!level.getBlockState(q).is(state.getBlock()) || !isOurs(level, q)) break;
                    row.add(q);
                }
                if (row.size() > l.size()) l = row;
            }
            if (wall) for (BlockPos q : List.copyOf(l)) if (level.getBlockState(q.below()).is(state.getBlock()) && isOurs(level, q.below())) l.add(q.below());
            if (wall && level.getBlockState(p.below()).is(state.getBlock()) && isOurs(level, p.below())) l.add(p.below());
        } else if (c.knows(Talent.THREE_HOOKS)) {
            for (BlockPos q : BlockPos.betweenClosed(p.offset(-2, 0, -2), p.offset(2, 0, 2))) if (l.size() < 2 && !q.equals(p) && level.getBlockState(q).is(state.getBlock()) && isOurs(level, q)) l.add(q.immutable());
        }
        return l;
    }

    /** STAND_BACK: whoever comes near gets the ball as well. */
    private void standBack(ServerLevel level) {
        guard = 20;
        if (!c.is(Specialty.WRECKING_BALL) || c.isPassenger()) return;
        List<Monster> foes = level.getEntitiesOfClass(Monster.class, c.getBoundingBox().inflate(4, 1.5, 4), m -> m.isAlive() && c.hasLineOfSight(m));
        if (foes.isEmpty()) return;
        guard = 40;
        c.swing(foes.get(0).blockPosition());
        c.toss(foes.get(0).blockPosition(), net.coglings.ModRegistry.UPGRADES.get(net.coglings.Upgrade.WRECKING_BALL).toStack(), false);
        level.playSound(null, c.blockPosition(), SoundEvents.PLAYER_ATTACK_KNOCKBACK, SoundSource.NEUTRAL, 0.8F, 0.6F);
        for (Monster m : foes) {
            m.hurt(level.damageSources().mobAttack(c), 4);
            m.knockback(1.6, c.getX() - m.getX(), c.getZ() - m.getZ());
        }
        c.spend(CoglingsConfig.BLOW_COST.get());
    }

    /** With nothing but earth in its arms, and somewhere to put it. */
    private boolean isFilling() {
        if (holes.isEmpty() || !c.knows(Talent.FILL_IN)) return false;
        for (ItemStack s : c.load().getItems()) if (!s.isEmpty() && !Ground.isEarth(s)) return false;
        return true;
    }

    /** FILL_IN: where a cellar or a floor was, the ground is level again. */
    @Nullable
    private CoglingStatus fillIn(ServerLevel level) {
        holes.removeIf(q -> !level.getBlockState(q).canBeReplaced());
        BlockPos p = null;
        for (BlockPos q : holes) if (usable(q) && Ground.isHole(level, q) && level.mayInteract(c.hands(), q) && (p == null || q.getY() < p.getY() || q.getY() == p.getY() && q.distSqr(c.blockPosition()) < p.distSqr(c.blockPosition()))) p = q;
        if (p == null) {
            holes.clear();
            return null;
        }
        CoglingStatus s = supply.fetch(Ground::isEarth, Ground::isEarth, 1, c.loadLimit());
        if (s == CoglingStatus.STUCK || s == CoglingStatus.UNREACHABLE) {
            holes.clear();
            return null;
        }
        look = 0;
        if (s != null) return s;
        if (c.travel().near(p, 4) == Travel.Result.MOVING) return CoglingStatus.WALKING;
        if (c.getBoundingBox().intersects(new AABB(p))) { // not with itself in it
            c.travel().near(p.above().relative(c.getDirection(), 3), 1.5);
            return CoglingStatus.WALKING;
        }
        if (!ground.fill(level, p, supply)) holes.remove(p);
        pause = PAUSE;
        return CoglingStatus.WORKING;
    }

    private void take(ServerLevel level, BlockPos p, BlockState state, boolean lost) {
        ItemStack tool = tool(level);
        List<ItemStack> got = new ArrayList<>();
        BlockHelper.destroyBlockAs(level, p, c.hands(), tool, 1F, got::add);
        if (lost) got.replaceAll(s -> c.knows(Talent.GRAVEL) && Ground.isRock(s) ? Ground.gravel(s) : ItemStack.EMPTY);
        if (c.knows(Talent.GRAVEL) && !lost) got.replaceAll(s -> Ground.isRough(s) ? Ground.gravel(s) : s);
        if (level.getBlockState(p) == state) { // a protection mod said no
            refused(level, p);
            return;
        }
        refusals.remove(ChunkPos.asLong(p));
        // what was still in it, or hung on it, has dropped by now
        for (ItemEntity e : level.getEntitiesOfClass(ItemEntity.class, new AABB(p).inflate(1.2), e -> e.isAlive() && e.tickCount == 0)) {
            got.add(e.getItem().copy());
            e.discard();
        }
        c.toss(p, got.isEmpty() ? ItemStack.EMPTY : got.get(0), true);
        if (c.knows(Talent.BEHIND_THE_WALL) && ++pieces % FORGOTTEN == 0) Ground.find(c, p, FORGOTTEN_THINGS, got::add);
        if (c.knows(Talent.FILL_IN)) holes.addFirst(p.immutable());
        c.award(c.is(Specialty.WRECKING_BALL) ? "step/ball" : c.is(Specialty.PRY_BAR) ? "step/pry_bar" : c.is(Specialty.FOLDING_CRANE) ? "step/crane" : "job/wrecker");
        for (ItemStack s : got) {
            if (s.isEmpty()) continue;
            ItemStack over = c.pickUp(s);
            if (!over.isEmpty()) c.spawnAtLocation(over);
        }
        c.service().add(net.coglings.card.Job.MAINTAIN, 1);
        c.award("job/wrecker");
    }
}
