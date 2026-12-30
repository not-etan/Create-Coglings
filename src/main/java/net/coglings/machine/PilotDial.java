package net.coglings.machine;

import dev.letitwalk.content.PilotControlsBlockEntity;
import dev.letitwalk.content.WalkerCoreBlockEntity;
import dev.letitwalk.network.WalkerControlPayload;
import dev.letitwalk.walker.WalkerTracker;
import dev.ryanhcode.sable.Sable;
import dev.ryanhcode.sable.sublevel.SubLevel;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.common.util.FakePlayer;

/**
 * Pilot Controls of the mod Let It Walk: which way the walker goes on by itself, and in which gear. This is the walk key that the mod itself
 * keeps down when a pilot leaves the controls, so a player teaches it by walking off and leaving. Height, jumps and jets need a player.
 * Only {@link Dials} may name this class.
 */
final class PilotDial implements Dial {
    /** The bits of the mod's key number: forward, back, left, right, then three bits of gear, then sideways. */
    private static final int AHEAD = 1, BACK = 2, LEFT = 4, RIGHT = 8, WALK = 15, GEAR = 7 << 8, CRAB = 1 << 18, KEEP = 1 << 19;
    /** How long the mod holds on to what a pilot last sent. */
    private static final int FRESH = 10;

    /** The same walker that the controls would find for a player. */
    @Nullable
    private static WalkerCoreBlockEntity walker(Level level, BlockPos pos) {
        if (!(level instanceof ServerLevel l) || !(l.getBlockEntity(pos) instanceof PilotControlsBlockEntity pilot)) return null;
        WalkerCoreBlockEntity core;
        if (pilot.linkedWalker != null) core = WalkerCoreBlockEntity.linked(l.getServer(), pilot.linkedWalker);
        else {
            SubLevel hull = Sable.HELPER.getContaining(level, pos);
            BlockPos at = hull == null ? null : WalkerTracker.coreOf(hull);
            core = at == null ? null : WalkerCoreBlockEntity.at(level, at);
        }
        return core != null && core.isAssembled() ? core : null;
    }

    /** A gear alone moves nothing. */
    private static int plain(int keys) { return (keys & WALK) == 0 ? 0 : keys & (WALK | GEAR | CRAB); }

    @Override
    public boolean handles(Level level, BlockPos pos, BlockState state, @Nullable BlockEntity be) { return be instanceof PilotControlsBlockEntity; }

    @Override
    @Nullable
    public Setting read(Level level, BlockPos pos, Direction side) {
        WalkerCoreBlockEntity core = walker(level, pos);
        return core == null ? null : Setting.of(plain(core.latchedInput));
    }

    @Override
    public boolean write(ServerLevel level, BlockPos pos, Direction side, Setting s, FakePlayer hands) {
        if (read(level, pos, side) == null || isAt(level, pos, side, s) || !Touch.allowed(level, pos, side, hands)) return false;
        WalkerControlPayload.apply(new WalkerControlPayload(pos, plain(s.value()) | KEEP, (byte) 0, (byte) 0, 0, (byte) 0, WalkerControlPayload.BLOCK, ""), hands);
        return isAt(level, pos, side, s);
    }

    /** A pilot stands at the controls, or a signal at the Connector steers. What a player leaves behind has the KEEP bit and doesn't count. */
    @Override
    public boolean isHeld(Level level, BlockPos pos) {
        WalkerCoreBlockEntity core = walker(level, pos);
        return core != null && (core.input & KEEP) == 0 && level.getGameTime() - core.lastInputTime <= FRESH;
    }

    @Override public boolean slides(Level level, BlockPos pos, Direction side, Setting s) { return false; }
    @Override public Setting opposite(Setting s) { return s.withValue(0); }
    /** In the higher of the two gears. */
    @Override public Setting both(Setting a, Setting b) { return a.withValue((a.value() | b.value()) & ~GEAR | Math.max(a.value() & GEAR, b.value() & GEAR)); }

    @Override
    public Component describe(Setting s) {
        int k = plain(s.value());
        if (k == 0) return word("stopped", "Stopped");
        MutableComponent c = Component.empty();
        boolean crab = (k & CRAB) != 0;
        if ((k & AHEAD) != 0) add(c, word("ahead", "Ahead"));
        if ((k & BACK) != 0) add(c, word("back", "Back"));
        if ((k & LEFT) != 0) add(c, crab ? word("sidestep_left", "Sidestep left") : word("left", "Left"));
        if ((k & RIGHT) != 0) add(c, crab ? word("sidestep_right", "Sidestep right") : word("right", "Right"));
        return add(c, Component.translatableWithFallback("create_coglings.setting.walk.gear", "Gear %s", ((k & GEAR) >> 8) + 1));
    }

    private static MutableComponent word(String key, String english) { return Component.translatableWithFallback("create_coglings.setting.walk." + key, english); }

    private static MutableComponent add(MutableComponent c, Component next) { return (c.getSiblings().isEmpty() ? c : c.append(", ")).append(next); }
}
