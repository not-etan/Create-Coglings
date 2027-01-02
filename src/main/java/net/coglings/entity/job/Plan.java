package net.coglings.entity.job;

import com.simibubi.create.AllDataComponents;
import com.simibubi.create.AllItems;
import com.simibubi.create.content.schematics.SchematicPrinter;
import com.simibubi.create.foundation.utility.BlockHelper;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Set;
import javax.annotation.Nullable;
import net.coglings.entity.Cogling;
import net.coglings.entity.Wreckage;
import net.coglings.entity.Wreckage.Lost;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BedPart;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;

/**
 * What a builder reads from the Schematic in its hand: every block of it that is not there yet, from the bottom up.
 * It is read the way a Schematicannon reads it, so the plan stands where the Schematic was placed, turned and mirrored as it was.
 * A builder only ever fills in: where something else stands already, that stays. Whatever can't be had as an item, and the entities, are left out.
 */
final class Plan {
    /** So many blocks of one plan at most, and so many handed on at a time: the lowest ones, which are built first anyway. */
    private static final int MOST = 32_000, AT_A_TIME = 256;
    private final Cogling c;
    private ItemStack read = ItemStack.EMPTY;
    private final List<Lost> todo = new ArrayList<>();
    private final Set<BlockPos> wanted = new HashSet<>();
    /** For those who dig: what the plan wants empty, and the lowest blocks of it in each column. */
    private final Set<BlockPos> hollow = new HashSet<>();
    private final List<BlockPos> under = new ArrayList<>();
    private static final int MOST_DUG = 8192;
    private int all, left, inTheWay, skipped;
    private boolean broken, done;

    Plan(Cogling c) {
        this.c = c;
    }

    /** A Schematic that has been put where it is to be built. One that is only held up has no place yet. */
    public static boolean is(ItemStack s) {
        return AllItems.SCHEMATIC.isIn(s) && s.getOrDefault(AllDataComponents.SCHEMATIC_DEPLOYED, false) && s.has(AllDataComponents.SCHEMATIC_ANCHOR);
    }

    boolean exists() { return all > 0; }
    boolean isBroken() { return broken; }
    int left() { return left; }
    int all() { return all; }
    int inTheWay() { return inTheWay; }
    int skipped() { return skipped; }
    /** Some block of the plan goes here, so nothing else should be put there for the time being. */
    boolean wants(BlockPos pos) { return wanted.contains(pos); }

    /** True once, when the last block is in. */
    boolean isJustDone() {
        if (done || all == 0 || left > 0) return false;
        done = true;
        return true;
    }

    private void read(ServerLevel level) {
        ItemStack tool = c.tool();
        if (ItemStack.matches(tool, read)) return;
        read = tool.copy();
        todo.clear();
        wanted.clear();
        hollow.clear();
        under.clear();
        all = left = inTheWay = skipped = 0;
        broken = done = false;
        if (!is(tool) || !net.coglings.CoglingsConfig.PLANS.get()) return;
        try {
            SchematicPrinter printer = new SchematicPrinter();
            printer.loadSchematic(tool, level, true);
            if (!printer.isLoaded() || printer.isErrored()) {
                broken = true;
                return;
            }
            Map<BlockState, List<ItemStack>> costs = new HashMap<>();
            long now = level.getGameTime();
            while (todo.size() < MOST && printer.advanceCurrentPos() && printer.getPrintStage() != SchematicPrinter.PrintStage.ENTITIES)
                printer.handleCurrentTarget((pos, state, be) -> {
                    if (state.isAir() && hollow.size() < MOST_DUG) hollow.add(pos.immutable());
                    if (state.isAir() || state.is(Wreckage.LEFT_ALONE) || isSecondHalf(state)) return;
                    List<ItemStack> cost = be == null ? costs.computeIfAbsent(state, s -> orNone(Wreckage.cost(level, pos, s, null))) : orNone(Wreckage.cost(level, pos, state, be));
                    if (cost.isEmpty()) { // nothing a Cogling could hold in its arms: fluids, fire, a belt
                        skipped++;
                        return;
                    }
                    CompoundTag data = be == null ? null : BlockHelper.prepareBlockEntityData(level, state, be);
                    todo.add(new Lost(pos.immutable(), state, data, cost, null, now, false));
                }, (pos, entity) -> { });
        } catch (RuntimeException | LinkageError e) { // a Schematic from another version of some mod
            broken = true;
            todo.clear();
        }
        todo.sort(Comparator.comparingInt(l -> l.pos().getY()));
        for (Lost l : todo) wanted.add(l.pos());
        if (!todo.isEmpty()) for (Lost l : todo) if (l.pos().getY() == todo.get(0).pos().getY() && l.state().isCollisionShapeFullBlock(net.minecraft.world.level.EmptyBlockGetter.INSTANCE, BlockPos.ZERO)) under.add(l.pos());
        all = left = todo.size();
    }

