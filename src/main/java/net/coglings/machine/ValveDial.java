package net.coglings.machine;

import com.simibubi.create.content.kinetics.crank.HandCrankBlock;
import net.minecraft.world.phys.Vec3;
import com.simibubi.create.content.kinetics.crank.ValveHandleBlockEntity;
import com.simibubi.create.foundation.blockEntity.behaviour.ValueSettingsBehaviour.ValueSettings;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.common.CommonHooks;
import net.neoforged.neoforge.common.util.FakePlayer;
import javax.annotation.Nullable;

/**
 * Create's Valve Handles. The setting is one turn: the degrees and the direction in the handle's own box. Writing puts the box there and turns once.
 * The box must stay until the turn is over, because its sign is the direction while it turns.
 */
class ValveDial implements Dial {
    @Override
    public boolean handles(Level level, BlockPos pos, BlockState state, @Nullable BlockEntity be) { return be instanceof ValveHandleBlockEntity; }

    @Override public boolean slides(Level level, BlockPos pos, Direction side, Setting s) { return false; }

    @Override
    public Setting read(Level level, BlockPos pos, Direction side) {
        if (!(level.getBlockEntity(pos) instanceof ValveHandleBlockEntity be)) return null;
        ValueSettings v = be.angleInput.getValueSettings();
        return new Setting(v.row(), v.value());
    }

    @Override public boolean isTurn() { return true; }
    @Override public boolean isAt(Level level, BlockPos pos, Direction side, Setting s) { return false; }

    /** Turning, resting for 4 ticks after a turn, or driven by something else on the shaft. */
    @Override
    public boolean isBusy(Level level, BlockPos pos) {
        return level.getBlockEntity(pos) instanceof ValveHandleBlockEntity be && (be.getTheoreticalSpeed() != 0 || be.inUse > 0 || be.cooldown > 0);
    }

    @Override
    public boolean write(ServerLevel level, BlockPos pos, Direction side, Setting s, FakePlayer hands) {
        if (isBusy(level, pos) || !(level.getBlockEntity(pos) instanceof ValveHandleBlockEntity be) || !level.mayInteract(hands, pos)) return false;
        int before = be.angleInput.getValue(), degrees = Math.clamp(s.value(), 1, 180);
        be.angleInput.setValue(s.line() == 0 ? -degrees : degrees);
        // Create turns valve handles from inside this event (for a stand-in through the value box: it counts every click as one on the box). Standing up straight means forwards.
        hands.setShiftKeyDown(false);
        CommonHooks.onRightClickBlock(hands, InteractionHand.MAIN_HAND, pos, Touch.hit(pos, side));
        if (be.inUse > 0) return true;
        be.angleInput.setValue(before);
        return false;
    }

    @Override
    public Vec3[] grips(Level level, BlockPos pos, float pt) {
        if (!(level.getBlockEntity(pos) instanceof ValveHandleBlockEntity be)) return null;
        Direction facing = be.getBlockState().getValue(HandCrankBlock.FACING);
        Vec3 axis = Vec3.atLowerCornerOf(Direction.get(Direction.AxisDirection.POSITIVE, facing.getAxis()).getNormal());
        Vec3 start = Vec3.atLowerCornerOf((facing.getAxis().isVertical() ? Direction.WEST : facing.getCounterClockWise()).getNormal());
        double a = be.getIndependentAngle(pt) + 45;
        a = Math.toRadians(a - 90 * Math.floor(a / 90) - 45); // four spokes: take the next one after a quarter turn
        Vec3 out = start.scale(Math.cos(a) * 0.4).add(axis.cross(start).scale(Math.sin(a) * 0.4)), hub = Vec3.atCenterOf(pos).add(Vec3.atLowerCornerOf(facing.getNormal()).scale(-0.2));
        return new Vec3[] {hub.add(out), hub.subtract(out)};
    }

    /** How long a turn keeps the shaft moving, at 32 RPM. */
    static int ticks(Setting s) { return Mth.ceil(Math.clamp(s.value(), 1, 180) / 9.6) + 2; }


    @Override
    public Component describe(Setting s) {
        return Component.literal((s.line() == 0 ? "\u27f3 " : "\u27f2 ") + s.value()).append(Component.translatableWithFallback("create.generic.unit.degrees", "\u00b0"));
    }

    @Override
    public Component describe(Level level, BlockPos pos, Direction side, Setting s) {
        return level.getBlockEntity(pos) instanceof ValveHandleBlockEntity be ? ValueDial.words(be.angleInput, side, pos, s) : describe(s);
    }
}
