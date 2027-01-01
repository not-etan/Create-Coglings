package net.coglings.rack;

import com.mojang.serialization.MapCodec;
import com.simibubi.create.foundation.block.IBE;
import net.coglings.ModRegistry;
import net.coglings.card.PunchCardItem;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.pathfinder.PathComputationType;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * A rack on the wall for Punch Cards that are not in use: eight pockets, each card in its own, and a look at the rack tells what each is called.
 * It only keeps them. Work is handed out by the Job Board.
 */
public class CardRackBlock extends HorizontalDirectionalBlock implements IBE<CardRackBlockEntity> {
    public static final MapCodec<CardRackBlock> CODEC = simpleCodec(CardRackBlock::new);
    public static final int SLOTS = 8, ACROSS = 4;
    /** Which pockets hold a card, for the look of the block. */
    public static final BooleanProperty[] CARD = new BooleanProperty[SLOTS];
    static { for (int i = 0; i < SLOTS; i++) CARD[i] = BooleanProperty.create("card_" + i); }
    private static final VoxelShape NORTH = Block.box(0, 2, 12, 16, 14, 16), SOUTH = Block.box(0, 2, 0, 16, 14, 4), EAST = Block.box(0, 2, 0, 4, 14, 16), WEST = Block.box(12, 2, 0, 16, 14, 16);

    public CardRackBlock(Properties p) {
        super(p);
        BlockState s = defaultBlockState().setValue(FACING, Direction.NORTH);
        for (BooleanProperty c : CARD) s = s.setValue(c, false);
        registerDefaultState(s);
    }

    @Override protected MapCodec<? extends HorizontalDirectionalBlock> codec() { return CODEC; }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> b) {
        b.add(FACING);
        b.add(CARD);
    }

    /** On a wall it hangs on that wall. Put on the floor or under a ceiling, its face looks at whoever puts it up. */
    @Override
    public BlockState getStateForPlacement(BlockPlaceContext ctx) {
        Direction face = ctx.getClickedFace();
        return defaultBlockState().setValue(FACING, face.getAxis().isHorizontal() ? face : ctx.getHorizontalDirection().getOpposite());
    }

    @Override
    protected VoxelShape getShape(BlockState s, BlockGetter w, BlockPos p, CollisionContext c) {
        return switch (s.getValue(FACING)) { case SOUTH -> SOUTH; case EAST -> EAST; case WEST -> WEST; default -> NORTH; };
    }

    /** The pocket someone points at: four across, two rows, counted from the top left as the model has them. */
    static int pocket(BlockState state, BlockPos pos, Vec3 hit) {
        double x = hit.x - pos.getX(), y = hit.y - pos.getY(), z = hit.z - pos.getZ();
        double along = switch (state.getValue(FACING)) { case EAST -> 1 - z; case SOUTH -> x; case WEST -> z; default -> 1 - x; }; // from the left of whoever stands in front of it
        int col = Math.clamp((int) Math.floor((along * 16 - 0.625) / 3.75), 0, ACROSS - 1);
        return (y >= 0.5 ? 0 : ACROSS) + col;
    }

    /** A card in the hand goes into the pocket pointed at, or the first that is free. */
    @Override
    protected ItemInteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hit) {
        if (!(stack.getItem() instanceof PunchCardItem)) return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
        CardRackBlockEntity be = getBlockEntity(level, pos);
        if (be == null) return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
        if (level.isClientSide) return ItemInteractionResult.SUCCESS;
        int slot = be.free(pocket(state, pos, hit.getLocation()));
        if (slot < 0) {
            player.displayClientMessage(Component.translatable("create_coglings.rack.full"), true);
            return ItemInteractionResult.CONSUME;
        }
        be.put(slot, player.hasInfiniteMaterials() ? stack.copyWithCount(1) : stack.split(1));
        level.playSound(null, pos, SoundEvents.ITEM_FRAME_ADD_ITEM, SoundSource.BLOCKS, 0.8F, 1.1F);
        return ItemInteractionResult.CONSUME;
    }

    /** An empty hand takes the card pointed at. */
    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        CardRackBlockEntity be = getBlockEntity(level, pos);
        if (be == null) return InteractionResult.PASS;
        int slot = pocket(state, pos, hit.getLocation());
        if (be.card(slot).isEmpty()) return InteractionResult.PASS;
        if (level.isClientSide) return InteractionResult.SUCCESS;
        ItemStack card = be.take(slot);
        if (!player.getInventory().add(card)) player.drop(card, false);
        level.playSound(null, pos, SoundEvents.ITEM_FRAME_REMOVE_ITEM, SoundSource.BLOCKS, 0.8F, 1.1F);
        return InteractionResult.CONSUME;
    }

    @Override
    protected void onRemove(BlockState state, Level level, BlockPos pos, BlockState now, boolean moved) {
        if (!state.is(now.getBlock())) withBlockEntityDo(level, pos, CardRackBlockEntity::scatter);
        super.onRemove(state, level, pos, now, moved);
    }

    @Override protected boolean isPathfindable(BlockState s, PathComputationType t) { return false; }
    @Override protected boolean hasAnalogOutputSignal(BlockState s) { return true; }
    /** A comparator counts the cards. */
    @Override protected int getAnalogOutputSignal(BlockState s, Level level, BlockPos pos) { int n = 0; for (BooleanProperty c : CARD) if (s.getValue(c)) n++; return n; }

    @Override public Class<CardRackBlockEntity> getBlockEntityClass() { return CardRackBlockEntity.class; }
    @Override public BlockEntityType<? extends CardRackBlockEntity> getBlockEntityType() { return ModRegistry.CARD_RACK_BE.get(); }
}
