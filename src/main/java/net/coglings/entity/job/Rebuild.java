package net.coglings.entity.job;

import com.simibubi.create.content.schematics.SchematicPrinter;
import com.simibubi.create.foundation.utility.BlockHelper;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Predicate;
import javax.annotation.Nullable;
import net.coglings.CoglingsConfig;
import net.coglings.Talent;
import net.coglings.card.PointMode;
import net.coglings.card.Trade;
import net.coglings.card.WorkCard;
import net.coglings.card.WorkPoint;
import net.coglings.entity.Claims;
import net.coglings.entity.Cogling;
import net.coglings.entity.CoglingStatus;
import net.coglings.entity.Travel;
import net.coglings.entity.Wreckage;
import net.coglings.entity.Wreckage.Lost;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.SectionPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.ChestBlock;
import net.minecraft.world.level.block.FallingBlock;
import net.minecraft.world.level.block.LiquidBlockContainer;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.ChestType;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.chunk.LevelChunkSection;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.shapes.BooleanOp;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.neoforged.neoforge.common.util.BlockSnapshot;
import net.neoforged.neoforge.event.EventHooks;

/** The part of maintaining that has to do with buildings: puts out fires, and puts back what was destroyed, block by block from the bottom up, with material from the marked inventories. */
final class Rebuild {
    private static final int LOOK_EVERY = 40, UP = 10, HIGH = 22, FLIGHT = 10, PAUSE = 4, WITHOUT = 200;
    private final Cogling c;
    private final WorkJob job;
    private final List<WorkPoint> work;
    private final WorkCard card;
    private final Supply supply;
    /** What the Schematic in its hand asks for, if it holds one. */
    private final Plan plan;
    private final Scaffold scaffold;
    private final Terrain terrain;
    private final Swing swing;
    /** All that it came past when it last looked, for those who set several at once. */
    private List<Lost> lately = List.of();
    private int cutting;
    /** Where something is still to go, as of the last look: no scaffolding there. */
    private final java.util.Set<BlockPos> sites = new java.util.HashSet<>();
    /** What none of the inventories had, and until when it doesn't ask again. */
    private final Map<Item, Long> missing = new HashMap<>();
    @Nullable private Lost next;
    /** What a pumper puts fires out with. */
    @Nullable PumpHose hose;
    @Nullable private BlockPos fire, aside;
    private int look, flight, pause, left;
    /** What is left to do is in the hands of others. */
    private boolean shared;
    private boolean leftovers;
    /** What is in its arms for something else, such as the torches of a lamplighter on its way. */
    Predicate<ItemStack> keeps = s -> false;
    /** Until when it says that it can't get up there without scaffolding. */
    private long tooHigh;

    Rebuild(Cogling c, WorkJob job, WorkCard card) {
        this.c = c;
        this.job = job;
        this.card = card;
        work = card.points(PointMode.WORK);
        supply = new Supply(c, job, card.points(PointMode.TAKE));
        plan = new Plan(c);
        scaffold = new Scaffold(c, supply);
        terrain = new Terrain(c, plan, supply);
        swing = new Swing(c);
        look = c.getId() % LOOK_EVERY;
    }

    void interrupt() {
        if (next != null) Claims.release(c.level(), next.pos(), c.getUUID());
        next = null;
        fire = aside = null;
        flight = pause = 0;
        leftovers = false;
        supply.forget();
        scaffold.interrupt();
        terrain.interrupt();
        cutting = 0;
    }

    /** What the plan in its hand still takes, ticked off where the marked inventories and its arms already hold enough. Null without a plan. */
    @Nullable
    ItemStack checklist(ServerLevel level) {
        plan.pending(level);
        if (!plan.exists()) return null;
        com.simibubi.create.content.schematics.cannon.MaterialChecklist list = new com.simibubi.create.content.schematics.cannon.MaterialChecklist();
        plan.require(level, list.required);
        supply.count(list.gathered);
        return list.createWrittenClipboard();
    }

    void spill() { terrain.ground.spill(); }

    void save(net.minecraft.nbt.CompoundTag t) {
        scaffold.save(t);
        terrain.ground.save(t);
    }
    void load(net.minecraft.nbt.CompoundTag t) {
        scaffold.load(t);
        terrain.ground.load(t);
    }

