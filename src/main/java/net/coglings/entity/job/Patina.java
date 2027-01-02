package net.coglings.entity.job;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.WeakHashMap;
import java.util.function.Predicate;
import javax.annotation.Nullable;
import net.coglings.Specialty;
import net.coglings.Talent;
import net.coglings.card.WorkPoint;
import net.coglings.entity.Cogling;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.neoforged.neoforge.common.DataMapHooks;

/** What a polisher with a specialty turns blocks into: a Weatherer makes them older, a Restorer makes them whole. */
final class Patina {
    /** What becomes of a block, what that takes, and what is left over. Without a predicate it costs nothing but winding. */
    record Change(BlockState to, @Nullable Predicate<ItemStack> takes, int count, ItemStack gives) {
        static Change free(BlockState to) { return new Change(to, null, 0, ItemStack.EMPTY); }
    }

    private static final Map<Block, Block> MOSSY = new HashMap<>(), WHOLE = new HashMap<>();
    static {
        MOSSY.put(Blocks.COBBLESTONE, Blocks.MOSSY_COBBLESTONE);
        MOSSY.put(Blocks.COBBLESTONE_STAIRS, Blocks.MOSSY_COBBLESTONE_STAIRS);
        MOSSY.put(Blocks.COBBLESTONE_SLAB, Blocks.MOSSY_COBBLESTONE_SLAB);
        MOSSY.put(Blocks.COBBLESTONE_WALL, Blocks.MOSSY_COBBLESTONE_WALL);
        MOSSY.put(Blocks.STONE_BRICKS, Blocks.MOSSY_STONE_BRICKS);
        MOSSY.put(Blocks.STONE_BRICK_STAIRS, Blocks.MOSSY_STONE_BRICK_STAIRS);
        MOSSY.put(Blocks.STONE_BRICK_SLAB, Blocks.MOSSY_STONE_BRICK_SLAB);
        MOSSY.put(Blocks.STONE_BRICK_WALL, Blocks.MOSSY_STONE_BRICK_WALL);
        MOSSY.forEach((b, m) -> WHOLE.put(m, b));
        WHOLE.put(Blocks.CRACKED_STONE_BRICKS, Blocks.STONE_BRICKS);
        WHOLE.put(Blocks.CRACKED_NETHER_BRICKS, Blocks.NETHER_BRICKS);
        WHOLE.put(Blocks.CRACKED_DEEPSLATE_BRICKS, Blocks.DEEPSLATE_BRICKS);
        WHOLE.put(Blocks.CRACKED_DEEPSLATE_TILES, Blocks.DEEPSLATE_TILES);
        WHOLE.put(Blocks.CRACKED_POLISHED_BLACKSTONE_BRICKS, Blocks.POLISHED_BLACKSTONE_BRICKS);
    }
    static final Predicate<ItemStack> GREEN = s -> s.is(Items.MOSS_BLOCK) || s.is(Items.VINE) || s.is(Items.MOSS_CARPET), IRON = s -> s.is(Items.IRON_INGOT);
    private static final int ANVIL = 5;

    // ------------------------------------------------------------------------------------------------ who ages what

    private record Place(List<BlockPos> marks, int radius, long until) {}
    private static final Map<Level, Map<UUID, Place>> AGING = new WeakHashMap<>();

    /** A Weatherer at work says so, or a polisher next to it would undo everything for ever. */
    static void weathers(Cogling c, List<WorkPoint> work, int radius) {
        if (!c.is(Specialty.PATINA_FLASK) || c.tickCount % 20 != 0 || c.tension() <= 0) return;
        AGING.computeIfAbsent(c.level(), l -> new HashMap<>()).put(c.getUUID(), new Place(work.stream().map(WorkPoint::pos).toList(), radius, c.level().getGameTime() + 2400)); // also while it is at the dock
    }

