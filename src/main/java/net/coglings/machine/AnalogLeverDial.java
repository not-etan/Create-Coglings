package net.coglings.machine;

import com.simibubi.create.content.redstone.analogLever.AnalogLeverBlockEntity;
import com.simibubi.create.foundation.utility.CreateLang;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.common.util.FakePlayer;
import javax.annotation.Nullable;

/** Create's Analog Lever. It has no setter, only one notch up or down. Its neighbours hear of the new level 15 ticks after the last notch. */
class AnalogLeverDial implements Dial {
    @Override
    public boolean handles(Level level, BlockPos pos, BlockState state, @Nullable BlockEntity be) { return be instanceof AnalogLeverBlockEntity; }
    @Override public int notch() { return 2; }

    @Override
    public Setting read(Level level, BlockPos pos, Direction side) { return level.getBlockEntity(pos) instanceof AnalogLeverBlockEntity be ? Setting.of(be.getState()) : null; }

    @Override
    public boolean write(ServerLevel level, BlockPos pos, Direction side, Setting s, FakePlayer hands) {
        int n = Math.clamp(s.value(), 0, 15);
        if (!(level.getBlockEntity(pos) instanceof AnalogLeverBlockEntity be) || be.getState() == n || !Touch.allowed(level, pos, side, hands)) return false;
        for (int i = 0; i < 15 && be.getState() != n; i++) be.changeState(be.getState() > n);
        be.setChanged(); // Create only sends it to the clients
        level.playSound(null, pos, SoundEvents.LEVER_CLICK, SoundSource.BLOCKS, 0.2F, 0.25F + (n + 5) / 15F * 0.5F);
        return true;
    }

    @Override
    public boolean isAt(Level level, BlockPos pos, Direction side, Setting s) { return Setting.of(Math.clamp(s.value(), 0, 15)).equals(read(level, pos, side)); }

    @Override public Component describe(Setting s) { return strength(s); }

    /** The words of the goggles: "Analog Strength: 9/15". */
    static Component strength(Setting s) { return CreateLang.translateDirect("tooltip.analogStrength", s.value()); }
}