    private boolean isOn() { return card.rebuilds() && CoglingsConfig.REBUILD.get(); }

    /** Twice as far as the area on the card, and high enough for a house. */
    private List<AABB> places() {
        List<AABB> l = new ArrayList<>();
        int r = 2 * card.radius();
        for (WorkPoint p : work) if (job.ticking(p.pos()) && p.isHere(c.level())) l.add(new AABB(p.pos()).inflate(r, UP, r).expandTowards(0, HIGH, 0)); // with scaffolding a wall can be mended all the way up
        if (job instanceof MaintainJob m && m.errand() != null) l.add(new AABB(m.errand()).inflate(8, 5, 8));
        return l;
    }

    /** Every tick, whatever else it does: somebody is there who will see to it later. */
    void observe() {
        if (c.tickCount % 60 == c.getId() % 12 * 5 && isOn()) // a multiple of five: with another job in hand it is only asked that often
            Wreckage.watch((ServerLevel) c.level(), c.getUUID(), c.getOwnerUUID(), places());
    }

    /** Null when nothing is to be done. */
    @Nullable
    CoglingStatus tick() {
        ServerLevel level = (ServerLevel) c.level();
        if (terrain.isBusy()) {
            CoglingStatus s = terrain.tick(level, job);
            if (!terrain.isBusy()) look = 0;
            return s == null ? CoglingStatus.WORKING : s;
        }
        if (fire == null && next == null) {
            if (look-- <= 0) {
                look = LOOK_EVERY;
                choose(level);
                if (terrain.isBusy()) return CoglingStatus.WORKING;
                leftovers = fire == null && next == null && c.isCarrying();
            }
            if (fire == null && next == null) {
                if (left == 0 && scaffold.has()) { // all done: what it put up to get there comes down again
                    CoglingStatus s = scaffold.strike(level);
                    if (s != null) return s;
                    leftovers = c.isCarrying();
                }
                if (leftovers) {
                    CoglingStatus s = supply.giveBack(i -> !keeps.test(i));
                    if (s != null) return s;
                    leftovers = false;
                }
                return left > 0 && !shared ? CoglingStatus.STUCK : null;
            }
        }
        return fire != null ? douse(level) : build(level);
    }

    // ------------------------------------------------------------------------------------------------ what to do

    /** While it fills its spare time with something else: something burns that it could put out. */
    boolean burns(ServerLevel level) { return CoglingsConfig.DOUSE.get() && fire(level, places()) != null; }

    /** Where something burns in there that nobody wants to. */
    @Nullable
    static BlockPos burning(ServerLevel level, AABB a) {
        for (int cx = (int) a.minX >> 4; cx <= (int) a.maxX - 1 >> 4; cx++) for (int cz = (int) a.minZ >> 4; cz <= (int) a.maxZ - 1 >> 4; cz++) {
            LevelChunk chunk = level.getChunkSource().getChunkNow(cx, cz);
            if (chunk == null) continue;
            for (int cy = Math.max(level.getMinSection(), (int) a.minY >> 4); cy <= Math.min(level.getMaxSection() - 1, (int) a.maxY - 1 >> 4); cy++) {
                LevelChunkSection s = chunk.getSection(level.getSectionIndexFromSectionY(cy));
                if (s.hasOnlyAir() || !s.maybeHas(b -> b.is(BlockTags.FIRE))) continue;
                for (BlockPos p : BlockPos.betweenClosed((int) a.minX, (int) a.minY, (int) a.minZ, (int) a.maxX - 1, (int) a.maxY - 1, (int) a.maxZ - 1)) if (level.getBlockState(p).is(BlockTags.FIRE) && !isHearth(level.getBlockState(p.below()))) return p.immutable();
                return null;
            }
        }
        return null;
    }

