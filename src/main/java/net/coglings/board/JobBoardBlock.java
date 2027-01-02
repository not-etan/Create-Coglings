package net.coglings.board;

import com.mojang.serialization.MapCodec;
import com.simibubi.create.AllSoundEvents;
import com.simibubi.create.foundation.block.IBE;
import net.coglings.ModRegistry;
import net.coglings.card.PunchCardItem;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.LivingEntity;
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
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.level.pathfinder.PathComputationType;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

/** A board on two legs with Punch Cards pinned to it. Free Coglings nearby take their work from it. */
public class JobBoardBlock extends HorizontalDirectionalBlock implements IBE<JobBoardBlockEntity> {
    public static final MapCodec<JobBoardBlock> CODEC = simpleCodec(JobBoardBlock::new);
    /** How many are pinned, so that it shows without a renderer of its own. */
    public static final IntegerProperty CARDS = IntegerProperty.create("cards", 0, JobBoardBlockEntity.SLOTS);
    private static final VoxelShape ALONG_X = Block.box(0, 0, 6, 16, 16, 10), ALONG_Z = Block.box(6, 0, 0, 10, 16, 16);

    public JobBoardBlock(Properties p) {
        super(p);
        registerDefaultState(defaultBlockState().setValue(FACING, Direction.NORTH).setValue(CARDS, 0));
    }

    @Override protected MapCodec<? extends HorizontalDirectionalBlock> codec() { return CODEC; }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> b) {
        b.add(FACING, CARDS);
    }

    /** Its face looks at whoever puts it up. */
    @Override
    public BlockState getStateForPlacement(BlockPlaceContext ctx) {
        return defaultBlockState().setValue(FACING, ctx.getHorizontalDirection().getOpposite());
    }

    @Override
    public void setPlacedBy(Level level, BlockPos pos, BlockState state, LivingEntity placer, ItemStack stack) {
        super.setPlacedBy(level, pos, state, placer, stack);
        if (stack.has(net.minecraft.core.component.DataComponents.CUSTOM_NAME) && !level.isClientSide) withBlockEntityDo(level, pos, be -> be.rename(stack.getHoverName().getString())); // named on an anvil
        if (placer instanceof Player p) withBlockEntityDo(level, pos, be -> be.setOwner(p.getUUID()));
    }

    @Override protected VoxelShape getShape(BlockState s, BlockGetter w, BlockPos p, CollisionContext c) { return s.getValue(FACING).getAxis() == Direction.Axis.Z ? ALONG_X : ALONG_Z; }
    @Override protected boolean isPathfindable(BlockState s, PathComputationType t) { return false; }

    /** A card in the hand is pinned up at once. */
    @Override
    protected ItemInteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hit) {
        if (stack.getItem() instanceof net.minecraft.world.item.DyeItem dye && !player.isShiftKeyDown() && net.coglings.CoglingsConfig.get(net.coglings.CoglingsConfig.TEAMS)) { // a board for one colour
            JobBoardBlockEntity board = getBlockEntity(level, pos);
            if (board == null) return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
            if (level.isClientSide) return ItemInteractionResult.SUCCESS;
            board.adopt(player);
            if (!board.mayUse(player)) {
                AllSoundEvents.DENY.playOnServer(level, pos, 0.6F, 1F);
                player.displayClientMessage(Component.translatable("create_coglings.cogling.board_not_yours").withStyle(ChatFormatting.RED), true);
                return ItemInteractionResult.CONSUME;
            }
            boolean same = dye.getDyeColor() == board.team();
            board.setTeam(same ? null : dye.getDyeColor());
            player.displayClientMessage(same ? Component.translatable("create_coglings.team.board_everyone") : Component.translatable("create_coglings.team.board_only", net.coglings.entity.CrewBell.name(dye.getDyeColor())), true);
            return ItemInteractionResult.CONSUME;
        }
        if (!(stack.getItem() instanceof PunchCardItem) || player.isShiftKeyDown()) return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
        JobBoardBlockEntity be = getBlockEntity(level, pos);
        if (be == null) return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
        if (level.isClientSide) return ItemInteractionResult.SUCCESS;
        be.adopt(player);
        String no = !be.mayUse(player) ? "board_not_yours" : JobBoardBlockEntity.refusal(stack);
        int slot = no != null ? -1 : be.pin(stack);
        if (no == null && slot < 0) no = "board_full";
        if (no != null) {
            AllSoundEvents.DENY.playOnServer(level, pos, 0.6F, 1F);
            player.displayClientMessage(Component.translatable("create_coglings.cogling." + no).withStyle(ChatFormatting.RED), true);
            return ItemInteractionResult.CONSUME;
        }
        if (!player.hasInfiniteMaterials()) stack.shrink(1);
        level.playSound(null, pos, SoundEvents.ITEM_FRAME_ADD_ITEM, SoundSource.BLOCKS, 0.8F, 1F);
        player.displayClientMessage(Component.translatable(JobBoardBlockEntity.isOnlyKept(be.card(slot)) ? "create_coglings.board.pinned_kept" : "create_coglings.board.pinned", PunchCardItem.shortLabel(be.card(slot))).withStyle(ChatFormatting.GREEN), true);
        return ItemInteractionResult.CONSUME;
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (level.isClientSide) return InteractionResult.SUCCESS;
        JobBoardBlockEntity be = getBlockEntity(level, pos);
        if (be == null || !(player instanceof ServerPlayer sp)) return InteractionResult.PASS;
        be.adopt(player);
        if (!be.mayUse(player)) {
            player.displayClientMessage(Component.translatable("create_coglings.cogling.board_not_yours").withStyle(ChatFormatting.RED), true);
            return InteractionResult.CONSUME;
        }
        sp.openMenu(be, pos);
        return InteractionResult.CONSUME;
    }

    @Override
    protected void onRemove(BlockState state, Level level, BlockPos pos, BlockState now, boolean moved) {
        if (!state.is(now.getBlock())) withBlockEntityDo(level, pos, JobBoardBlockEntity::scatter);
        super.onRemove(state, level, pos, now, moved);
    }

    @Override public Class<JobBoardBlockEntity> getBlockEntityClass() { return JobBoardBlockEntity.class; }
    @Override public BlockEntityType<? extends JobBoardBlockEntity> getBlockEntityType() { return ModRegistry.JOB_BOARD_BE.get(); }
}
