package net.coglings.machine;

import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.minecraft.world.phys.Vec3;
import javax.annotation.Nullable;

/**
 * One kind of machine that can be put at a remembered setting. Positions are block positions (on a ship: in its plot).
 * Everything that changes a machine, and isAt, belongs on the server thread. Find the right one with {@link Dials}.
 */
public interface Dial {
    boolean handles(Level level, BlockPos pos, BlockState state, @Nullable BlockEntity be);

    /** Where the machine is set to now; the side tells which of several value boxes is meant. Null when there is nothing to read. */
    @Nullable Setting read(Level level, BlockPos pos, Direction side);

    /** Where it is set to, for machines with several controls: the one that this setting is about. */
    @Nullable default Setting read(Level level, BlockPos pos, Direction side, Setting like) { return read(level, pos, side); }

    /** What a player who clicks on it is pointing at. */
    @Nullable default Setting show(Level level, BlockPos pos, Direction side, Player player) { return read(level, pos, side); }

    /**
     * Sets the machine, with the usual sound and update. True only if something moved, so only then the work costs tension.
     * False: it was there already, it is busy, a player holds it, or the player behind the hands may not touch it.
     */
    boolean write(ServerLevel level, BlockPos pos, Direction side, Setting s, FakePlayer hands);

    /** True when there is nothing left to do. Also true when the machine is as near to the setting as it can get. */
    default boolean isAt(Level level, BlockPos pos, Direction side, Setting s) { return s.equals(read(level, pos, side)); }

    /** An action rather than a state (a valve handle's turn): do it once each time it is asked for. isAt is always false. */
    default boolean isTurn() { return false; }

    /** Still moving, so a write now would be refused or would wait. */
    default boolean isBusy(Level level, BlockPos pos) { return false; }

    /** The setting in words. This one needs no block, so it works for ships that are not loaded. */
    default Component describe(Setting s) { return Component.literal(Integer.toString(s.value())); }

    /** The setting in the machine's own words. Ask on the server while marking and keep the answer: it still translates on each client. */
    default Component describe(Level level, BlockPos pos, Direction side, Setting s) { return describe(s); }

    /** What is being set: the block's name, or the title of its value box. */
    default Component name(Level level, BlockPos pos, Direction side, Setting s) { return level.getBlockState(pos).getBlock().getName(); }

    /** Someone has it in their hands. */
    default boolean isHeld(Level level, BlockPos pos) { return false; }

    /** False for things that are one or the other, with nothing in between: levers, doors, named choices. */
    default boolean slides(Level level, BlockPos pos, Direction side, Setting s) { return true; }

    /** Client only: where a left and a right hand hold on while it turns, in block coordinates. Null for things that are not turned by hand. */
    @Nullable default Vec3[] grips(Level level, BlockPos pos, float partialTick) { return null; }

    /** For things that only stay as they are while someone holds them: without a second setting, "off" means letting go. */
    @Nullable default Setting released(Setting s) { return null; }

    /** What undoes this setting, if that goes without saying: a lever put back, keys let go. */
    @Nullable default Setting opposite(Setting s) { return released(s); }

    /** Both at the same time, for controls with several keys. Null for everything that can only be at one setting. */
    @Nullable default Setting both(Setting a, Setting b) { return null; }

    /** For a helm that steers a whole ship by itself: its settings for ahead, stop, left, straight and right, in this order (see {@link net.coglings.route.Order}). Null for everything else. */
    @Nullable default List<Setting> helm(Level level, BlockPos pos) { return null; }

    /** Steers by a rudder, which does nothing on a ship that lies still. */
    default boolean isRudder() { return false; }

    /** The same keys, but going backwards. */
    default Setting astern(Setting s) { return s; }

    /** What a control at rest is better set to while its ship lies at a stop, for engines that burn fuel for nothing. */
    @Nullable default Setting ashore(Setting rest) { return rest; }

    /** Out of fuel. */
    default boolean isSpent(Level level, BlockPos pos) { return false; }

    /** Ticks between two notches, for levers that are moved one notch at a time; 0 for everything that is set at once. */
    default int notch() { return 0; }
}