    private void choose(ServerLevel level) {
        List<AABB> places = places();
        Trade only = card.trade() != null && card.trade().isSpecialist() ? card.trade() : null;
        fire = CoglingsConfig.DOUSE.get() && (only == null || only == Trade.FIREFIGHTER) ? fire(level, places) : null;
        if (fire != null || only != null) return;
        List<Lost> all = card.rebuilds() ? Wreckage.in(level, places) : List.of();
        int wrecked = all.size();
        List<Lost> planned = plan.pending(level);
        if (!planned.isEmpty()) {
            all = new ArrayList<>(all);
            all.addAll(planned);
        }
        if (terrain.choose(level, job)) {
            c.setAt(Component.translatable("create_coglings.goggles.makes_room"));
            return;
        }
        lately = all;
        sites.clear();
        for (Lost l : all) sites.add(l.pos());
        if (plan.isJustDone()) {
            c.award("architect");
            c.setAt(Component.translatable(plan.inTheWay() + plan.skipped() > 0 ? "create_coglings.goggles.plan_done_but" : "create_coglings.goggles.plan_done", plan.all(), plan.inTheWay() + plan.skipped()));
        } else if (plan.isBroken()) c.setAt(Component.translatable("create_coglings.goggles.plan_broken"));
        else if (left > 0 && all.isEmpty()) c.setAt(Component.empty());
        left = wrecked + plan.left();
        long now = level.getGameTime();
        if (all.isEmpty()) {
            if (left > 0 && tooHigh > now) c.setAt(Component.translatable("create_coglings.goggles.needs_scaffolding", left));
            return;
        }
        missing.values().removeIf(t -> t < now);
        Map<Item, Boolean> there = new HashMap<>();
        Item lacks = null;
        Map<Item, Integer> wishes = new HashMap<>();
        double least = Double.MAX_VALUE;
        shared = false;
        for (Lost l : all) {
            BlockPos p = l.pos();
            if (!Claims.isFree(level, p, c.getUUID())) {
                shared = true;
                continue;
            }
            double cost = 100 * p.getY() - (isCarried(l) ? AT_HAND : 0) + Math.sqrt(p.distToCenterSqr(c.travel().seenFrom(p))) + (SchematicPrinter.shouldDeferBlock(l.state()) ? 100_000 : 0);
            if (cost >= least || !job.usable(p) || !fits(level, l, false)) continue;
            Item no = lacking(l, there);
            Lost simple = no == null ? null : l.simpler();
            if (simple != null) {
                l = simple;
                no = lacking(l, there);
            }
            if (no != null) {
                lacks = no;
                wishes.merge(no, 1, Integer::sum);
                missing.putIfAbsent(no, now + WITHOUT); // large storages take a while to look through
                continue;
            }
            least = cost;
            next = l;
        }
        wishes.forEach((i, n) -> Wishes.tell(c, i, n));
        if (next != null && !Claims.claim(level, next.pos(), c.getUUID())) next = null;
        c.setAt(next != null ? Component.translatable("create_coglings.goggles.rebuild", next.state().getBlock().getName(), left)
            : lacks != null ? Component.translatable("create_coglings.goggles.rebuild_needs", new ItemStack(lacks).getHoverName(), left)
            : tooHigh > now ? Component.translatable("create_coglings.goggles.needs_scaffolding", left)
            : shared ? Component.empty() : Component.translatable("create_coglings.goggles.rebuild_waits", left));
    }

    /** What it has in its arms goes first, one layer further up at most: that saves many a way to the chest. */
    private static final int AT_HAND = 150;

    private boolean isCarried(Lost l) {
        if (!c.isCarrying() || l.cost().isEmpty()) return false;
        for (ItemStack need : l.cost()) if (supply.held(is(need)) < need.getCount()) return false;
        return true;
    }

    /** The first thing on the list that is neither in its arms nor in one of the inventories. */
    @Nullable
    private Item lacking(Lost l, Map<Item, Boolean> there) {
        for (ItemStack need : l.cost()) if (supply.held(is(need)) < need.getCount() && !there.computeIfAbsent(need.getItem(), i -> !missing.containsKey(i) && supply.any(is(need)) || Cuts.of(c, (ServerLevel) c.level(), i, supply) != null)) return need.getItem();
        return null;
    }

