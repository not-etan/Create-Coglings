package net.coglings.entity.job;

import com.simibubi.create.content.kinetics.base.KineticBlockEntity;
import com.simibubi.create.content.kinetics.crank.HandCrankBlock;
import com.simibubi.create.content.kinetics.crank.HandCrankBlockEntity;
import net.coglings.CoglingsConfig;
import net.coglings.card.PunchCardItem;
import net.coglings.card.WorkCard;
import net.coglings.card.WorkPoint;
import net.coglings.entity.Claims;
import net.coglings.entity.Cogling;
import net.coglings.entity.CoglingStatus;
import net.coglings.WorkedCrank;
import net.coglings.entity.Travel;
import net.coglings.ships.Ships;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;

import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

/** Turns a Hand Crank as fast as the card says, with twice the strength of a player: 512 SU at the usual 32 RPM. */
public class CrankJob extends WorkJob {
    private static final int SETTLE_TICKS = 20;
    private static final double DISTANCE = 0.75; // from the crank's middle: the crank itself is in the way from 0.73 on
    private BlockPos crank;
    private boolean direction, anywhere;
    private int settling, slips, toldSpeed = -1;
    private Component told = Component.empty();

    public CrankJob(Cogling c, WorkCard card) {
        super(c, card);
    }

    @Override
    public void interrupt() {
        super.interrupt();
        // A crank coasts for half a second after each turn. Letting go stops it, or a redstone clock could collect that time for nothing.
        if (crank != null && c.status() == CoglingStatus.CRANKING && c.level().isLoaded(crank) && c.level().getBlockEntity(crank) instanceof HandCrankBlockEntity be && be.inUse > 1) be.inUse = 1;
        if (crank != null) Claims.release(c.level(), crank, c.getUUID());
        crank = null;
        anywhere = false;
        settling = slips = 0;
        c.setCrank(null);
        c.setAt(Component.empty());
    }

    @Override
    public CoglingStatus tick() {
        if (!allowed()) {
            if (crank != null) interrupt();
            return unreachableOr(CoglingStatus.WATCHING);
        }
        if (c.throttle().isShut()) {
            if (crank != null) interrupt();
            return CoglingStatus.RESTING;
        }
        Level level = c.level();
        if (crank != null && (!usable(crank) || !PunchCardItem.isCrank(level.getBlockState(crank)) || !Claims.claim(level, crank, c.getUUID()))) interrupt();
        if (crank == null) {
            if (c.tickCount % 10 != 0) return c.status().isStationed() ? CoglingStatus.NOTHING : c.status();
            for (WorkPoint p : work)
                if (usable(p.pos()) && PunchCardItem.isCrank(level.getBlockState(p.pos())) && !level.hasNeighborSignal(p.pos()) && Claims.claim(level, p.pos(), c.getUUID())) {
                    crank = p.pos();
                    break;
                }
            if (crank == null) {
                for (WorkPoint p : work) if (ticking(p.pos()) && level.hasNeighborSignal(p.pos())) return CoglingStatus.RESTING;
                return unreachableOr(CoglingStatus.NOTHING);
            }
        }
        // A redstone signal at the crank means "take a break". While it cranks it looks on the ticks on which it would give the crank its next push, so no push ever comes after the signal.
        boolean push = c.tickCount % 4 == 0 || c.status() != CoglingStatus.CRANKING;
        if (push && level.hasNeighborSignal(crank)) {
            interrupt();
            return CoglingStatus.RESTING;
        }
        Direction facing = level.getBlockState(crank).getValue(HandCrankBlock.FACING);
        if (settling < SETTLE_TICKS || !c.travel().isSettled(crank)) switch (anywhere ? c.travel().to(crank) : c.travel().front(crank, Travel.crankSpots(level, crank, facing))) {
            case MOVING -> {
                if (settling > 0 && ++slips > 3) anywhere = true; // it keeps losing its place: work from wherever it can
                settling = 0;
                return CoglingStatus.WALKING;
            }
            case FAILED -> {
                if (anywhere) { interrupt(); return CoglingStatus.UNREACHABLE; }
                anywhere = true; // no room in front of it: any place within reach will do
                return CoglingStatus.WALKING;
            }
            case ARRIVED -> c.travel().settle(crank);
        }
        c.face(crank);
        if (!anywhere && settling < SETTLE_TICKS && stepUp(facing)) {
            settling++;
            return CoglingStatus.WALKING;
        }
        settling = SETTLE_TICKS;
        c.setCrank(crank);
        int speed = speed();
        if (speed != toldSpeed) { // the same line every tick: written once, and then only handed over again
            toldSpeed = speed;
            told = Component.translatable("create_coglings.goggles.crank_speed", speed);
        }
        c.setAt(told);
        if (push) turn(level, crank);
        // an overloaded shaft stands still: hold on without wasting the spring, so that it starts again when the load is gone
        if (!(level.getBlockEntity(crank) instanceof KineticBlockEntity k && k.isOverStressed())) {
            c.spend(CoglingsConfig.crankCost(speed));
            c.service().cranked(speed);
        }
        return CoglingStatus.CRANKING;
    }

    /** The last step, so that the hands reach the grip. False once it stands right, or as close as it can get. */
    private boolean stepUp(Direction facing) {
        Vec3 mid = Vec3.atBottomCenterOf(crank), here = c.travel().seenFrom(crank);
        boolean upright = facing.getAxis().isVertical();
        double dx = upright ? Integer.signum(Mth.floor(here.x) - crank.getX()) : facing.getStepX(), dz = upright ? Integer.signum(Mth.floor(here.z) - crank.getZ()) : facing.getStepZ();
        Vec3 step = new Vec3(mid.x + dx * DISTANCE - here.x, 0, mid.z + dz * DISTANCE - here.z);
        double left = step.length();
        if (left < 0.03) return false;
        return c.shuffle(Ships.turned(c.level(), crank, step.scale(Math.min(1, 0.09 / left))));
    }

    private int speed() { return c.throttle().of(c.crankSpeed(card)); }

    /**
     * Create destroys a generator that pushes against a network already spinning the other way.
     * When that would happen the Cogling simply turns with the network instead of against it.
     */
    private void turn(Level level, BlockPos pos) {
        BlockState state = level.getBlockState(pos);
        if (!(state.getBlock() instanceof HandCrankBlock block) || !(level.getBlockEntity(pos) instanceof HandCrankBlockEntity be)) return;
        if (be.getGeneratedSpeed() == 0) {
            direction = card.reverse();
            float network = be.getTheoreticalSpeed(), mine = KineticBlockEntity.convertToDirection((direction ? -1 : 1) * block.getRotationSpeed(), state.getValue(HandCrankBlock.FACING));
            if (network != 0 && Math.signum(network) != Math.signum(mine)) direction = !direction;
        } else if (be.backwards != direction) return; // still spinning from someone else: wait for it to stop
        if (be instanceof WorkedCrank strong) strong.coglings$setWorked(speed());
        be.turn(direction);
    }
}
