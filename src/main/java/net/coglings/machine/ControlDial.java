package net.coglings.machine;

import javax.annotation.Nullable;
import net.coglings.api.CoglingControl;
import net.minecraft.core.*;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.common.util.FakePlayer;

/** Makes a dial of what another mod offers as a capability. First in the list: whoever made the block knows best. */
class ControlDial implements Dial {
    static final int LINE = 0;
    @Nullable private static CoglingControl of(Level level, BlockPos pos, Direction side) { return level.isLoaded(pos) ? level.getCapability(CoglingControl.BLOCK, pos, side) : null; }
    @Override public boolean handles(Level level, BlockPos pos, BlockState state, @Nullable BlockEntity be) { for (Direction d : Direction.values()) if (level.getCapability(CoglingControl.BLOCK, pos, state, be, d) != null) return true; return false; }
    @Override public Setting read(Level level, BlockPos pos, Direction side) { CoglingControl c = of(level, pos, side); return c == null ? null : Setting.of(c.get()); }
    @Override public boolean isHeld(Level level, BlockPos pos) { for (Direction d : Direction.values()) { CoglingControl c = of(level, pos, d); if (c != null && c.isHeld()) return true; } return false; }
    @Override public boolean slides(Level level, BlockPos pos, Direction side, Setting s) { CoglingControl c = of(level, pos, side); return c != null && c.slidesTo() > 0; }
    @Override public Component describe(Level level, BlockPos pos, Direction side, Setting s) { CoglingControl c = of(level, pos, side); return c == null ? describe(s) : c.describe(s.value()); }
    @Override public boolean write(ServerLevel level, BlockPos pos, Direction side, Setting s, FakePlayer hands) {
        CoglingControl c = of(level, pos, side);
        return c != null && !c.isHeld() && c.get() != s.value() && Touch.allowed(level, pos, side, hands) && c.set(s.value(), hands);
    }
}