    /** Things that have to hang on something wait for it, both halves need room, and nobody gets walled in. The builder itself can step aside. */
    private boolean fits(ServerLevel level, Lost l, boolean now) {
        BlockState s = l.state();
        BlockPos p = l.pos(), other = Wreckage.otherHalf(p, s);
        if (other != null && !level.getBlockState(other).canBeReplaced()) return false;
        if (!s.canSurvive(level, p) || s.getBlock() instanceof FallingBlock && FallingBlock.isFree(level.getBlockState(p.below()))) return false;
        FluidState wet = level.getFluidState(p);
        if (!wet.isEmpty() && s.canBeReplaced(wet.getType()) && !(s.getBlock() instanceof LiquidBlockContainer)) return false; // it would be washed away at once
        VoxelShape shape = s.getCollisionShape(level, p);
        return shape.isEmpty() || level.isUnobstructed(now ? null : c, shape.move(p.getX(), p.getY(), p.getZ()));
    }

    private boolean isInTheWay(ServerLevel level, Lost l) {
        VoxelShape shape = l.state().getCollisionShape(level, l.pos());
        return !shape.isEmpty() && Shapes.joinIsNotEmpty(shape.move(l.pos().getX(), l.pos().getY(), l.pos().getZ()), Shapes.create(c.getBoundingBox()), BooleanOp.AND);
    }

    /** The nearest floor beside the spot. */
    @Nullable
    private BlockPos beside(ServerLevel level, BlockPos p) {
        BlockPos best = null;
        for (BlockPos q : BlockPos.betweenClosed(p.offset(-2, -2, -2), p.offset(2, 1, 2))) {
            if (q.getX() == p.getX() && q.getZ() == p.getZ() || !c.canBeIn(q) || c.travel().isAvoided(q)) continue;
            if (best == null || q.distSqr(c.blockPosition()) < best.distSqr(c.blockPosition())) best = q.immutable();
        }
        return best;
    }

    /** A full shulker box is not the same as an empty one. */
    private static Predicate<ItemStack> is(ItemStack need) {
        return need.getComponentsPatch().isEmpty() ? s -> s.is(need.getItem()) && s.getComponentsPatch().isEmpty() : s -> ItemStack.isSameItemSameComponents(s, need);
    }

    // ------------------------------------------------------------------------------------------------ building

    private CoglingStatus build(ServerLevel level) {
        Lost l = next;
        BlockPos p = l.pos();
        if (!Claims.claim(level, p, c.getUUID()) || !level.getBlockState(p).canBeReplaced()) return again();
        if (flight > 0) {
            if (--flight == 0) {
                if (!fits(level, l, true)) return again();
                put(level, l);
                more(level, l);
            }
            return CoglingStatus.WORKING;
        }
        if (aside != null) {
            if (c.travel().onto(aside) == Travel.Result.MOVING) return CoglingStatus.WALKING;
            aside = null;
        }
        if (pause > 0) {
            pause--;
            return CoglingStatus.WORKING;
        }
        if (scaffold.isRaising()) {
            CoglingStatus s = scaffold.raise(level);
            if (s != null) return s;
            if (scaffold.hasGivenUp()) {
                if (scaffold.wasLacking()) tooHigh = level.getGameTime() + 2400; // as long as it keeps away from a spot at the most
                c.travel().avoid(p);
                again();
                return CoglingStatus.UNREACHABLE;
            }
        }
        if (l.cost().size() == 1 && l.cost().get(0).getComponentsPatch().isEmpty() && cut(level, l.cost().get(0)) instanceof CoglingStatus s) return s;
        Predicate<ItemStack> any = s -> l.cost().stream().anyMatch(n -> is(n).test(s));
        for (ItemStack need : l.cost()) {
            // for a whole wall it brings an armful at once
            int batch = l.cost().size() > 1 ? need.getCount() : Math.max(need.getCount(), Math.min(c.loadLimit(), Math.min(need.getMaxStackSize(), need.getCount() * left)));
            CoglingStatus s = supply.fetch(is(need), any, need.getCount(), batch);
            if (s == null) continue;
            if (s == CoglingStatus.STUCK || s == CoglingStatus.UNREACHABLE) {
                missing.put(need.getItem(), level.getGameTime() + WITHOUT);
                again();
            }
            return s;
        }
        switch (c.travel().near(p, Crane.reach(c))) {
            case MOVING -> { return CoglingStatus.WALKING; }
            case FAILED -> {
                // too high up: a column of scaffolding beside it, which is in nobody's plan, and from its top it goes on
                if (CoglingsConfig.SCAFFOLDS.get() && scaffold.begin(level, p, q -> sites.contains(q) || plan.wants(q))) {
                    c.travel().forgive(p);
                    tooHigh = 0;
                    return CoglingStatus.WORKING;
                }
                if (scaffold.wasLacking()) tooHigh = level.getGameTime() + 2400; // as long as it keeps away from a spot at the most
                again();
                return CoglingStatus.UNREACHABLE;
            }
            case ARRIVED -> { }
        }
        if (isInTheWay(level, l) && !c.isPassenger()) {
            aside = beside(level, p);
            if (aside != null) return CoglingStatus.WALKING;
        }
        if (!level.mayInteract(c.hands(), p) || !fits(level, l, true)) {
            c.travel().avoid(p);
            return again();
        }
        c.toss(p, l.cost().get(0), false);
        flight = swing.time(Crane.isSwing(c, p) ? SWING : FLIGHT);
        if (Crane.isSwing(c, p)) c.spend(CoglingsConfig.ACTION_COST.get());
        return CoglingStatus.WORKING;
    }

