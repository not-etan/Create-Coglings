package net.coglings.entity.job;

import javax.annotation.Nullable;
import net.coglings.Coglings;
import net.coglings.Specialty;
import net.coglings.Talent;
import net.coglings.card.Trade;
import net.coglings.entity.Cogling;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.DoublePlantBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;

/** The Wicker Basket: for what grows wild. It only takes some where enough of the same kind stands around, so the patch is never picked bare. */
final class Basket {
    private static final TagKey<Block> GATHERED = TagKey.create(Registries.BLOCK, Coglings.id("gathered"));
    private static final int LEAVES = 3, FAR = 4, EVERY = 4, LUCK = 12;
    private static final TagKey<Item> FINDS = TagKey.create(Registries.ITEM, Coglings.id("lucky_finds")), FINDS_IN_WATER = TagKey.create(Registries.ITEM, Coglings.id("lucky_finds_in_water"));
    private final Cogling c;
    private int picked;

    Basket(Cogling c) { this.c = c; }

    boolean isOn() { return c.is(Specialty.WICKER_BASKET); }

    /** Something wild with enough of its kind around it. */
    boolean finds(Level level, BlockPos pos, BlockState s) { return isOn() && s.is(GATHERED) && isPlenty(level, pos, s); }

    static boolean isPlenty(Level level, BlockPos pos, BlockState s) {
        int n = 0;
        for (BlockPos p : BlockPos.betweenClosed(pos.offset(-FAR, -2, -FAR), pos.offset(FAR, 2, FAR))) {
            BlockState o = level.getBlockState(p);
            if (o.is(s.getBlock()) && !p.equals(pos) && !(o.hasProperty(DoublePlantBlock.HALF) && o.getValue(DoublePlantBlock.HALF) == DoubleBlockHalf.UPPER) && ++n >= LEAVES) return true;
        }
        return false;
    }

    /** One that it has picked comes twice. */
    int times() { return c.knows(Talent.BUMPER_BASKET) && picked % 2 == 1 ? 2 : 1; }

    /** One is in the basket. Every fourth goes back into the ground, for those that know how. */
    void picked(ServerLevel level, BlockPos from, BlockState was) {
        picked++;
        if (picked % LUCK == 0 && c.knows(Talent.LUCKY_FIND)) net.minecraft.core.registries.BuiltInRegistries.ITEM.getTag(c.trade() == Trade.REEFKEEPER ? FINDS_IN_WATER : FINDS).flatMap(t -> t.getRandomElement(c.getRandom())).ifPresent(i -> {
            ItemStack find = new ItemStack(i), over = c.pickUp(find.copy());
            if (!over.isEmpty()) c.spawnAtLocation(over);
            c.toss(from, find, true);
            level.sendParticles(ParticleTypes.HAPPY_VILLAGER, from.getX() + 0.5, from.getY() + 0.5, from.getZ() + 0.5, 6, 0.3, 0.3, 0.3, 0);
        });
        if (picked % EVERY != 0 || !c.knows(Talent.SPREADER)) return;
        Item kind = was.getBlock().asItem();
        BlockPos to = c.load().countItem(kind) == 0 ? null : free(level, from, was);
        if (to == null || !Rounds.put(c, level, to, was)) return;
        if (was.getBlock() instanceof DoublePlantBlock) level.setBlock(to.above(), was.setValue(DoublePlantBlock.HALF, DoubleBlockHalf.UPPER), Block.UPDATE_ALL);
        c.load().removeItemType(kind, 1);
        c.loadChanged();
        c.toss(to, new ItemStack(kind), false);
    }

    @Nullable
    private BlockPos free(ServerLevel level, BlockPos at, BlockState s) {
        boolean wet = s.hasProperty(BlockStateProperties.WATERLOGGED) && s.getValue(BlockStateProperties.WATERLOGGED);
        for (int i = 0; i < 24; i++) {
            BlockPos p = at.offset(c.getRandom().nextInt(2 * FAR + 1) - FAR, c.getRandom().nextInt(3) - 1, c.getRandom().nextInt(2 * FAR + 1) - FAR);
            BlockState there = level.getBlockState(p);
            if (!p.equals(at) && (wet ? there.is(Blocks.WATER) && there.getFluidState().isSource() && level.getBlockState(p.below()).is(BlockTags.CORAL_BLOCKS) : there.isAir() && (!(s.getBlock() instanceof DoublePlantBlock) || level.getBlockState(p.above()).isAir())) && s.canSurvive(level, p) && level.mayInteract(c.hands(), p)) return p;
        }
        return null;
    }
}
