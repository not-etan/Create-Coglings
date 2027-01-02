package net.coglings.entity.job;

import com.simibubi.create.content.kinetics.base.KineticBlockEntity;
import com.simibubi.create.content.kinetics.crank.HandCrankBlock;
import com.simibubi.create.content.kinetics.crank.HandCrankBlockEntity;
import net.coglings.CoglingsConfig;
import net.coglings.Specialty;
import net.coglings.Talent;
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

import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** Turns a Hand Crank as fast as the card says, with twice the strength of a player: 512 SU at the usual 32 RPM. */
public class CrankJob extends WorkJob {
    private static final int SETTLE_TICKS = 20, SWING = 20 * 45, LONG_SWING = 20 * 120, HANDS_OVER = 80, FRESH = 20 * 60, WARM = 20 * 75, SPARE = 100;
    /** As strong as any talent makes it. They never add up. */
    static final float STRONG = 1.5F, PEAK = 2;
    private static final double DISTANCE = 0.75; // from the crank's middle: the crank itself is in the way from 0.73 on
    private BlockPos crank;
    /** With a Flywheel Hub: the winding that is stored in the swing. */
    private double swing;
    private final Reserve reserve;
    /** For how long it has cranked without a stop, and for how long it is still fresh from the dock. */
    private int going, fresh;
    /** It is giving its swing to a shaft that has too much to do. */
    private boolean peak;
    private boolean direction, anywhere;
    private int settling, slips, toldSpeed = -1;
    private Component told = Component.empty();

    public CrankJob(Cogling c, WorkCard card) {
        super(c, card);
        reserve = new Reserve(c, card);
    }

    @Override
    public void interrupt() {
        super.interrupt();
        if (c.isAtDock()) fresh = FRESH;
        going = 0;
        peak = false;
        // A crank coasts for half a second after each turn. Letting go stops it, or a redstone clock could collect that time for nothing.
        if (crank != null && c.status() == CoglingStatus.CRANKING && c.level().isLoaded(crank) && c.level().getBlockEntity(crank) instanceof HandCrankBlockEntity be && be.inUse > 1 && !swingsOn(be)) be.inUse = 1;
        if (crank != null) Claims.release(c.level(), crank, c.getUUID());
        crank = null;
        anywhere = false;
        settling = slips = 0;
        c.setCrank(null);
        c.setAt(Component.empty());
        reserve.reset();
    }

    /** It is off to its dock, and the crank turns on without it: as long as its swing lasts, or until the mate that stands there has it. */
    private boolean swingsOn(HandCrankBlockEntity be) {
        if (!c.isAtDock() || !(be instanceof WorkedCrank strong)) return false;
        if (strong.coglings$swinging() > 0) return true;
        double cost = CoglingsConfig.crankCost(Math.max(1, toldSpeed));
        if (swing > 0 && c.is(Specialty.FLYWHEEL_HUB)) {
            strong.coglings$swing(cost <= 0 ? LONG_SWING : (int) (swing / cost));
            swing = 0;
            return true;
        }
        if (!c.knows(Talent.HAND_OVER) || c.level().getEntitiesOfClass(Cogling.class, new AABB(c.blockPosition()).inflate(4), o -> o != c && !o.workCard().isBlank() && o.tension() > 0 && o.workCard().job() == card.job() && o.workCard().pointAt(crank) != null).isEmpty()) return false;
        c.spend(cost * HANDS_OVER);
        strong.coglings$swing(HANDS_OVER);
        return true;
    }

    private double swingRoom(double cost) { return cost * (c.knows(Talent.LONG_SWING) ? LONG_SWING : SWING); }

    private int swinging(BlockPos pos) { return c.level().getBlockEntity(pos) instanceof WorkedCrank w ? w.coglings$swinging() : 0; }

    private boolean isFree(WorkPoint p) { return usable(p.pos()) && PunchCardItem.isCrank(c.level().getBlockState(p.pos())) && !c.level().hasNeighborSignal(p.pos()); }

    /** This crank can swing on for a while, and another one on its card stands still: on to that one. */
    private boolean other() {
        for (WorkPoint p : work) if (!p.pos().equals(crank) && isFree(p) && swinging(p.pos()) <= SPARE && c.level().getBlockEntity(p.pos()) instanceof HandCrankBlockEntity next && (next.inUse <= 0 || swinging(p.pos()) > 0) && Claims.claim(c.level(), p.pos(), c.getUUID())) {
            if (c.level().getBlockEntity(crank) instanceof WorkedCrank w) w.coglings$swing((int) (swing / Math.max(0.01, CoglingsConfig.crankCost(toldSpeed))));
            swing = 0;
            Claims.release(c.level(), crank, c.getUUID());
            crank = p.pos();
            c.setCrank(null);
            anywhere = false;
            settling = slips = going = 0;
            peak = false;
            return true;
        }
        return false;
    }

