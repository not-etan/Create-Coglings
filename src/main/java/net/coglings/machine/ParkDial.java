package net.coglings.machine;

import dev.letitwalk.content.AllayVesselBlockEntity;
import dev.letitwalk.content.WalkerCoreBlockEntity;
import dev.letitwalk.content.WalkerCores;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.common.util.FakePlayer;

/**
 * The Walker Core and the Connector of the mod Let It Walk: parked or ready to walk. Only on a walker that already stands on its legs;
 * a plain click would also put one together. Only {@link Dials} may name this class.
 */
final class ParkDial implements Dial {
    @Nullable
    private static WalkerCoreBlockEntity walker(Level level, BlockPos pos) {
        WalkerCoreBlockEntity core = WalkerCoreBlockEntity.at(level, WalkerCores.brain(level, pos));
        return core != null && core.isAssembled() ? core : null;
    }

    @Override
    public boolean handles(Level level, BlockPos pos, BlockState state, @Nullable BlockEntity be) {
        return WalkerCoreBlockEntity.of(be) != null && !(be instanceof AllayVesselBlockEntity); // a click on a vessel can let its Allay out
    }

    @Override
    @Nullable
    public Setting read(Level level, BlockPos pos, Direction side) {
        WalkerCoreBlockEntity core = walker(level, pos);
        return core == null ? null : Setting.of(core.parked);
    }

    @Override
    public boolean write(ServerLevel level, BlockPos pos, Direction side, Setting s, FakePlayer hands) {
        if (read(level, pos, side) == null || isAt(level, pos, side, s) || !Touch.allowed(level, pos, side, hands)) return false;
        WalkerCores.useEmpty(level, pos, hands);
        return isAt(level, pos, side, s);
    }

    @Override public boolean slides(Level level, BlockPos pos, Direction side, Setting s) { return false; }

    @Override
    public Component describe(Setting s) {
        return s.on() ? Component.translatableWithFallback("create_coglings.setting.parked", "Parked") : Component.translatableWithFallback("create_coglings.setting.standing", "Ready to walk");
    }
}
