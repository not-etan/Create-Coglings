package net.coglings.machine;

import java.lang.reflect.Method;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.neoforged.neoforge.common.util.FakePlayer;

/**
 * Levers with several notches from other mods, known by their methods instead of their names: those modelled on Create's Analog Lever
 * (Design n' Decor's stepped lever and breaker switch) have changeState and getState, the one of Let It Walk has setPower.
 */
class OtherLeverDial implements Dial {
    private record Notches(Method change, Method get) {}
    private static final ConcurrentHashMap<Class<?>, Optional<Notches>> STEPPED = new ConcurrentHashMap<>();
    private static final ConcurrentHashMap<Class<?>, Optional<Method>> POWERED = new ConcurrentHashMap<>();

    @Nullable
    private static Notches notches(@Nullable BlockEntity be) {
        return be == null ? null : STEPPED.computeIfAbsent(be.getClass(), k -> {
            try {
                Method get = k.getMethod("getState");
                return get.getReturnType() == int.class && k.getSimpleName().matches(".*(Lever|Switch).*") ? Optional.of(new Notches(k.getMethod("changeState", boolean.class), get)) : Optional.empty();
            } catch (ReflectiveOperationException | LinkageError e) {
                return Optional.empty();
            }
        }).orElse(null);
    }

    @Nullable
    private static Method power(BlockState state) {
        return !state.hasProperty(BlockStateProperties.POWER) ? null : POWERED.computeIfAbsent(state.getBlock().getClass(), k -> {
            try {
                return Optional.of(k.getMethod("setPower", BlockState.class, Level.class, BlockPos.class, int.class, Player.class));
            } catch (ReflectiveOperationException | LinkageError e) {
                return Optional.empty();
            }
        }).orElse(null);
    }

    @Override
    public boolean handles(Level level, BlockPos pos, BlockState state, @Nullable BlockEntity be) { return power(state) != null || notches(be) != null; }

    @Override public int notch() { return 2; }

    @Override
    @Nullable
    public Setting read(Level level, BlockPos pos, Direction side) {
        BlockState state = level.getBlockState(pos);
        if (power(state) != null) return Setting.of(state.getValue(BlockStateProperties.POWER));
        BlockEntity be = level.getBlockEntity(pos);
        Notches n = notches(be);
        try {
            return n == null ? null : Setting.of((int) n.get.invoke(be));
        } catch (ReflectiveOperationException e) {
            return null;
        }
    }

    @Override
    public boolean write(ServerLevel level, BlockPos pos, Direction side, Setting s, FakePlayer hands) {
        Setting now = read(level, pos, side);
        if (now == null || now.equals(s) || !Touch.allowed(level, pos, side, hands)) return false;
        BlockState state = level.getBlockState(pos);
        Block block = state.getBlock();
        Method power = power(state);
        try {
            if (power != null) power.invoke(block, state, level, pos, Math.clamp(s.value(), 0, 15), hands);
            else {
                BlockEntity be = level.getBlockEntity(pos);
                Notches n = notches(be);
                // asking for permission may already have moved it: Create lets some levers act inside that very event
                for (int i = 0, v = (int) n.get.invoke(be); i < 15 && v != s.value(); i++) {
                    n.change.invoke(be, v > s.value());
                    int next = (int) n.get.invoke(be);
                    if (next == v) break; // the last notch
                    v = next;
                }
                be.setChanged();
            }
        } catch (ReflectiveOperationException e) {
            return false;
        }
        return !now.equals(read(level, pos, side));
    }
}