    /** How strong its arms are right now. Returns whether that is from its swing. */
    private boolean strength(HandCrankBlockEntity be, int speed) {
        if (!(be instanceof WorkedCrank w)) return false;
        float times = 1;
        if (c.knows(Talent.RUN_UP)) times = 1 + (STRONG - 1) * Math.min(1, going / (float) WARM);
        else if (c.knows(Talent.FRESH_START) && fresh > 0 || c.is(Specialty.LOAD_GAUGE) && reserve.isRoused()) times = STRONG;
        if (c.knows(Talent.PEAK_POWER)) {
            double cost = CoglingsConfig.crankCost(speed);
            if (c.tickCount % 20 == 0) {
                Shafts s = swing > 0 ? Shafts.at(c.level(), be.getBlockPos(), null) : null;
                float more = CoglingsConfig.crankPower(speed) * (PEAK - 1), without = s == null ? 0 : s.capacity() - (peak ? more : 0);
                peak = s != null && s.stress() > without && s.stress() <= without + more && swing > cost * 20;
            }
            if (peak) {
                times = PEAK;
                swing = Math.max(0, swing - cost);
            }
        }
        w.coglings$setStrength(times);
        return peak;
    }

    /** What it puts into the swing each tick while there is room, on top of what cranking costs. */
    private void store(double cost) {
        boolean longer = c.knows(Talent.LONG_SWING);
        double room = swingRoom(cost) - swing, more = Math.min(room, cost * (c.knows(Talent.HEAVY_WHEEL) ? 0.5 : 0.2) * (longer ? 1.5 : 1));
        if (more <= 0) return;
        swing += more;
        c.spend(more);
    }

    @Override public void save(CompoundTag t) { if (swing > 0) t.putDouble("Swing", swing); }
    @Override public void load(CompoundTag t) { swing = Math.clamp(t.getDouble("Swing"), 0, CoglingsConfig.crankCost(WorkCard.MAX_SPEED) * LONG_SWING); }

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
            for (boolean still : new boolean[] {true, false}) for (WorkPoint p : work) // those that swing on by themselves can wait
                if (crank == null && isFree(p) && !(still && swinging(p.pos()) > SPARE) && Claims.claim(level, p.pos(), c.getUUID())) crank = p.pos();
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
        if (push && c.knows(Talent.TWO_CRANKS) && toldSpeed > 0 && swing >= 0.95 * swingRoom(CoglingsConfig.crankCost(toldSpeed)) && other()) return CoglingStatus.WALKING;
        int speed = c.throttle().of(c.crankSpeed(card));
        if (c.is(Specialty.LOAD_GAUGE) && level.getBlockEntity(crank) instanceof HandCrankBlockEntity be) {
            speed = reserve.speed(be, speed);
            if (speed == 0) {
                if (c.status() == CoglingStatus.CRANKING && be.inUse > 1) be.inUse = 1;
                c.setCrank(null);
                c.setAt(Component.translatable("create_coglings.goggles.enough_power"));
                toldSpeed = -1;
                return CoglingStatus.STANDBY;
            }
        }
        c.setCrank(crank);
        if (speed != toldSpeed) { // the same line every tick: written once, and then only handed over again
            toldSpeed = speed;
            told = Component.translatable("create_coglings.goggles.crank_speed", speed);
        }
        c.setAt(told);
        if (push) turn(level, crank, speed);
        boolean gives = level.getBlockEntity(crank) instanceof HandCrankBlockEntity be && strength(be, speed);
        // an overloaded shaft stands still: hold on without wasting the spring, so that it starts again when the load is gone
        if (!(level.getBlockEntity(crank) instanceof KineticBlockEntity k && k.isOverStressed())) {
            c.spend(CoglingsConfig.crankCost(speed));
            c.service().cranked(speed);
            going++;
            if (fresh > 0) fresh--;
            if (c.is(Specialty.FLYWHEEL_HUB) && !gives) store(CoglingsConfig.crankCost(speed));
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

    /**
     * Create destroys a generator that pushes against a network already spinning the other way.
     * When that would happen the Cogling simply turns with the network instead of against it.
     */
    private void turn(Level level, BlockPos pos, int speed) {
        BlockState state = level.getBlockState(pos);
        if (!(state.getBlock() instanceof HandCrankBlock block) || !(level.getBlockEntity(pos) instanceof HandCrankBlockEntity be)) return;
        if (be.getGeneratedSpeed() == 0) {
            direction = card.reverse();
            float network = be.getTheoreticalSpeed(), mine = KineticBlockEntity.convertToDirection((direction ? -1 : 1) * block.getRotationSpeed(), state.getValue(HandCrankBlock.FACING));
            if (network != 0 && Math.signum(network) != Math.signum(mine)) direction = !direction;
        } else if (be instanceof WorkedCrank strong && strong.coglings$swinging() > 0) {
            direction = be.backwards; // goes on where it is
            if (c.is(Specialty.FLYWHEEL_HUB)) swing += strong.coglings$swinging() * CoglingsConfig.crankCost(speed);
        } else if (be.backwards != direction) return; // still spinning from someone else: wait for it to stop
        if (be instanceof WorkedCrank strong) strong.coglings$setWorked(speed);
        be.turn(direction);
    }
}
