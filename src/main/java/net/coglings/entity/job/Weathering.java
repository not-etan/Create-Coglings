package net.coglings.entity.job;

import java.util.Map;
import net.coglings.Talent;
import net.coglings.entity.Cogling;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;

/** WEATHERED: a stone here and there looks as if it had been there for a hundred years. Always the same ones, so that somebody who mends the wall gets the same wall. */
final class Weathering {
    private Weathering() {}

    private static final int ONE_IN = 6;
    private static final Map<Block, Block[]> OLD = Map.ofEntries(
        Map.entry(Blocks.STONE_BRICKS, new Block[] {Blocks.CRACKED_STONE_BRICKS, Blocks.MOSSY_STONE_BRICKS}), Map.entry(Blocks.STONE_BRICK_STAIRS, new Block[] {Blocks.MOSSY_STONE_BRICK_STAIRS}), Map.entry(Blocks.STONE_BRICK_SLAB, new Block[] {Blocks.MOSSY_STONE_BRICK_SLAB}), Map.entry(Blocks.STONE_BRICK_WALL, new Block[] {Blocks.MOSSY_STONE_BRICK_WALL}),
        Map.entry(Blocks.COBBLESTONE, new Block[] {Blocks.MOSSY_COBBLESTONE}), Map.entry(Blocks.COBBLESTONE_STAIRS, new Block[] {Blocks.MOSSY_COBBLESTONE_STAIRS}), Map.entry(Blocks.COBBLESTONE_SLAB, new Block[] {Blocks.MOSSY_COBBLESTONE_SLAB}), Map.entry(Blocks.COBBLESTONE_WALL, new Block[] {Blocks.MOSSY_COBBLESTONE_WALL}),
        Map.entry(Blocks.DEEPSLATE_BRICKS, new Block[] {Blocks.CRACKED_DEEPSLATE_BRICKS}), Map.entry(Blocks.DEEPSLATE_TILES, new Block[] {Blocks.CRACKED_DEEPSLATE_TILES}), Map.entry(Blocks.NETHER_BRICKS, new Block[] {Blocks.CRACKED_NETHER_BRICKS}), Map.entry(Blocks.POLISHED_BLACKSTONE_BRICKS, new Block[] {Blocks.CRACKED_POLISHED_BLACKSTONE_BRICKS}));

    static BlockState of(Cogling c, BlockPos p, BlockState s) {
        Block[] old = OLD.get(s.getBlock());
        if (old == null || !c.knows(Talent.WEATHERED)) return s;
        int n = Math.floorMod((int) (net.minecraft.util.Mth.getSeed(p) >> 20), ONE_IN * old.length);
        return n < old.length ? old[n].withPropertiesOf(s) : s;
    }

    /** As good as what the plan shows. */
    static boolean is(BlockState now, BlockState wanted) {
        Block[] old = OLD.get(wanted.getBlock());
        if (old != null) for (Block b : old) if (now.is(b)) return true;
        return false;
    }
}