    private static final int SWING = 15, CUT = 8, CUTS = 16;

    /** TWO_HANDS and THREE_HOOKS: the next ones of the same kind beside it go along. */
    private void more(ServerLevel level, Lost l) {
        int n = c.knows(Talent.THREE_HOOKS) ? 2 : c.knows(Talent.TWO_HANDS) ? 1 : 0;
        if (n == 0 || l.cost().size() != 1 || !level.getBlockState(l.pos()).is(l.state().getBlock()) && !Weathering.is(level.getBlockState(l.pos()), l.state())) return;
        ItemStack need = l.cost().get(0);
        for (Lost m : lately) {
            if (n == 0) return;
            BlockPos p = m.pos();
            if (m == l || p.distSqr(l.pos()) > 6 || m.cost().size() != 1 || !is(need).test(m.cost().get(0)) || supply.held(is(need)) < m.cost().get(0).getCount() || !level.getBlockState(p).canBeReplaced()
                || !job.usable(p) || !Claims.isFree(level, p, c.getUUID()) || !level.mayInteract(c.hands(), p) || !fits(level, m, true) || isInTheWay(level, m)) continue;
            n--;
            c.toss(p, need, false);
            put(level, m);
            c.spend(CoglingsConfig.ACTION_COST.get());
        }
    }

    /** With a chisel: if what it needs isn't to be had, but something to cut it from. Null if there is nothing to cut. */
    @Nullable
    private CoglingStatus cut(ServerLevel level, ItemStack need) {
        if (supply.held(is(need)) >= need.getCount() || supply.with(is(need)) != null) return null;
        Cuts.Cut k = Cuts.of(c, level, need.getItem(), supply);
        if (k == null) return null;
        int times = Math.max(1, Math.min(CUTS, left * need.getCount()) / k.out());
        CoglingStatus s = supply.fetch(k.of(), x -> k.of().test(x) || is(need).test(x) || x.is(k.makes()), k.in(), k.in() * times);
        if (s == CoglingStatus.STUCK || s == CoglingStatus.UNREACHABLE) {
            missing.put(need.getItem(), level.getGameTime() + WITHOUT);
            again();
        }
        if (s != null) return s;
        if (cutting++ % 4 == 0) {
            c.swing(c.blockPosition().relative(c.getDirection()));
            level.playSound(null, c.blockPosition(), k.wood() ? SoundEvents.AXE_STRIP : SoundEvents.UI_STONECUTTER_TAKE_RESULT, SoundSource.BLOCKS, 0.5F, 1.1F);
            level.sendParticles(new net.minecraft.core.particles.ItemParticleOption(ParticleTypes.ITEM, new ItemStack(k.makes())), c.getX() + 0.4 * c.getLookAngle().x, c.getY() + 0.6, c.getZ() + 0.4 * c.getLookAngle().z, 5, 0.1, 0.1, 0.1, 0.03);
        }
        if (cutting < CUT) return CoglingStatus.WORKING;
        cutting = 0;
        ItemStack made = new ItemStack(k.makes(), k.out());
        supply.use(k.of(), k.in());
        ItemStack over = c.pickUp(made);
        if (!over.isEmpty()) c.spawnAtLocation(over);
        c.spend(CoglingsConfig.ACTION_COST.get());
        c.award("step/chisel");
        return CoglingStatus.WORKING;
    }

