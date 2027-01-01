package net.coglings.cubby;

import com.mojang.serialization.MapCodec;
import com.simibubi.create.foundation.block.IBE;
import net.coglings.ModRegistry;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.phys.BlockHitResult;

/**
 * A little home. A Cogling with nothing to do walks to a free one nearby and tucks in, and stays there, out of the way and at no cost to the server,
 * until there is work for it: a card from a Job Board, a roll call, or a knock on the door.
 */
public class CubbyBlock extends HorizontalDirectionalBlock implements IBE<CubbyBlockEntity> {
    public static final MapCodec<CubbyBlock> CODEC = simpleCodec(CubbyBlock::new);
    /** Somebody is in: two eyes in the dark. */
    public static final BooleanProperty OCCUPIED = BooleanProperty.create("occupied");

    public CubbyBlock(Properties p) {
        super(p);
        registerDefaultState(defaultBlockState().setValue(FACING, Direction.NORTH).setValue(OCCUPIED, false));
    }

    @Override protected MapCodec<? extends HorizontalDirectionalBlock> codec() { return CODEC; }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> b) {
        b.add(FACING, OCCUPIED);
    }

    /** Its door looks at whoever puts it down. */
    @Override
    public BlockState getStateForPlacement(BlockPlaceContext ctx) {
        return defaultBlockState().setValue(FACING, ctx.getHorizontalDirection().getOpposite());
    }

    @Override
    public void setPlacedBy(Level level, BlockPos pos, BlockState state, LivingEntity placer, ItemStack stack) {
        super.setPlacedBy(level, pos, state, placer, stack);
        if (placer instanceof Player p) withBlockEntityDo(level, pos, be -> be.setOwner(p.getUUID()));
    }

    /** A knock on the door: whoever is in comes out, and stays out for a minute. */
    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (!state.getValue(OCCUPIED)) return InteractionResult.PASS;
        if (level.isClientSide) return InteractionResult.SUCCESS;
        CubbyBlockEntity be = getBlockEntity(level, pos);
        if (be != null && !be.knock()) player.displayClientMessage(Component.translatable("create_coglings.cubby.nobody"), true);
        return InteractionResult.CONSUME;
    }

    @Override
    protected void onRemove(BlockState state, Level level, BlockPos pos, BlockState now, boolean moved) {
        if (!state.is(now.getBlock())) withBlockEntityDo(level, pos, CubbyBlockEntity::turnOut);
        super.onRemove(state, level, pos, now, moved);
    }

    @Override public Class<CubbyBlockEntity> getBlockEntityClass() { return CubbyBlockEntity.class; }
    @Override public BlockEntityType<? extends CubbyBlockEntity> getBlockEntityType() { return ModRegistry.CUBBY_BE.get(); }
}
