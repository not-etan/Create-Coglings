package net.coglings.machine;

import com.maxenonyme.createsubmarine.submarine.block.entity.BallastTankBlockEntity;
import com.maxenonyme.createsubmarine.submarine.block.entity.BarometerBlockEntity;
import com.maxenonyme.createsubmarine.submarine.block.entity.CommandSubBlockEntity;
import com.maxenonyme.createsubmarine.submarine.block.entity.ElectrolyzerBlockEntity;
import com.maxenonyme.createsubmarine.submarine.block.entity.IndustrialAlarmBlockEntity;
import com.maxenonyme.createsubmarine.submarine.block.entity.OxygeneDiffuserBlockEntity;
import com.maxenonyme.createsubmarine.submarine.system.SubmarinePressureSystem;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Supplier;
import javax.annotation.Nullable;
import net.coglings.Coglings;
import net.coglings.ships.Ships;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.common.util.FakePlayer;

/** Create: Deep Seas: the Onboard Computer, the Electrolyzer, what the gauges say, and cracks in the hull. Its classes are only touched when the mod is there. */
public final class DeepSeasDials {
    private static final boolean LOADED = ModList.get().isLoaded("create_submarine");
    public static final int NONE = -1;
    /** Set when the version of the mod turns out to be an unknown one. */
    private static boolean broken;

    private DeepSeasDials() {}

    static List<Dial> all() { return List.of(new Computer(), new Electrolyzer()); }

    /** What the Onboard Computer is told: value = depth in metres, line = speed (0 slow, 1 cruise, 2 fast), plus 4 when the autopilot follows the sea floor. One tap on the card takes it all. */
    static final class Computer implements Dial {
        private static final int SPEED = 0, DEPTH = 1, AUTOPILOT = 2; // CommandSubBlockEntity#apply(action, value)

        @Override public boolean handles(Level level, BlockPos pos, BlockState state, @Nullable BlockEntity be) { return be instanceof CommandSubBlockEntity; }

        @Override
        public Setting read(Level level, BlockPos pos, Direction side) {
            return level.getBlockEntity(pos) instanceof CommandSubBlockEntity c ? new Setting(c.speedMode & 3 | (c.autopilot ? 4 : 0), c.targetDepth) : null;
        }

        @Override
        public boolean isAt(Level level, BlockPos pos, Direction side, Setting s) {
            Setting now = read(level, pos, side);
            return now != null && now.line() == s.line() && ((s.line() & 4) != 0 || now.value() == s.value()); // on autopilot the depth is the computer's own business
        }

        @Override
        public boolean write(ServerLevel level, BlockPos pos, Direction side, Setting s, FakePlayer hands) {
            if (!(level.getBlockEntity(pos) instanceof CommandSubBlockEntity c) || isAt(level, pos, side, s) || !Touch.allowed(level, pos, side, hands)) return false;
            boolean auto = (s.line() & 4) != 0;
            c.apply(SPEED, s.line() & 3);
            c.apply(DEPTH, s.value());
            if (c.autopilot != auto) c.apply(AUTOPILOT, auto ? 1 : 0); // refused without a sonar aboard
            return true;
        }

        @Override
        public Component describe(Setting s) {
            Component speed = Component.translatable("create_coglings.setting.sub_speed." + (s.line() & 3));
            if ((s.line() & 4) != 0) return Component.translatable("create_coglings.setting.sub_autopilot", speed);
            return s.value() == 0 ? Component.translatable("create_coglings.setting.sub_surface", speed) : Component.translatable("create_coglings.setting.sub_depth", s.value(), speed);
        }
    }

    /** The switch in the Electrolyzer's window. */
    static final class Electrolyzer implements Dial {
        private static final int ENABLED = 6; // index in ElectrolyzerBlockEntity.data

        @Override public boolean handles(Level level, BlockPos pos, BlockState state, @Nullable BlockEntity be) { return be instanceof ElectrolyzerBlockEntity; }
        @Override public boolean slides(Level level, BlockPos pos, Direction side, Setting s) { return false; }

        @Override
        public Setting read(Level level, BlockPos pos, Direction side) {
            return level.getBlockEntity(pos) instanceof ElectrolyzerBlockEntity e ? Setting.of(e.data.get(ENABLED) != 0) : null;
        }