    private static boolean isLeftToAge(ServerLevel level, BlockPos p) {
        Map<UUID, Place> m = AGING.get(level);
        if (m == null || m.isEmpty()) return false;
        m.values().removeIf(a -> a.until < level.getGameTime());
        for (Place a : m.values()) for (BlockPos q : a.marks) if (Math.abs(q.getX() - p.getX()) <= a.radius && Math.abs(q.getZ() - p.getZ()) <= a.radius) return true;
        return false;
    }

    // ------------------------------------------------------------------------------------------------ copper

    static Block bare(Block b) { return DataMapHooks.getBlockUnwaxed(b) instanceof Block u ? u : b; }

    static int age(Block b) {
        int n = 0;
        while (n < 8 && DataMapHooks.getPreviousOxidizedStage(b) instanceof Block younger) {
            b = younger;
            n++;
        }
        return n;
    }

    private static boolean isUpper(BlockState s) { return s.hasProperty(BlockStateProperties.DOUBLE_BLOCK_HALF) && s.getValue(BlockStateProperties.DOUBLE_BLOCK_HALF) == DoubleBlockHalf.UPPER; } // the top of a door follows the other half

    private final Cogling c;
    private final Supply supply;
    /** The shade of the copper in the filter slot, or -1 without any. */
    private final int age;
    private long greenAt, ironAt;
    private boolean green, iron;

    Patina(Cogling c, Supply supply, int age) {
        this.c = c;
        this.supply = supply;
        this.age = age;
    }

    /** What the block there should turn into next, or null if it is fine. */
    @Nullable
    Change next(ServerLevel level, BlockPos p, BlockState s, Predicate<ServerLevel> wax) {
        if (s.isAir()) return c.knows(Talent.FILLS_GAPS) ? gap(level, p) : null;
        if (c.is(Specialty.PATINA_FLASK)) return older(level, p, s);
        boolean trowel = c.is(Specialty.MASONS_TROWEL);
        Change whole = trowel ? whole(level, p, s) : null;
        if (whole != null) return whole;
        Block b = s.getBlock(), younger = DataMapHooks.getPreviousOxidizedStage(b), waxed = DataMapHooks.getBlockWaxed(b);
        if (younger == null && waxed == null || isUpper(s)) return null;
        int old = age(b), want = Math.max(0, age);
        if (old > want && younger != null) return isLeftToAge(level, p) ? null : Change.free(younger.withPropertiesOf(s));
        return old == want && waxed != null && wax.test(level) ? new Change(waxed.withPropertiesOf(s), i -> i.is(Items.HONEYCOMB), 1, ItemStack.EMPTY) : null;
    }

    @Nullable
    private Change older(ServerLevel level, BlockPos p, BlockState s) {
        Block b = s.getBlock();
        if (c.knows(Talent.MOSS) && MOSSY.get(b) instanceof Block m) return hasGreen(level) ? new Change(m.withPropertiesOf(s), GREEN, 1, ItemStack.EMPTY) : null;
        if (!(DataMapHooks.getNextOxidizedStage(b) instanceof Block next) || isUpper(s)) return null;
        int most = age < 0 ? 3 : age;
        if (c.knows(Talent.PATCHWORK)) { // each block has a shade of its own, and the greener ones are fewer
            int h = Math.floorMod(p.hashCode() * 31 + p.getX() * 7919 + p.getZ() * 104729 + p.getY() * 1299709, 10);
            most = Math.min(most, h < 4 ? 1 : h < 7 ? 2 : h < 9 ? 3 : 0);
        }
        return age(b) < most ? Change.free(next.withPropertiesOf(s)) : null;
    }

    private boolean hasGreen(ServerLevel level) {
        if (level.getGameTime() >= greenAt) {
            greenAt = level.getGameTime() + 100;
            green = supply.held(GREEN) > 0 || supply.with(GREEN) != null;
        }
        return green;
    }

