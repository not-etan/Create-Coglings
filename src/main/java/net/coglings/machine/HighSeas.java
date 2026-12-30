package net.coglings.machine;

import com.maxenonyme.highseas.block.BoatEngineBlock;
import com.maxenonyme.highseas.block.entity.BoatEngineBlockEntity;
import com.maxenonyme.highseas.helm.HelmClient;
import com.maxenonyme.highseas.helm.HelmInput;
import com.maxenonyme.highseas.helm.HelmSeatEntity;
import com.maxenonyme.highseas.helm.HelmServer;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Supplier;
import javax.annotation.Nullable;
import net.coglings.Coglings;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Container;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.common.util.FakePlayer;

/**
 * High Seas, which comes with Create: Deep Seas: the Boat Engine and its tiller. The mod asks each engine every tick which keys its player has sent, and lets go of anyone who isn't one.
 * So a Cogling doesn't sit down as a driver: its keys are added to that answer (BoatEngineBlockEntityMixin) as long as it holds them and nobody sits there.
 */
public final class HighSeas {
    private static final boolean LOADED = ModList.get().isLoaded("create_high_seas");
    private static boolean broken;
    /** Set by the engines themselves, with the first question they ask: without it, holding the tiller would do nothing. */
    private static volatile boolean asks;

    private HighSeas() {}

    static List<Dial> all() { return List.of(new Engine()); }

    private static <T> T ask(Supplier<T> question, T otherwise) {
        if (!LOADED || broken) return otherwise;
        try {
            return question.get();
        } catch (LinkageError e) {
            broken = true;
            Coglings.LOG.warn("This version of High Seas is not known, Coglings can't use its boat engines", e);
            return otherwise;
        }
    }

    /** The engine whose tiller this player has in hand, or null. */
    @Nullable public static BlockPos tillerOf(Player p) { return p.getVehicle() == null ? null : ask(() -> Tiller.of(p), null); }

    /** The slot for fuel. The engine offers it to nobody but its own window. */
    @Nullable public static Container fuelSlot(Level level, BlockPos pos) { return ask(() -> Tiller.fuel(level.getBlockEntity(pos)), null); }

    /** Asked by the engine's own tick: whether a Cogling holds this key down. */
    public static boolean isDown(BlockEntity engine, int key) {
        asks = true;
        return engine.getLevel() instanceof ServerLevel l && (HeldKeys.at(l, engine.getBlockPos()) & key) != 0;
    }

    // ------------------------------------------------------------------------------------------------ how a player shows it

    private record Shown(BlockPos engine, int keys, long pressed, long seen) {}
    /** What each player last held at a tiller. They let go to click with the card, and the mod reports that before they are on their feet. */
    private static final Map<UUID, Shown> SHOWN = new HashMap<>();
    private static final int LETS_GO = 10, REMEMBERED = 1200;

    static void watch(ServerPlayer p) {
        BlockPos at = p instanceof FakePlayer ? null : tillerOf(p);
        if (at == null) return;
        long now = p.level().getGameTime();
        int keys = ask(() -> (int) HelmServer.maskFor(p.getUUID(), now), 0);
        Shown was = SHOWN.get(p.getUUID());
        if (keys == 0 && was != null && was.keys != 0 && was.engine.equals(at) && now - was.pressed <= LETS_GO) SHOWN.put(p.getUUID(), new Shown(at, was.keys, was.pressed, now));
        else SHOWN.put(p.getUUID(), new Shown(at, keys, now, now));
    }

    static void forget(UUID player) { SHOWN.remove(player); }

    private static int shown(BlockPos engine, Player p, long now) {
        if (engine.equals(tillerOf(p))) return ask(() -> (int) HelmServer.maskFor(p.getUUID(), now), 0);
        Shown s = SHOWN.get(p.getUUID());
        return s != null && s.engine.equals(engine) && now - s.seen <= REMEMBERED && now >= s.seen ? s.keys : 0;
    }

    /** The only one that names the mod's classes, apart from the dial. */
    private static final class Tiller {
        @Nullable static BlockPos of(Player p) { return p.getVehicle() instanceof HelmSeatEntity s ? s.getEnginePos() : null; }
        @Nullable static Container fuel(@Nullable BlockEntity be) { return be instanceof BoatEngineBlockEntity b ? b.getFuelSlot() : null; }
    }

    // ------------------------------------------------------------------------------------------------ the dial

    /** Line = the keys that are held (ahead, back, left, right), or 16 for an engine that is switched off; value = the speed limit, 0 to 15. */
    static final class Engine implements HeldKeys.KeyDial {
        private static final int AHEAD = HelmInput.FORWARD, BACK = HelmInput.BACKWARD, LEFT = HelmInput.LEFT, RIGHT = HelmInput.RIGHT, KEYS = AHEAD | BACK | LEFT | RIGHT, OFF = 16, FULL = 15;
        private static final Setting STOPPED = new Setting(OFF, 0);

        @Nullable private static BoatEngineBlockEntity engine(Level level, BlockPos pos) { return level.getBlockEntity(pos) instanceof BoatEngineBlockEntity be ? be : null; }
        private static boolean isOn(Setting s) { return (s.line() & OFF) == 0; }
        private static int keys(Setting s) { return isOn(s) ? s.line() & (s.value() > 0 ? KEYS : LEFT | RIGHT) : 0; } // at a limit of 0 there is no point in holding it ahead
        private static Setting set(int keys, int limit) { return new Setting(keys & KEYS, Math.clamp(limit, 0, FULL)); }

