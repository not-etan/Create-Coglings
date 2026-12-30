package net.coglings.machine;

import com.simibubi.create.content.kinetics.transmission.GearshiftBlock;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.LeverBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.common.util.FakePlayer;
import javax.annotation.Nullable;

/**
 * Clutches and gearshifts (also inverted and encased ones of add-ons) have no handle at all: they copy the redstone around them on every update, so writing their state would not last.
 * Marking one works the lever that touches it. Without a lever there is nothing to do here.
 */
class ClutchDial implements Dial {
    private final SwitchDial lever = new SwitchDial();

    @Nullable
    private static BlockPos leverAt(Level level, BlockPos pos) {
        for (Direction d : Direction.values()) if (level.getBlockState(pos.relative(d)).getBlock() instanceof LeverBlock) return pos.relative(d);
        return null;
    }

    @Override
    public boolean handles(Level level, BlockPos pos, BlockState state, @Nullable BlockEntity be) { return state.getBlock() instanceof GearshiftBlock && leverAt(level, pos) != null; }

    @Override public boolean slides(Level level, BlockPos pos, Direction side, Setting s) { return false; }

    @Override
    public Setting read(Level level, BlockPos pos, Direction side) {
        BlockPos p = leverAt(level, pos);
        return p == null ? null : lever.read(level, p, side);
    }

    @Override
    public boolean write(ServerLevel level, BlockPos pos, Direction side, Setting s, FakePlayer hands) {
        BlockPos p = leverAt(level, pos);
        return p != null && lever.write(level, p, side, s, hands);
    }

    @Override
    public boolean isAt(Level level, BlockPos pos, Direction side, Setting s) {
        BlockPos p = leverAt(level, pos);
        return p != null && lever.isAt(level, p, side, s);
    }

    @Override public Component describe(Setting s) { return SwitchDial.onOff(s.on()); }
}