    @Nullable
    private Change whole(ServerLevel level, BlockPos p, BlockState s) {
        Block b = s.getBlock();
        boolean keeps = c.knows(Talent.SCRAPINGS);
        if (b == Blocks.VINE || b == Blocks.GLOW_LICHEN || b == Blocks.COBWEB) return new Change(Blocks.AIR.defaultBlockState(), null, 0, keeps ? new ItemStack(b == Blocks.COBWEB ? Items.STRING : b.asItem()) : ItemStack.EMPTY);
        if (WHOLE.get(b) instanceof Block w) return isLeftToAge(level, p) && MOSSY.get(w) == b ? null : new Change(w.withPropertiesOf(s), null, 0, keeps && MOSSY.get(w) == b ? new ItemStack(Items.VINE) : ItemStack.EMPTY);
        if (c.knows(Talent.MENDS_ANVILS) && (b == Blocks.CHIPPED_ANVIL || b == Blocks.DAMAGED_ANVIL)) {
            if (level.getGameTime() >= ironAt) {
                ironAt = level.getGameTime() + 100;
                iron = supply.held(IRON) >= ANVIL || supply.with(IRON) != null;
            }
            return iron ? new Change((b == Blocks.DAMAGED_ANVIL ? Blocks.CHIPPED_ANVIL : Blocks.ANVIL).withPropertiesOf(s), IRON, ANVIL, ItemStack.EMPTY) : null;
        }
        return null;
    }

    /** One block missing in a wall or a floor, with the same block on all four sides of it. */
    @Nullable
    private Change gap(ServerLevel level, BlockPos p) {
        for (Direction.Axis a : Direction.Axis.values()) {
            BlockState first = null;
            boolean all = true;
            for (Direction d : Direction.values()) {
                if (d.getAxis() == a) continue;
                BlockState s = level.getBlockState(p.relative(d));
                if (first == null) first = s;
                if (s != first || s.isAir() || s.getBlock() instanceof EntityBlock || !s.isCollisionShapeFullBlock(level, p.relative(d))) { all = false; break; }
            }
            if (!all || !level.getBlockState(p.relative(Direction.get(Direction.AxisDirection.POSITIVE, a))).isAir() && !level.getBlockState(p.relative(Direction.get(Direction.AxisDirection.NEGATIVE, a))).isAir()) continue;
            net.minecraft.world.item.Item i = first.getBlock().asItem();
            Predicate<ItemStack> same = s -> s.is(i);
            if (i != Items.AIR && (supply.held(same) > 0 || supply.with(same) != null)) return new Change(first, same, 1, ItemStack.EMPTY);
        }
        return null;
    }

    /** What goes in the same go: a drop runs down the wall, and the masters do a whole patch. */
    List<BlockPos> more(ServerLevel level, BlockPos p, Block was, Predicate<ServerLevel> wax) {
        List<BlockPos> l = new ArrayList<>();
        boolean patch = c.knows(Talent.ONE_STROKE);
        if (patch) {
            List<BlockPos> next = new ArrayList<>(List.of(p));
            for (int i = 0; i < next.size() && l.size() < 15; i++) for (Direction d : Direction.values()) {
                BlockPos q = next.get(i).relative(d);
                if (l.size() >= 15 || next.contains(q) || !level.isLoaded(q)) continue;
                BlockState s = level.getBlockState(q);
                if (s.isAir() || s.getBlock() != was && !(WHOLE.containsKey(was) && WHOLE.containsKey(s.getBlock())) || next(level, q, s, wax) == null) continue;
                next.add(q);
                l.add(q);
            }
        }
        if (c.knows(Talent.DRIP)) for (int k = 1; k <= 8; k++) {
            BlockPos q = p.below(k);
            BlockState s = level.getBlockState(q);
            if (s.isAir()) break;
            if (!l.contains(q) && next(level, q, s, wax) != null) l.add(q);
        }
        return l;
    }
}
