package net.coglings.machine;

import java.util.*;
import javax.annotation.Nullable;
import net.coglings.entity.job.OperateJob;
import net.minecraft.core.*;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.*;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.*;
import net.neoforged.neoforge.common.util.FakePlayer;

/**
 * Any block that a click moves from one block state to the next. Which property is meant comes from the data map, or from the player's own last click on this very block:
 * "set the machine as you want it, then mark it" already is how every other machine is taught. Goes last in the list of dials.
 * Setting: box 0, line = 1 + hash of the property's name mod 255 (stable across versions, and 0 stays free for the dials there are), value = number, 0/1, or place in the list of values.
 */
final class StateDial implements Dial {
    /** Never what a click is about: how the block sits, what it is connected to, how much is in it. */
    static final Set<String> IGNORED = Set.of("waterlogged", "facing", "horizontal_facing", "axis", "rotation", "face", "half", "hinge", "shape", "type", "part", "attachment", "orientation",
        "north", "south", "east", "west", "up", "down", "age", "bites", "servings", "level", "layers", "stage", "distance", "persistent", "moisture", "candles", "eggs", "hatch", "honey_level", "occupied", "has_book", "has_record", "has_be", "visible", "being_viewed", "fill");
    static final int LONGEST = 32;

    // ------------------------------------------------------------------ what the player did last
    private record Touched(ServerLevel level, BlockPos pos, BlockState before, long when) {}
    private record Learned(BlockPos pos, String property, BlockState state, long when) {}
    private static final Map<UUID, Touched> TOUCHED = new HashMap<>();
    private static final Map<UUID, Learned> LEARNED = new HashMap<>();
    static final int REMEMBER = 20 * 60 * 10;

    /** From RightClickBlock (highest priority, server side, real players only), before anything happens. */
    public static void before(ServerPlayer p, BlockPos pos) { TOUCHED.put(p.getUUID(), new Touched(p.serverLevel(), pos.immutable(), p.serverLevel().getBlockState(pos), p.serverLevel().getGameTime())); }

    /** From the end of the player's tick. */
    public static void after(ServerPlayer p) {
        Touched t = TOUCHED.remove(p.getUUID());
        if (t == null || t.level != p.serverLevel() || p.containerMenu != p.inventoryMenu) return; // a chest that opens is no switch
        BlockState now = p.serverLevel().getBlockState(t.pos);
        String changed = changed(t.before, now);
        if (changed != null) LEARNED.put(p.getUUID(), new Learned(t.pos, changed, now, t.when));
    }

    public static void forget(UUID p) { TOUCHED.remove(p); LEARNED.remove(p); }

    /** The one property that differs, or null when it is another block, nothing, or more than one. */
    @Nullable
    static String changed(BlockState a, BlockState b) {
        if (a.getBlock() != b.getBlock()) return null;
        String one = null;
        for (Property<?> p : a.getProperties()) if (!IGNORED.contains(p.getName()) && !a.getValue(p).equals(b.getValue(p))) { if (one != null) return null; one = p.getName(); }
        return one;
    }

    // ------------------------------------------------------------------ properties as numbers
    static int line(String name) { return 1 + Math.floorMod(name.hashCode(), 255); }

    @Nullable
    static Property<?> property(BlockState s, int line) {
        Property<?> found = null;
        for (Property<?> p : s.getProperties()) if (line(p.getName()) == line) { if (found != null) return null; found = p; }
        return found;
    }

    static <T extends Comparable<T>> int value(BlockState s, Property<T> p) {
        T v = s.getValue(p);
        if (v instanceof Integer i) return i;
        if (v instanceof Boolean b) return b ? 1 : 0;
        return new ArrayList<>(p.getPossibleValues()).indexOf(v);
    }

    static <T extends Comparable<T>> String word(Property<T> p, int value) {
        for (T v : p.getPossibleValues()) if ((v instanceof Integer i ? i : v instanceof Boolean b ? b ? 1 : 0 : new ArrayList<>(p.getPossibleValues()).indexOf(v)) == value) return p.getName(v);
        return Integer.toString(value);
    }

