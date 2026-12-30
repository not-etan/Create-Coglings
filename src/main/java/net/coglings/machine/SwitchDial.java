package net.coglings.machine;

import com.simibubi.create.content.decoration.slidingDoor.SlidingDoorBlock;
import com.simibubi.create.content.redstone.diodes.ToggleLatchBlock;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.FenceGateBlock;
import net.minecraft.world.level.block.LeverBlock;
import net.minecraft.world.level.block.TrapDoorBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.neoforged.neoforge.common.util.FakePlayer;
import javax.annotation.Nullable;

/** Everything with two positions that a hand can flip: levers and Create's latches (on, off), doors, trapdoors and gates (open, closed). */
class SwitchDial implements Dial {
    @Nullable
    private static BooleanProperty switchOf(BlockState s) {
        Block b = s.getBlock();
        BooleanProperty p = b instanceof LeverBlock ? LeverBlock.POWERED : b instanceof ToggleLatchBlock ? ToggleLatchBlock.POWERING : isDoor(s) ? DoorBlock.OPEN : null;
        return p != null && s.hasProperty(p) ? p : null;
    }

    /** Leaves out what only redstone opens. Create's sliding doors open by hand whatever they are made of. */
    private static boolean isDoor(BlockState s) {
        Block b = s.getBlock();
        if (b instanceof DoorBlock d) return d instanceof SlidingDoorBlock || d.type().canOpenByHand();
        return b instanceof FenceGateBlock || b instanceof TrapDoorBlock && !s.is(Blocks.IRON_TRAPDOOR);
    }

    @Override
    public boolean handles(Level level, BlockPos pos, BlockState state, @Nullable BlockEntity be) { return switchOf(state) != null; }

    @Override public boolean slides(Level level, BlockPos pos, Direction side, Setting s) { return false; }
    @Override public Setting opposite(Setting s) { return Setting.of(!s.on()); }

    @Override
    public Setting read(Level level, BlockPos pos, Direction side) {
        BlockState s = level.getBlockState(pos);
        BooleanProperty p = switchOf(s);
        return p == null ? null : Setting.of(s.getValue(p));
    }

    @Override
    public boolean write(ServerLevel level, BlockPos pos, Direction side, Setting s, FakePlayer hands) {
        BlockState state = level.getBlockState(pos);
        BooleanProperty p = switchOf(state);
        if (p == null || state.getValue(p) == s.on() || !Touch.allowed(level, pos, side, hands)) return false;
        // straight to the lever: a click on the side of a Linked Lever (Create: Connected) would open its link instead
        if (state.getBlock() instanceof LeverBlock lever) lever.pull(state, level, pos, null);
        else Touch.click(level, pos, side, hands); // a Powered Latch refuses while exactly one of its inputs is on
        BlockState now = level.getBlockState(pos);
        return now.hasProperty(p) && now.getValue(p) == s.on();
    }

    @Override
    public boolean isAt(Level level, BlockPos pos, Direction side, Setting s) {
        Setting now = read(level, pos, side);
        return now != null && now.on() == s.on();
    }


    @Override public Component describe(Setting s) { return onOff(s.on()); }

    @Override
    public Component describe(Level level, BlockPos pos, Direction side, Setting s) {
        if (!isDoor(level.getBlockState(pos))) return onOff(s.on());
        return s.on() ? Component.translatableWithFallback("create_coglings.setting.open", "Open") : Component.translatableWithFallback("create_coglings.setting.closed", "Closed");
    }

    static Component onOff(boolean on) {
        return on ? Component.translatableWithFallback("create_coglings.setting.on", "On") : Component.translatableWithFallback("create_coglings.setting.off", "Off");
    }
}
