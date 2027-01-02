package net.coglings.machine;

import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import net.coglings.Coglings;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.CommonHooks;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.common.util.TriState;

/** The stand-in's finger on a block. */
public final class Touch {
    private Touch() {}

    static BlockHitResult hit(BlockPos pos, Direction side) {
        return new BlockHitResult(Vec3.atCenterOf(pos).relative(side, 0.5), side, pos, false);
    }

    /**
     * Asks spawn protection and land claims. The stand-in sneaks, because Create then leaves its value boxes and filters alone.
     * Never ask this about a valve handle: Create turns it from the same event, backwards for a sneaking player.
     */
    public static boolean allowed(ServerLevel level, BlockPos pos, Direction side, FakePlayer hands) {
        if (!level.mayInteract(hands, pos)) return false;
        hands.setShiftKeyDown(true);
        try {
            var event = CommonHooks.onRightClickBlock(hands, InteractionHand.MAIN_HAND, pos, hit(pos, side));
            // Create uses some of its blocks (Analog Levers) right in this event and calls it done, which is not a refusal
            return event.isCanceled() ? event.getCancellationResult().consumesAction() : event.getUseBlock() != TriState.FALSE;
        } catch (RuntimeException | LinkageError e) { // another mod listens to every click and doesn't know what to make of this one
            broken(level.getBlockState(pos), e);
            return false;
        } finally {
            hands.setShiftKeyDown(false);
        }
    }

    /** The same for an animal: whether its owner could feed, shear, milk or slaughter it here. */
    public static boolean allowed(Entity e, FakePlayer hands, boolean strike) {
        try {
            if (strike) return CommonHooks.onPlayerAttackTarget(hands, e);
            var said = CommonHooks.onInteractEntity(hands, e, InteractionHand.MAIN_HAND);
            return said == null || said.consumesAction();
        } catch (RuntimeException | LinkageError x) {
            Coglings.LOG.debug("A mod can't handle a Cogling at {}", e, x);
            return false;
        }
    }

    /** An empty-handed click on the block itself, in the same order as a player's. */
    static void click(ServerLevel level, BlockPos pos, Direction side, FakePlayer hands) { click(level, pos, side, hands, false); }

    static void click(ServerLevel level, BlockPos pos, Direction side, FakePlayer hands, boolean sneaking) {
        BlockState state = level.getBlockState(pos);
        BlockHitResult hit = hit(pos, side);
        hands.setShiftKeyDown(sneaking);
        try {
            if (state.useItemOn(ItemStack.EMPTY, level, hands, InteractionHand.MAIN_HAND, hit) == ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION) state.useWithoutItem(level, hands, hit);
        } catch (RuntimeException | LinkageError e) {
            broken(state, e);
        } finally {
            hands.setShiftKeyDown(false);
            letGo(hands);
        }
    }

    private static final Set<Block> BROKEN = ConcurrentHashMap.newKeySet();

    /** Some blocks expect a real player and fail with a stand-in. That must not end the world, and again each time it is loaded. */
    private static void broken(BlockState state, Throwable e) {
        if (BROKEN.add(state.getBlock())) Coglings.LOG.warn("{} can't be used by a Cogling", state.getBlock(), e);
    }

    /** All Coglings of a player share one stand-in. One that is left looking through a camera or into a window would be of no use to the others. */
    public static void letGo(FakePlayer hands) {
        Entity eyes = hands.getCamera();
        if (eyes != null && eyes != hands) { // other mods can leave nothing there at all
            hands.setCamera(hands);
            if (!(eyes instanceof LivingEntity)) eyes.discard();
        }
        if (hands.containerMenu != hands.inventoryMenu) hands.containerMenu = hands.inventoryMenu;
    }

    public record Used(boolean worked, ItemStack left) {}

    /**
     * Uses an item on a block, through the block's own reaction to it and never the item's, so nothing is placed or poured into the world.
     * The question whether it is allowed goes out with empty hands, or other mods would act on the item already.
     */
    /** @param itemToo whether the item gets its say when the block has none, as flint and steel does at a candle. Only where it is known to be right: a bucket's own idea is to pour itself out. */
    public static Used use(ServerLevel level, BlockPos pos, Direction side, ItemStack item, FakePlayer hands, boolean itemToo) {
        if (item.isEmpty() || !allowed(level, pos, side, hands)) return new Used(false, item);
        ItemStack before = item.copy();
        BlockState was = level.getBlockState(pos);
        hands.setItemInHand(InteractionHand.MAIN_HAND, item);
        try {
            ItemInteractionResult r = was.useItemOn(item, level, hands, InteractionHand.MAIN_HAND, hit(pos, side));
            boolean done = r.consumesAction();
            if (!done && itemToo && r == ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION) done = item.useOn(new net.minecraft.world.item.context.UseOnContext(hands, InteractionHand.MAIN_HAND, hit(pos, side))).consumesAction();
            ItemStack left = hands.getItemInHand(InteractionHand.MAIN_HAND);
            boolean moved = !ItemStack.matches(before, left) || level.getBlockState(pos) != was; // many blocks say yes without doing anything
            return new Used(done && moved, left.copy());
        } catch (RuntimeException | LinkageError e) {
            broken(was, e);
            return new Used(false, before.copyWithCount(Math.min(before.getCount(), hands.getItemInHand(InteractionHand.MAIN_HAND).getCount())));
        } finally {
            hands.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
            letGo(hands);
        }
    }
}
