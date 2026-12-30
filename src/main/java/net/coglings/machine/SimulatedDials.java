package net.coglings.machine;

import dev.simulated_team.simulated.content.blocks.steering_wheel.SteeringWheelBlock;
import net.minecraft.world.phys.Vec3;
import org.joml.Quaternionf;
import org.joml.Vector3f;
import dev.simulated_team.simulated.content.blocks.steering_wheel.SteeringWheelBlockEntity;
import dev.simulated_team.simulated.content.blocks.throttle_lever.ThrottleLeverBlock;
import dev.simulated_team.simulated.content.blocks.throttle_lever.ThrottleLeverBlockEntity;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.common.util.FakePlayer;
import javax.annotation.Nullable;

/** The controls of Create: Simulated, the base of Create: Aeronautics. Only {@link Dials} may name this class, and only when the mod "simulated" is there. */
final class SimulatedDials {
    private SimulatedDials() {}

    static List<Dial> all() { return List.of(new Throttle(), new Wheel()); }

    /** The Throttle Lever. The setting is the signal that comes out, whichever way round the lever is wrenched. */
    private static final class Throttle implements Dial {
        /** The red grip at the top, wherever the lever leans. */
        @Override
        public Vec3[] grips(Level level, BlockPos pos, float pt) {
            return level.getBlockEntity(pos) instanceof ThrottleLeverBlockEntity be ? new Vec3[] {Vec3.atLowerCornerOf(pos).add(Handle.of(be, pt))} : null;
        }

        /** Apart, because the renderer only exists on the client. */
        private static final class Handle {
            static Vec3 of(ThrottleLeverBlockEntity be, float pt) {
                com.mojang.blaze3d.vertex.PoseStack ms = new com.mojang.blaze3d.vertex.PoseStack();
                dev.simulated_team.simulated.content.blocks.throttle_lever.ThrottleLeverRenderer.transformHandleExternal(be, pt, ms);
                Vector3f v = ms.last().pose().transformPosition(new Vector3f(0.5F, 1.1F, 0.5F));
                return new Vec3(v.x, v.y, v.z);
            }
        }

        @Override
        public boolean handles(Level level, BlockPos pos, BlockState state, @Nullable BlockEntity be) { return be instanceof ThrottleLeverBlockEntity; }
        @Override public int notch() { return 2; }

        @Override
        public Setting read(Level level, BlockPos pos, Direction side) { return level.getBlockEntity(pos) instanceof ThrottleLeverBlockEntity be ? Setting.of(be.getState()) : null; }

        @Override
        public boolean write(ServerLevel level, BlockPos pos, Direction side, Setting s, FakePlayer hands) {
            int n = Math.clamp(s.value(), 0, 15);
            if (!(level.getBlockEntity(pos) instanceof ThrottleLeverBlockEntity be) || be.getState() == n || !Touch.allowed(level, pos, side, hands)) return false;
            be.setSignal(be.getBlockState().getValue(ThrottleLeverBlock.INVERTED) ? 15 - n : n); // takes the place of the handle, plays the click and tells the clients
            be.setChanged();
            return true;
        }

        @Override
        public boolean isAt(Level level, BlockPos pos, Direction side, Setting s) { return Setting.of(Math.clamp(s.value(), 0, 15)).equals(read(level, pos, side)); }

        @Override public Component describe(Setting s) { return AnalogLeverDial.strength(s); }
    }

    /**
     * The Steering Wheel. The setting is in degrees as the helmsman sees them, right is positive; the wheel's own sign depends on the way it faces.
     * It turns at 4.8 degrees per tick and stays where it is after letting go. Nobody has to hold it, and nobody else could take it while a Cogling did.
     */
    private static final class Wheel implements Dial {
        private static int sign(SteeringWheelBlockEntity be) { return be.directionConvert(1) < 0 ? -1 : 1; }

        private static int clamp(SteeringWheelBlockEntity be, int degrees) {
            int limit = be.angleInput.getValue();
            return Math.clamp(degrees, -limit, limit);
        }

        @Nullable private static SteeringWheelBlockEntity wheel(Level level, BlockPos pos) { return level.getBlockEntity(pos) instanceof SteeringWheelBlockEntity be ? be : null; }

        @Override
        public boolean handles(Level level, BlockPos pos, BlockState state, @Nullable BlockEntity be) { return be instanceof SteeringWheelBlockEntity; }

        /** Where it is going, not where it is: an overloaded wheel would never arrive. */
        @Override
        public Setting read(Level level, BlockPos pos, Direction side) {
            SteeringWheelBlockEntity be = wheel(level, pos);
            return be == null ? null : Setting.of(Math.round(be.targetAngleToUpdate * sign(be)));
        }

        @Override
        public boolean isAt(Level level, BlockPos pos, Direction side, Setting s) {
            SteeringWheelBlockEntity be = wheel(level, pos);
            return be != null && Setting.of(clamp(be, s.value())).equals(read(level, pos, side));
        }

        @Override
        public boolean isBusy(Level level, BlockPos pos) {
            SteeringWheelBlockEntity be = wheel(level, pos);
            return be != null && be.getGeneratedSpeed() != 0;
        }

        @Override
        public boolean write(ServerLevel level, BlockPos pos, Direction side, Setting s, FakePlayer hands) {
            SteeringWheelBlockEntity be = wheel(level, pos);
            if (be == null || isAt(level, pos, side, s) || isHeld(level, pos) || !Touch.allowed(level, pos, side, hands)) return false;
            be.targetAngleToUpdate = clamp(be, s.value()) * sign(be);
            be.notifyUpdate();
            return true;
        }

        @Override
        public boolean isHeld(Level level, BlockPos pos) {
            SteeringWheelBlockEntity be = wheel(level, pos);
            if (be == null || !be.held) return false;
            for (Player p : level.players()) if (!(p instanceof FakePlayer) && p.canInteractWithBlock(pos, 4)) return true; // it stays "held" when a player leaves the game at the wheel
            return false;
        }

        /** Hand over hand: the hands follow the rim for a sixth of a turn and take a new hold. */
        @Override
        public Vec3[] grips(Level level, BlockPos pos, float pt) {
            SteeringWheelBlockEntity be = wheel(level, pos);
            if (be == null) return null;
            BlockState state = be.getBlockState();
            Quaternionf turn = state.getValue(SteeringWheelBlock.FACING).getRotation();
            double back = state.getValue(SteeringWheelBlock.ON_FLOOR) ? -0.3125 : 0.3125, a = Math.toDegrees(be.getRenderAngle(pt)) + 30;
            a = Math.toRadians(a - 60 * Math.floor(a / 60) - 30);
            Vec3[] hands = new Vec3[2];
            for (int i = 0; i < 2; i++) {
                double x = (i == 0 ? 1 : -1) * RIM;
                Vector3f v = turn.transform(new Vector3f((float) (x * Math.cos(a)), 0.40625F, (float) (back - x * Math.sin(a))));
                hands[i] = Vec3.atCenterOf(pos).add(v.x, v.y, v.z);
            }
            return hands;
        }

        private static final double RIM = 0.45;

        @Override
        public Component describe(Setting s) {
            Component degrees = Component.literal(Integer.toString(Math.abs(s.value()))).append(Component.translatableWithFallback("create.generic.unit.degrees", "\u00b0"));
            if (s.value() == 0) return Component.translatableWithFallback("create_coglings.setting.straight", "Straight");
            return s.value() > 0 ? Component.translatableWithFallback("create_coglings.setting.right", "%s right", degrees) : Component.translatableWithFallback("create_coglings.setting.left", "%s left", degrees);
        }
    }
}