        @Override
        public boolean write(ServerLevel level, BlockPos pos, Direction side, Setting s, FakePlayer hands) {
            if (!(level.getBlockEntity(pos) instanceof ElectrolyzerBlockEntity e) || e.data.get(ENABLED) != 0 == s.on() || !Touch.allowed(level, pos, side, hands)) return false;
            e.toggleEnabled();
            return true;
        }

        @Override public Component describe(Setting s) { return SwitchDial.onOff(s.on()); }
    }

    // ------------------------------------------------------------------------------------------------ gauges

    private static <T> T ask(Supplier<T> question, T otherwise) {
        if (!LOADED || broken) return otherwise;
        try {
            return question.get();
        } catch (LinkageError e) {
            broken = true;
            Coglings.LOG.warn("This version of Create: Deep Seas is not known, Coglings can't read its gauges or mend its hulls", e);
            return otherwise;
        }
    }

    static boolean isGauge(Level level, BlockPos pos) { return ask(() -> Sight.isGauge(level.getBlockEntity(pos)), false); }

    /**
     * 0 to 15, or NONE. Barometer and Onboard Computer: how much of its depth limit the hull is at, and 15 once it leaks.
     * Alarm: 15 while it sounds. Oxygen Diffuser, Electrolyzer and Ballast Tank: how full, like a comparator on a tank.
     */
    static int sight(Level level, BlockPos pos) { return ask(() -> Sight.read(level, pos, level.getBlockEntity(pos)), NONE); }

    private static final class Sight {
        static boolean isGauge(@Nullable BlockEntity be) {
            return be instanceof BarometerBlockEntity || be instanceof CommandSubBlockEntity || be instanceof IndustrialAlarmBlockEntity || be instanceof OxygeneDiffuserBlockEntity
                || be instanceof ElectrolyzerBlockEntity || be instanceof BallastTankBlockEntity;
        }

        static int read(Level level, BlockPos pos, @Nullable BlockEntity be) {
            if ((be instanceof BarometerBlockEntity || be instanceof CommandSubBlockEntity) && Ships.of(level, pos) instanceof UUID ship && SubmarinePressureSystem.isBreached(ship)) return 15; // the gauge itself falls to zero then, which would mean: dive
            if (be instanceof BarometerBlockEntity b) return strain(b.syncedDepth, b.syncedWeakest);
            if (be instanceof CommandSubBlockEntity c) return strain(c.syncedDepth, c.syncedWeakest);
            if (be instanceof IndustrialAlarmBlockEntity a) return a.period > 0 ? 15 : 0;
            if (be instanceof OxygeneDiffuserBlockEntity d) return fill(d.oxygenTank.getFluidAmount(), d.oxygenTank.getCapacity());
            if (be instanceof ElectrolyzerBlockEntity e) return fill(e.oxygenTank.getFluidAmount(), e.oxygenTank.getCapacity());
            if (be instanceof BallastTankBlockEntity t) return fill(t.getClusterTotalAmount(), t.getClusterTotalCapacity());
            return NONE;
        }

        private static int strain(int depth, int weakest) { return weakest <= 0 || depth <= 0 ? 0 : Math.min(15, depth * 15 / weakest); }
        private static int fill(int amount, int capacity) { return amount <= 0 || capacity <= 0 ? 0 : 1 + (int) (14L * amount / capacity); }
    }

    // ------------------------------------------------------------------------------------------------ the hull

    /** The cracks in a hull with their depth of 1 to 4, in the ship's own positions. Known on the server only. */
    public static Map<BlockPos, Integer> cracks(UUID ship) { return ask(() -> Hull.cracks(ship), Map.of()); }

    /** One of the four levels less, as with a click of a player's wrench. False when there is no crack. */
    public static boolean mend(ServerLevel level, UUID ship, BlockPos pos) { return ask(() -> Hull.mend(level, ship, pos), false); }

    private static final class Hull {
        static Map<BlockPos, Integer> cracks(UUID ship) {
            Map<BlockPos, Integer> m = SubmarinePressureSystem.getAllCracks().get(ship);
            return m == null || m.isEmpty() ? Map.of() : Map.copyOf(m);
        }

        static boolean mend(ServerLevel level, UUID ship, BlockPos plot) {
            return SubmarinePressureSystem.hasCrack(ship, plot) && SubmarinePressureSystem.repairCrack(ship, plot, level);
        }
    }
}