    private CoglingStatus again() {
        if (next != null) Claims.release(c.level(), next.pos(), c.getUUID());
        next = null;
        fire = aside = null;
        flight = 0;
        look = 0;
        return CoglingStatus.WORKING;
    }

    /** As if a player had placed it, so land claims have their say. */
    private void put(ServerLevel level, Lost l) {
        BlockPos p = l.pos();
        for (ItemStack need : l.cost()) if (supply.held(is(need)) < need.getCount()) { again(); return; }
        BlockPos other = Wreckage.otherHalf(p, l.state());
        List<BlockSnapshot> before = new ArrayList<>();
        before.add(BlockSnapshot.create(level.dimension(), level, p));
        if (other != null) before.add(BlockSnapshot.create(level.dimension(), level, other));
        BlockState state = Weathering.of(c, p, l.state());
        BlockHelper.placeSchematicBlock(level, state, p, l.cost().get(0).copy(), l.data() == null ? null : l.data().copy());
        BlockState now = level.getBlockState(p);
        if (!now.is(state.getBlock())) {
            c.travel().avoid(p);
            again();
            return;
        }
        if (other == null ? EventHooks.onBlockPlace(c.hands(), before.get(0), Direction.UP) : EventHooks.onMultiBlockPlace(c.hands(), before, Direction.UP)) {
            level.restoringBlockSnapshots = true;
            for (BlockSnapshot b : before.reversed()) b.restore(Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE | Block.UPDATE_SUPPRESS_DROPS); // or half a bed would fall out
            level.restoringBlockSnapshots = false;
            Wreckage.done(level, p);
            c.travel().refuse(p); // and on with what is on its own side
            again();
            return;
        }
        for (ItemStack need : l.cost()) supply.use(is(need), need.getCount());
        Wreckage.done(level, p);
        // Create lays everything dry. What stood in water does so again, unless this is a place where water boils away
        if (now.hasProperty(BlockStateProperties.WATERLOGGED) && (before.get(0).getState().getFluidState().isSourceOfType(Fluids.WATER) || l.state().getValue(BlockStateProperties.WATERLOGGED) && !level.dimensionType().ultraWarm())) {
            level.setBlock(p, now.setValue(BlockStateProperties.WATERLOGGED, true), Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
            level.scheduleTick(p, Fluids.WATER, Fluids.WATER.getTickDelay(level));
        }
        pairUp(level, p, l.state());
        join(level, p);
        c.rebuilt();
        SoundType sound = now.getSoundType(level, p, c);
        level.playSound(null, p, sound.getPlaceSound(), SoundSource.BLOCKS, (sound.getVolume() + 1F) / 2F, sound.getPitch() * 0.8F);
        level.sendParticles(ParticleTypes.CLOUD, p.getX() + 0.5, p.getY() + 0.5, p.getZ() + 0.5, 2, 0.3, 0.3, 0.3, 0.01);
        again();
        swing.blow();
        if (Crane.isOn(c)) c.award("step/crane");
        pause = swing.time(PAUSE);
    }

    /** The first half of a double chest stands alone at first. The second one makes them whole again. */
    private static void pairUp(ServerLevel level, BlockPos p, BlockState s) {
        if (!(s.getBlock() instanceof ChestBlock) || s.getValue(ChestBlock.TYPE) == ChestType.SINGLE || !level.getBlockState(p).is(s.getBlock())) return;
        BlockPos other = p.relative(ChestBlock.getConnectedDirection(s));
        BlockState half = level.getBlockState(other);
        if (half.is(s.getBlock()) && half.getValue(ChestBlock.TYPE) == ChestType.SINGLE && half.getValue(ChestBlock.FACING) == s.getValue(ChestBlock.FACING))
            level.setBlock(other, half.setValue(ChestBlock.TYPE, s.getValue(ChestBlock.TYPE).getOpposite()), Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
    }

    /** Create places blocks without telling those around them. Fences, panes, walls and the two halves of a chest have to find each other again. */
    private static void join(ServerLevel level, BlockPos p) {
        BlockState s = level.getBlockState(p), joined = Block.updateFromNeighbourShapes(s, level, p);
        if (joined != s && joined.is(s.getBlock())) level.setBlock(p, joined, Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
        level.getBlockState(p).updateNeighbourShapes(level, p, Block.UPDATE_ALL);
        level.updateNeighborsAt(p, s.getBlock());
        if (s.hasAnalogOutputSignal()) level.updateNeighbourForOutputSignal(p, s.getBlock());
    }

    // ------------------------------------------------------------------------------------------------ fire

    /** Asks each section of the world for its kinds of blocks first, which takes no time at all; only one that burns is looked through. */
    @Nullable
    private BlockPos fire(ServerLevel level, List<AABB> places) {
        BlockPos best = null;
        double least = Double.MAX_VALUE;
        for (AABB a : places) {
            int x0 = (int) a.minX, x1 = (int) a.maxX - 1, y0 = Math.max(level.getMinBuildHeight(), (int) a.minY), y1 = Math.min(level.getMaxBuildHeight() - 1, (int) a.maxY - 1), z0 = (int) a.minZ, z1 = (int) a.maxZ - 1;
            for (int cx = x0 >> 4; cx <= x1 >> 4; cx++) for (int cz = z0 >> 4; cz <= z1 >> 4; cz++) {
                LevelChunk chunk = level.getChunkSource().getChunkNow(cx, cz);
                if (chunk == null) continue;
                for (int cy = y0 >> 4; cy <= y1 >> 4; cy++) {
                    LevelChunkSection s = chunk.getSection(level.getSectionIndexFromSectionY(cy));
                    if (s.hasOnlyAir() || !s.maybeHas(b -> b.is(BlockTags.FIRE))) continue;
                    BlockPos from = SectionPos.of(cx, cy, cz).origin();
                    for (BlockPos p : BlockPos.betweenClosed(Math.max(x0, from.getX()), Math.max(y0, from.getY()), Math.max(z0, from.getZ()), Math.min(x1, from.getX() + 15), Math.min(y1, from.getY() + 15), Math.min(z1, from.getZ() + 15))) {
                        if (!level.getBlockState(p).is(BlockTags.FIRE) || isHearth(level.getBlockState(p.below())) || !job.usable(p) || !Claims.isFree(level, p, c.getUUID())) continue;
                        double d = p.distToCenterSqr(c.travel().seenFrom(p));
                        if (d < least) { best = p.immutable(); least = d; }
                    }
                }
            }
        }
        return best;
    }

    /** Somebody wants that fire to burn. */
    static boolean isHearth(BlockState below) { return below.is(BlockTags.INFINIBURN_OVERWORLD) || below.is(BlockTags.SOUL_FIRE_BASE_BLOCKS) || below.is(net.neoforged.neoforge.common.Tags.Blocks.NETHERRACKS); }

    private int doused;

    private CoglingStatus douse(ServerLevel level) {
        BlockPos p = fire;
        if (!level.getBlockState(p).is(BlockTags.FIRE) || !Claims.claim(level, p, c.getUUID())) return again();
        if (hose != null && c.is(net.coglings.Specialty.PUMP_HOSE)) {
            CoglingStatus s = hose.douse(level, p);
            if (s != null && s != CoglingStatus.UNREACHABLE) return s;
            again();
            return s == null ? CoglingStatus.WORKING : s;
        }
        switch (c.travel().near(p, 4)) {
            case MOVING -> { return CoglingStatus.WALKING; }
            case FAILED -> { again(); return CoglingStatus.UNREACHABLE; }
            case ARRIVED -> { }
        }
        c.act(p);
        level.removeBlock(p, false);
        level.playSound(null, p, SoundEvents.FIRE_EXTINGUISH, SoundSource.BLOCKS, 0.4F, 1.6F);
        level.sendParticles(ParticleTypes.SMOKE, p.getX() + 0.5, p.getY() + 0.4, p.getZ() + 0.5, 6, 0.2, 0.2, 0.2, 0.01);
        c.mastery().learn(net.coglings.card.Job.MAINTAIN);
        if (++doused % 5 == 0) c.service().add(net.coglings.card.Job.MAINTAIN, 1); // a big fire is one deed, not a hundred
        return again();
    }
}
