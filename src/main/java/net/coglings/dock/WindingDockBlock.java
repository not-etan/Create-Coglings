package net.coglings.dock;

import com.simibubi.create.content.kinetics.base.HorizontalKineticBlock;
import com.simibubi.create.foundation.block.IBE;
import net.coglings.ModRegistry;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.pathfinder.PathComputationType;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

/** Winds the Cogling standing in front of it. Runs on rotation through its back, or on furnace fuel when it isn't turning. */
public class WindingDockBlock extends HorizontalKineticBlock implements IBE<WindingDockBlockEntity> {
    public static final BooleanProperty LIT = BlockStateProperties.LIT;
    private static final VoxelShape SHAPE = Block.box(0, 0, 0, 16, 15, 16);

    public WindingDockBlock(Properties p) {
        super(p);
        registerDefaultState(defaultBlockState().setValue(LIT, false));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> b) {
        super.createBlockStateDefinition(b.add(LIT));
    }

    /** The front faces the player unless a shaft next to it says otherwise. */
    @Override
    public BlockState getStateForPlacement(BlockPlaceContext ctx) {
        Direction shaft = getPreferredHorizontalFacing(ctx);
        return shaft == null || ctx.getPlayer() != null && ctx.getPlayer().isShiftKeyDown() ? super.getStateForPlacement(ctx) : defaultBlockState().setValue(HORIZONTAL_FACING, shaft.getOpposite());
    }

    @Override public boolean hasShaftTowards(LevelReader w, BlockPos p, BlockState s, Direction f) { return f == s.getValue(HORIZONTAL_FACING).getOpposite(); }
    @Override public Direction.Axis getRotationAxis(BlockState s) { return s.getValue(HORIZONTAL_FACING).getAxis(); }

    @Override
    protected boolean areStatesKineticallyEquivalent(BlockState a, BlockState b) {
        return super.areStatesKineticallyEquivalent(a, b) && a.getValue(HORIZONTAL_FACING) == b.getValue(HORIZONTAL_FACING);
    }

    @Override protected VoxelShape getShape(BlockState s, BlockGetter w, BlockPos p, CollisionContext c) { return SHAPE; }
    @Override protected boolean hasAnalogOutputSignal(BlockState s) { return true; }
    /** How full its spring is, so that a generator can start when it runs low. */
    @Override protected int getAnalogOutputSignal(BlockState s, Level level, BlockPos pos) { return getBlockEntityOptional(level, pos).map(WindingDockBlockEntity::signal).orElse(0); }
    /** Upwards only, for a lamp or a Nixie Tube on top: while someone of its crew needs their owner. It is no signal source otherwise, so dust doesn't turn to it and a clutch beside it is left alone. */
    @Override protected int getSignal(BlockState s, BlockGetter level, BlockPos pos, Direction side) { return side == Direction.DOWN && level.getBlockEntity(pos) instanceof WindingDockBlockEntity dock && dock.alarm() ? 15 : 0; }
    @Override protected boolean isPathfindable(BlockState s, PathComputationType t) { return false; }

    @Override
    protected ItemInteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hit) {
        if (!WindingDockBlockEntity.isFuel(stack)) return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
        WindingDockBlockEntity be = getBlockEntity(level, pos);
        if (be == null) return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
        if (!level.isClientSide) {
            ItemStack rest = be.fuel.insertItem(0, stack.copy(), false);
            if (rest.getCount() == stack.getCount()) return ItemInteractionResult.CONSUME;
            if (!player.hasInfiniteMaterials()) player.setItemInHand(hand, rest);
            level.playSound(null, pos, SoundEvents.ITEM_FRAME_ADD_ITEM, SoundSource.BLOCKS, 0.7F, 0.8F);
        }
        return ItemInteractionResult.sidedSuccess(level.isClientSide);
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (!player.getMainHandItem().isEmpty()) return InteractionResult.PASS;
        return onBlockEntityUse(level, pos, be -> {
            if (be.fuel.getStackInSlot(0).isEmpty()) return InteractionResult.PASS;
            if (!level.isClientSide) {
                player.getInventory().placeItemBackInInventory(be.fuel.getStackInSlot(0).copy());
                be.fuel.setStackInSlot(0, ItemStack.EMPTY);
            }
            return InteractionResult.sidedSuccess(level.isClientSide);
        });
    }

    @Override
    public void animateTick(BlockState s, Level level, BlockPos pos, RandomSource r) {
        if (!s.getValue(LIT)) return;
        // the chimney sits off centre and turns with the block
        double cx = 11 / 16.0 - 0.5, cz = 10 / 16.0 - 0.5;
        Direction f = s.getValue(HORIZONTAL_FACING);
        double x = switch (f) { case SOUTH -> -cx; case EAST -> -cz; case WEST -> cz; default -> cx; };
        double z = switch (f) { case SOUTH -> -cz; case EAST -> cx; case WEST -> -cx; default -> cz; };
        level.addParticle(ParticleTypes.SMOKE, pos.getX() + 0.5 + x, pos.getY() + 1.27, pos.getZ() + 0.5 + z, 0, 0.03, 0);
        if (r.nextInt(12) == 0) level.playLocalSound(pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5, SoundEvents.FURNACE_FIRE_CRACKLE, SoundSource.BLOCKS, 0.6F, 1.1F, false);
    }

    @Override public Class<WindingDockBlockEntity> getBlockEntityClass() { return WindingDockBlockEntity.class; }
    @Override public BlockEntityType<? extends WindingDockBlockEntity> getBlockEntityType() { return ModRegistry.WINDING_DOCK_BE.get(); }
}