    @Nullable static StateControl control(BlockState s) { return s.getBlockHolder().getData(StateControl.TYPE); }

    // ------------------------------------------------------------------ Dial
    @Override
    public boolean handles(Level level, BlockPos pos, BlockState state, @Nullable BlockEntity be) {
        StateControl c = control(state);
        return !state.isAir() && !state.getProperties().isEmpty() && !state.is(OperateJob.IGNORED) && (c != null ? c.control() : !(state.getBlock() instanceof net.minecraft.world.level.block.ButtonBlock)); // what springs back by itself stays a press; others of that kind are named in the data map
    }

    /** Without a player only the data map can tell what is meant. */
    @Override
    public Setting read(Level level, BlockPos pos, Direction side) {
        BlockState s = level.getBlockState(pos);
        StateControl c = control(s);
        return c == null || c.property().isEmpty() ? null : of(s, c.property().get());
    }

    @Override
    public Setting show(Level level, BlockPos pos, Direction side, Player player) {
        Setting known = read(level, pos, side);
        if (known != null) return known;
        Learned l = LEARNED.get(player.getUUID());
        if (l == null || !l.pos.equals(pos) || level.getGameTime() - l.when > REMEMBER) return null;
        Setting now = of(level.getBlockState(pos), l.property);
        return now != null && now.equals(of(l.state, l.property)) ? now : null; // what has sprung back since is a button, not a switch
    }

    @Override
    public Setting read(Level level, BlockPos pos, Direction side, Setting like) {
        BlockState s = level.getBlockState(pos);
        Property<?> p = property(s, like.line());
        return p == null ? null : like.withValue(value(s, p));
    }

    @Nullable
    private static Setting of(BlockState s, String name) {
        Property<?> p = property(s, line(name));
        return p == null || !p.getName().equals(name) ? null : Setting.inBox(0, line(name), value(s, p));
    }

    @Override public boolean isAt(Level level, BlockPos pos, Direction side, Setting s) { return s.equals(read(level, pos, side, s)); }

    /** Clicks until it is there. Gives up at the first click that does something else, does nothing, or comes back to a value seen before. */
    @Override
    public boolean write(ServerLevel level, BlockPos pos, Direction side, Setting s, FakePlayer hands) { return tell(level, pos, side, s, hands) == Result.THERE; }

    private enum Result { THERE, WAS_THERE, NO_SUCH, REFUSED, DEAD, ELSE, ROUND, HANDED }

    private Result tell(ServerLevel level, BlockPos pos, Direction side, Setting s, FakePlayer hands) {
        BlockState now = level.getBlockState(pos);
        Property<?> p = property(now, s.line());
        StateControl c = control(now);
        if (p == null || c != null && (!c.control() || !c.values().isEmpty() && !c.values().contains(word(p, s.value())))) return Result.NO_SUCH;
        if (value(now, p) == s.value()) return Result.WAS_THERE;
        if (c != null && c.side().isPresent()) side = c.side().get();
        if (!Touch.allowed(level, pos, side, hands)) return Result.REFUSED;
        Set<Integer> seen = new HashSet<>(List.of(value(now, p)));
        for (int i = 0; i < LONGEST; i++) {
            Touch.click(level, pos, side, hands, c != null && c.sneak());
            BlockState next = level.getBlockState(pos);
            if (next == now) return Result.DEAD;
            if (next.getBlock() != now.getBlock() || value(next, p) == value(now, p)) return Result.ELSE; // what else moves with it doesn't matter: some lamps switch two things at once
            if (!hands.getInventory().isEmpty()) return Result.HANDED;
            now = next;
            if (value(now, p) == s.value()) return Result.THERE;
            if (!seen.add(value(now, p))) return Result.ROUND;
        }
        return Result.ROUND;
    }

    @Override public boolean slides(Level level, BlockPos pos, Direction side, Setting s) { return false; }

    @Override
    public Component describe(Level level, BlockPos pos, Direction side, Setting s) {
        Property<?> p = property(level.getBlockState(pos), s.line());
        return p == null ? describe(s) : Component.literal(p.getName().replace('_', ' ') + ": " + word(p, s.value()));
    }
}
