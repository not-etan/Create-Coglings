package net.coglings.machine;

import com.railwayteam.railways.content.switches.TrackSwitchBlock;
import com.railwayteam.railways.content.switches.TrackSwitchBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.common.util.FakePlayer;
import javax.annotation.Nullable;

/** Steam 'n' Rails' Track Switches: straight, left or right. A switch powered from below is locked for Coglings as for players. */
final class TrackSwitchDial implements Dial {
    private static final TrackSwitchBlock.SwitchState[] STATES = {TrackSwitchBlock.SwitchState.NORMAL, TrackSwitchBlock.SwitchState.REVERSE_LEFT, TrackSwitchBlock.SwitchState.REVERSE_RIGHT};
    private static final String[] NAMES = {"normal", "reverse_left", "reverse_right"}, WORDS = {"Straight", "Left", "Right"};

    @Override public boolean handles(Level level, BlockPos pos, BlockState state, @Nullable BlockEntity be) { return be instanceof TrackSwitchBlockEntity; }

    @Override
    public Setting read(Level level, BlockPos pos, Direction side) {
        if (!(level.getBlockEntity(pos) instanceof TrackSwitchBlockEntity be)) return null;
        for (int i = 0; i < STATES.length; i++) if (be.getState() == STATES[i]) return Setting.of(i);
        return null;
    }

    @Override
    public boolean write(ServerLevel level, BlockPos pos, Direction side, Setting s, FakePlayer hands) {
        if (!(level.getBlockEntity(pos) instanceof TrackSwitchBlockEntity be) || be.isLocked() || be.getSwitch() == null || isAt(level, pos, side, s) || !Touch.allowed(level, pos, side, hands)) return false;
        return be.getSwitch().setSwitchState(STATES[Math.clamp(s.value(), 0, 2)]); // refuses a way that the track doesn't have
    }

    @Override public boolean slides(Level level, BlockPos pos, Direction side, Setting s) { return false; }

    @Override
    public Component describe(Setting s) {
        int i = Math.clamp(s.value(), 0, 2);
        return Component.translatableWithFallback("railways.display_source.switch." + NAMES[i], WORDS[i]);
    }
}
