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
                if (d >= least || closed.containsKey(ChunkPos.asLong(s.at)) || !usable(s.at) || !Claims.isFree(level, s.at, c.getUUID()) || !level.mayInteract(c.hands(), s.at)) continue;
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
        if (pause > 0) {
            pause--;
            return CoglingStatus.WORKING;
        }
        read(level);
        if (broken) c.setAt(Component.translatable("create_coglings.goggles.plan_broken"));
        if (now == null && (delivers || left == 0) && c.isCarrying()) {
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
        switch (c.travel().near(p, CoglingsConfig.TOSS.get())) {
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
        if (hands < Mth.clamp((int) (8 + state.getDestroySpeed(level, p) * 4), 8, 100)) return CoglingStatus.WORKING;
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
        take(level, p, state);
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

    private void take(ServerLevel level, BlockPos p, BlockState state) {
        ItemStack tool = tool(level);
        List<ItemStack> got = new ArrayList<>();
        BlockHelper.destroyBlockAs(level, p, c.hands(), tool, 1F, got::add);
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
        for (ItemStack s : got) {
            ItemStack over = c.pickUp(s);
            if (!over.isEmpty()) c.spawnAtLocation(over);
        }
        c.service().add(net.coglings.card.Job.MAINTAIN, 1);
        c.award("job/wrecker");
    }
}