    private static List<ItemStack> orNone(@Nullable List<ItemStack> cost) { return cost == null ? List.of() : cost; }

    /** The head of a bed and the top of a door come with the other half. */
    private static boolean isSecondHalf(BlockState s) {
        return s.hasProperty(BlockStateProperties.DOUBLE_BLOCK_HALF) && s.getValue(BlockStateProperties.DOUBLE_BLOCK_HALF) == DoubleBlockHalf.UPPER
            || s.hasProperty(BlockStateProperties.BED_PART) && s.hasProperty(BlockStateProperties.HORIZONTAL_FACING) && s.getValue(BlockStateProperties.BED_PART) == BedPart.HEAD;
    }

    /** Adds up what the blocks that are still missing take. */
    void require(ServerLevel level, it.unimi.dsi.fastutil.objects.Object2IntMap<net.minecraft.world.item.Item> into) {
        for (Lost l : todo) {
            if (level.isLoaded(l.pos()) && !level.getBlockState(l.pos()).canBeReplaced()) continue; // built, or something in the way
            for (ItemStack s : l.cost()) into.mergeInt(s.getItem(), s.getCount(), Integer::sum);
        }
    }

    List<BlockPos> under() { return under; }

    /** Earth and rock where the plan wants something else, or nothing. */
    List<BlockPos> natural(ServerLevel level) {
        List<BlockPos> l = new ArrayList<>();
        for (BlockPos p : hollow) if (level.isLoaded(p) && isNatural(level, p)) l.add(p);
        for (Lost t : todo) if (level.isLoaded(t.pos()) && isNatural(level, t.pos()) && !level.getBlockState(t.pos()).is(t.state().getBlock())) l.add(t.pos());
        return l;
    }

    private static boolean isNatural(ServerLevel level, BlockPos p) { return level.getBlockState(p).is(Ground.NATURAL) || level.getBlockState(p).is(Ground.ORES); }

    /** What is still to be built, the lowest first. Looks at the world for each block, so it is asked every two seconds and not every tick. */
    List<Lost> pending(ServerLevel level) {
        read(level);
        if (todo.isEmpty()) {
            left = 0;
            return List.of();
        }
        List<Lost> out = new ArrayList<>();
        int open = 0, blocked = 0;
        for (Iterator<Lost> it = todo.iterator(); it.hasNext(); ) {
            Lost l = it.next();
            if (!level.isLoaded(l.pos())) {
                open++;
                continue;
            }
            BlockState now = level.getBlockState(l.pos());
            if (now.is(l.state().getBlock()) || Weathering.is(now, l.state())) { // there it is, however it got there
                it.remove();
                wanted.remove(l.pos());
                continue;
            }
            if (!now.canBeReplaced()) { // something else stands here, and that is not for a builder to decide
                blocked++;
                continue;
            }
            open++;
            if (out.size() < AT_A_TIME && !c.travel().isAvoided(l.pos())) out.add(l);
        }
        left = open;
        inTheWay = blocked;
        return out;
    }
}