        @Override public boolean handles(Level level, BlockPos pos, BlockState state, @Nullable BlockEntity be) { return be instanceof BoatEngineBlockEntity; }
        @Override public boolean isHeld(Level level, BlockPos pos) { return engine(level, pos) instanceof BoatEngineBlockEntity be && be.hasDriver(); }
        @Override public boolean slides(Level level, BlockPos pos, Direction side, Setting s) { return isOn(s); }

        @Override
        public Setting read(Level level, BlockPos pos, Direction side) {
            BoatEngineBlockEntity be = engine(level, pos);
            return be == null ? null : be.isEnabled() ? set(HeldKeys.at(level, pos), be.getThrottleCap()) : STOPPED;
        }

        @Override
        public Setting show(Level level, BlockPos pos, Direction side, Player player) {
            BoatEngineBlockEntity be = engine(level, pos);
            return be == null ? null : be.isEnabled() ? set(shown(pos, player, level.getGameTime()), be.getThrottleCap()) : STOPPED;
        }

        @Override
        public boolean isAt(Level level, BlockPos pos, Direction side, Setting s) {
            BoatEngineBlockEntity be = engine(level, pos);
            return be != null && be.isEnabled() == isOn(s) && HeldKeys.at(level, pos) == keys(s) && (!isOn(s) || be.getThrottleCap() == s.value());
        }

        @Override
        public boolean write(ServerLevel level, BlockPos pos, Direction side, Setting s, FakePlayer hands) {
            BoatEngineBlockEntity be = engine(level, pos);
            if (be == null || be.hasDriver() || isAt(level, pos, side, s) || keys(s) != 0 && !asks || !Touch.allowed(level, pos, side, hands)) return false;
            if (be.isEnabled() != isOn(s)) be.toggleEnabled();
            if (isOn(s)) be.setThrottleCap(s.value());
            return HeldKeys.at(level, pos) == keys(s) || HeldKeys.press(level, pos, this, keys(s), hands);
        }

        // the engine asks by itself, every tick
        @Override public void down(ServerLevel level, BlockPos pos, int keys, UUID worker) {}
        @Override public void up(ServerLevel level, BlockPos pos, int keys, UUID worker) {}
        @Override public void change(ServerLevel level, BlockPos pos, int from, int to, UUID worker) {}

        @Nullable @Override public Setting released(Setting s) { return keys(s) == 0 ? null : set(0, s.value()); }
        @Override public Setting opposite(Setting s) { return !isOn(s) ? set(0, FULL) : keys(s) == 0 ? STOPPED : released(s); }

        @Override
        public Setting both(Setting a, Setting b) { return !isOn(a) ? b : !isOn(b) ? a : set(a.line() | b.line(), Math.max(a.value(), b.value())); }

        @Override
        public boolean isRudder() { return true; }

        @Override
        public Setting astern(Setting s) { return isOn(s) && (s.line() & AHEAD) != 0 ? set(s.line() ^ AHEAD | BACK, s.value()) : s; }

        @Override
        public List<Setting> helm(Level level, BlockPos pos) {
            BoatEngineBlockEntity be = engine(level, pos);
            if (be == null) return null;
            int limit = be.getThrottleCap() == 0 ? FULL : be.getThrottleCap();
            return List.of(set(AHEAD, limit), set(0, limit), set(LEFT, limit), set(0, limit), set(RIGHT, limit));
        }

        /** An engine at rest burns as much as one at full speed. */
        @Override public Setting ashore(Setting s) { return keys(s) == 0 ? STOPPED : s; }

        @Override
        public boolean isSpent(Level level, BlockPos pos) { return engine(level, pos) instanceof BoatEngineBlockEntity be && be.isEnabled() && !be.hasFuel() && be.fuel().getBurnTime(null) <= 0; }

        @Override
        public Component describe(Setting s) {
            if (!isOn(s)) return SwitchDial.onOff(false);
            MutableComponent c = Component.empty();
            if ((s.line() & AHEAD) != 0) add(c, "ahead");
            if ((s.line() & BACK) != 0) add(c, "back");
            if ((s.line() & LEFT) != 0) add(c, "left");
            if ((s.line() & RIGHT) != 0) add(c, "right");
            if (c.getSiblings().isEmpty()) c.append(Component.translatable("create_coglings.setting.engine_idle"));
            return c.append(", ").append(Component.translatable("create_coglings.setting.speed_limit", s.value()));
        }

        private static void add(MutableComponent c, String key) { (c.getSiblings().isEmpty() ? c : c.append(" + ")).append(Component.translatable("create_coglings.setting.walk." + key)); }

        /** The end of the tiller, which swings to the side while the boat turns. */
        @Override
        public Vec3[] grips(Level level, BlockPos pos, float pt) {
            BoatEngineBlockEntity be = engine(level, pos);
            if (be == null) return null;
            Direction bow = be.getBlockState().getValue(BoatEngineBlock.FACING), left = bow.getCounterClockWise();
            double a = Swing.of(be) * Math.toRadians(20), ahead = 0.18 + 0.8 * Math.cos(a), aside = 0.8 * Math.sin(a);
            return new Vec3[] {Vec3.atBottomCenterOf(pos).add(bow.getStepX() * ahead + left.getStepX() * aside, 1.5, bow.getStepZ() * ahead + left.getStepZ() * aside)};
        }

        /** Apart, because it only exists on the client. */
        private static final class Swing {
            static float of(BoatEngineBlockEntity be) { return HelmClient.steerFor(be.getBlockPos(), be.getLevel().getGameTime()); }
        }
    }
}
