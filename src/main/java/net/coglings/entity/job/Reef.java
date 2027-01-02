package net.coglings.entity.job;

import com.simibubi.create.foundation.utility.BlockHelper;
import net.coglings.CoglingsConfig;
import net.coglings.entity.Cogling;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BiomeTags;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.BoneMealItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;

/**
 * The part of the Harvest job that is about coral. With a Silk Touch tool in its hand, a Cogling cuts living coral where it stands close, and always leaves some.
 * In a warm ocean, and with bone meal where its harvest goes, it grows more around living coral blocks, slowly.
 */
final class Reef {
    /** It cuts a coral that has this many others around it, and feeds a coral block that has fewer than twice as many: if the two were the same, both would come to rest. */
    private static final int CROWD = 3, CROWD_BY_HAND = 6, LUSH = 6, AROUND = 2, MEAL_EVERY = 400;
    private final HarvestJob job;
    private final Cogling c;
    private long nextMeal;

    Reef(HarvestJob job) {
        this.job = job;
        c = job.who();
    }

    private boolean hasTool(Level level) {
        ItemStack tool = c.tool();
        return CoglingsConfig.REEF.get() && !tool.isEmpty() && EnchantmentHelper.getItemEnchantmentLevel(level.registryAccess().lookupOrThrow(Registries.ENCHANTMENT).getOrThrow(Enchantments.SILK_TOUCH), tool) > 0;
    }

    /** A basket does without the tool, where there is more of it. */
    boolean isByHand(Level level) { return CoglingsConfig.REEF.get() && job.basket().isOn() && !hasTool(level); }

    private static boolean isCoral(BlockState s) { return s.is(BlockTags.CORALS) || s.is(BlockTags.WALL_CORALS); }

    static int around(Level level, BlockPos pos) {
        int n = -(isCoral(level.getBlockState(pos)) ? 1 : 0);
        for (BlockPos p : BlockPos.betweenClosed(pos.offset(-AROUND, -1, -AROUND), pos.offset(AROUND, 1, AROUND))) if (isCoral(level.getBlockState(p))) n++;
        return n;
    }

    boolean cuts(Level level, BlockPos pos, BlockState state) {
        if (isCoral(state)) return hasTool(level) ? around(level, pos) >= CROWD : isByHand(level) && around(level, pos) >= CROWD_BY_HAND;
        return isWeed(level, pos, state) && hasTool(level);
    }

    /** Bone meal brings up more seagrass than coral, and where that stands nothing else can grow. */
    private static boolean isWeed(Level level, BlockPos pos, BlockState state) { return state.is(Blocks.SEAGRASS) && level.getBlockState(pos.below()).is(BlockTags.CORAL_BLOCKS); }

    boolean isHungry(ServerLevel level, BlockPos pos) { return level.getGameTime() >= nextMeal && isBare(level, pos); }

    /** A living coral block with clear water above and little growing around it. */
    boolean isBare(ServerLevel level, BlockPos pos) {
        BlockPos up = pos.above();
        return level.getBlockState(pos).is(BlockTags.CORAL_BLOCKS) && level.getBlockState(up).is(Blocks.WATER) && level.getFluidState(up).isSource()
            && hasTool(level) && level.getBiome(up).is(BiomeTags.PRODUCES_CORALS_FROM_BONEMEAL) && around(level, up) < LUSH;
    }

    void feed(ServerLevel level, BlockPos pos) {
        BoneMealItem.growWaterPlant(new ItemStack(Items.BONE_MEAL), level, pos.above(), Direction.UP);
        nextMeal = level.getGameTime() + MEAL_EVERY;
    }

    void cut(ServerLevel level, BlockPos pos, BlockState state) {
        ItemStack tool = c.tool();
        boolean weed = isWeed(level, pos, state), byHand = !weed && isByHand(level);
        int times = weed ? 1 : job.basket().times();
        BlockHelper.destroyBlockAs(level, pos, c.hands(), byHand ? ItemStack.EMPTY : tool.copy(), 1F, drop -> { if (!byHand) job.store(level, pos, drop.copyWithCount(drop.getCount() * times)); });
        if (level.getBlockState(pos) == state) { // a protection mod said no
            c.travel().avoid(pos);
            return;
        }
        if (weed) return;
        if (byHand) job.store(level, pos, new ItemStack(state.getBlock(), times));
        else tool.hurtAndBreak(1, c, EquipmentSlot.MAINHAND);
        if (job.basket().isOn()) job.basket().picked(level, pos, state);
        c.award("reef");
    }
}
