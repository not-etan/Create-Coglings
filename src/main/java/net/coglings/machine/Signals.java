package net.coglings.machine;

import com.simibubi.create.content.redstone.link.RedstoneLinkBlock;
import com.simibubi.create.content.redstone.nixieTube.NixieTubeBlockEntity;
import javax.annotation.Nullable;
import net.coglings.Coglings;
import net.coglings.api.CoglingGauge;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.tags.TagKey;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.RandomizableContainerBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;

/** What a lookout sees: the redstone signal a block gives, what a comparator would read from it, or the signal that reaches it. */
public final class Signals {
    /** Blocks that call themselves a signal source only while they are on. */
    private static final TagKey<Block> RECEIVERS = TagKey.create(Registries.BLOCK, Coglings.id("remote_receivers"));

    private Signals() {}

    /** What a mod offers for its own block, on whatever side. */
    @Nullable
    private static CoglingGauge gauge(Level level, BlockPos pos) {
        try {
            for (Direction d : Direction.values()) if (level.getCapability(CoglingGauge.BLOCK, pos, d) instanceof CoglingGauge g) return g;
        } catch (RuntimeException | LinkageError e) { // the mod behind it has changed, or didn't expect the question
        }
        return null;
    }

    /** Whether there is anything to watch. */
    public static boolean gives(Level level, BlockPos pos, BlockState state) {
        return gauge(level, pos) != null || DeepSeasDials.isGauge(level, pos) || state.isSignalSource() || state.hasAnalogOutputSignal() || state.is(RECEIVERS) || state.hasProperty(BlockStateProperties.POWERED) || state.hasProperty(BlockStateProperties.LIT)
            || state.hasProperty(BlockStateProperties.POWER) || level.getBlockEntity(pos) instanceof NixieTubeBlockEntity;
    }

    /** 0 to 15. The side is the one that was clicked: some sensors tell something else on each side. */
    public static int read(Level level, BlockPos pos, Direction side) {
        BlockState state = level.getBlockState(pos);
        CoglingGauge own = gauge(level, pos);
        if (own != null) try {
            return Math.clamp(own.read(), 0, 15);
        } catch (RuntimeException | LinkageError e) {
            return 0;
        }
        int gauge = DeepSeasDials.sight(level, pos);
        if (gauge != DeepSeasDials.NONE) return gauge;
        if (state.hasProperty(BlockStateProperties.POWER)) return state.getValue(BlockStateProperties.POWER); // dust, daylight sensors, targets
        if (level.getBlockEntity(pos) instanceof NixieTubeBlockEntity tube) return Math.clamp(tube.getRedstoneStrength(), 0, 15);
        boolean link = state.is(RECEIVERS) && !(state.getBlock() instanceof RedstoneLinkBlock && !state.getValue(RedstoneLinkBlock.RECEIVER));
        if (state.isSignalSource() && isSided(state, side)) return state.getSignal(level, pos, side.getOpposite());
        int s = 0;
        if (state.isSignalSource() || link) for (Direction d : Direction.values()) s = Math.max(s, state.getSignal(level, pos, d));
        // looking into a chest that nobody has opened yet would roll its treasure
        if (s == 0 && state.hasAnalogOutputSignal() && !(level.getBlockEntity(pos) instanceof RandomizableContainerBlockEntity c && c.getLootTable() != null)) s = state.getAnalogOutputSignal(level, pos);
        if (s == 0 && !link && !state.isSignalSource() && !state.hasAnalogOutputSignal()) {
            s = level.getBestNeighborSignal(pos);
            if (s == 0 && state.hasProperty(BlockStateProperties.LIT) && state.getValue(BlockStateProperties.LIT)) s = 15;
        }
        return Math.clamp(s, 0, 15);
    }

    /** Create: Simulated's sensors for speed, tilt and direction. Where such a side says nothing, the strongest one counts. */
    private static boolean isSided(BlockState state, Direction side) {
        String id = BuiltInRegistries.BLOCK.getKey(state.getBlock()).toString();
        return switch (id) {
            case "simulated:gimbal_sensor" -> side.getAxis().isHorizontal();
            case "simulated:velocity_sensor" -> side.getAxis() == axis(state);
            case "simulated:navigation_table" -> side.getAxis() != axis(state);
            default -> false;
        };
    }

    private static Direction.Axis axis(BlockState s) {
        if (s.hasProperty(BlockStateProperties.FACING)) return s.getValue(BlockStateProperties.FACING).getAxis();
        if (s.hasProperty(BlockStateProperties.HORIZONTAL_FACING)) return s.getValue(BlockStateProperties.HORIZONTAL_FACING).getAxis();
        return s.hasProperty(BlockStateProperties.AXIS) ? s.getValue(BlockStateProperties.AXIS) : null;
    }
}
