package net.coglings.entity;

import com.simibubi.create.content.contraptions.actors.seat.SeatBlock;
import com.simibubi.create.content.contraptions.actors.seat.SeatEntity;
import javax.annotation.Nullable;
import net.coglings.CoglingsConfig;
import net.coglings.ModRegistry;
import net.coglings.board.JobBoardBlockEntity;
import net.coglings.ships.Ships;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.level.Level;

/**
 * Between two shifts of a Job Board: it sits on a free seat near the board, or stands by it, until the board has it back.
 * Those who have just knocked off have their tea break first: two and two they hold up tiny oil cans, clink them and take a sip. Only a picture.
 */
public final class OffShift {
    /** How far from the board a seat may be, and how near it stands without one. */
    private static final int NEAR = 8, BESIDE = 5;
    /** How long after work it looks for somebody to have tea with; then one round, and how many of them. */
    private static final int TEA = 600, ROUND = 80, ROUNDS = 4;
    /** In a big crew only a few at a time. */
    private static final int MOST = 8;

    private final Cogling c;
    @Nullable private BlockPos board, seat;
    private int wait, tea, sips;
    @Nullable private Cogling mate;
    private boolean there;

    OffShift(Cogling c) { this.c = c; }

    public boolean isOn() { return board != null; }
    /** The board it will go back to. */
    @Nullable public BlockPos board() { return board; }
    /** Still with its oil can. Only for its own work it puts that down. */
    public boolean isAtTea() { return sips > 0 || tea > 0; }

    boolean isSipping() { return sips > 0; }

    void begin(BlockPos from) {
        board = from.immutable();
        seat = null;
        wait = sips = 0;
        there = false;
        tea = CoglingsConfig.TEA.get() ? TEA : 0;
    }

    /** It has other work, or the board no longer counts on it. */
    void end() {
        if (board == null) return;
        if (seat != null) Claims.release(c.level(), seat, c.getUUID());
        if (isSeated()) c.stopRiding();
        board = seat = null;
        tea = sips = 0;
        mate = null;
    }

    private boolean isSeated() { return c.getVehicle() instanceof SeatEntity && !c.ride().isPut(); }

    /** Now and then: is the board still there, and does it still count on this one? */
    void check() {
        if (board != null && c.level().isLoaded(board) && !(c.level().getBlockEntity(board) instanceof JobBoardBlockEntity b && b.countsOn(c.getUUID()))) end();
    }

    /** Takes a seat near the board and has its tea. Null if there is no seat, and it is free to find itself another place. */
    @Nullable
    CoglingStatus tick() {
        if (board == null) return null;
        if (tea > 0) tea--;
        if (c.isPassenger()) {
            there = true;
            if (seat != null) Claims.claim(c.level(), seat, c.getUUID());
            sip();
            return CoglingStatus.OFF_SHIFT;
        }
        there = false;
        if (c.aboard().isHeld()) return CoglingStatus.BRACED;
        Level level = c.level();
        if (seat != null && !isFree(seat)) leaveSeat();
        if (seat == null && wait-- <= 0 && level.isLoaded(board)) {
            wait = 100;
            seat = find();
        }
        if (seat != null && Claims.claim(level, seat, c.getUUID())) switch (c.travel().onto(seat)) {
            case MOVING -> { return CoglingStatus.WALKING; }
            case FAILED -> leaveSeat();
            case ARRIVED -> {
                SeatBlock.sitDown(level, seat, c);
                return CoglingStatus.OFF_SHIFT;
            }
        }
        return tea > 0 || sips > 0 ? stand() : null; // tea first, then to bed or to the fire
    }

    /** Without a seat, and without a bed or a fire either: by the board. */
    CoglingStatus stand() {
        if (!there(BESIDE)) switch (c.travel().to(board)) {
            case MOVING -> { return CoglingStatus.WALKING; }
            case FAILED -> { }
            case ARRIVED -> c.travel().stop();
        }
        else if (!c.getNavigation().isDone()) c.travel().stop(); // near enough: not on up to the board itself
        there = there(BESIDE + 3);
        sip();
        return CoglingStatus.OFF_SHIFT;
    }

    private boolean there(int near) { return c.level().isLoaded(board) && c.travel().seenFrom(board).distanceToSqr(board.getCenter()) < near * near; }

    private void leaveSeat() {
        Claims.release(c.level(), seat, c.getUUID());
        c.travel().stop();
        seat = null;
    }

    private boolean isFree(BlockPos p) {
        Level level = c.level();
        return level.isLoaded(p) && level.getBlockState(p).getBlock() instanceof SeatBlock && !SeatBlock.isSeatOccupied(level, p) && Claims.isFree(level, p, c.getUUID());
    }

    /** The free seat nearest to the board, so that they end up side by side. */
    @Nullable
    private BlockPos find() {
        BlockPos best = null;
        double least = Double.MAX_VALUE;
        Cogling pal = null;
        for (Cogling o : c.level().getEntities(ModRegistry.COGLING.get(), new net.minecraft.world.phys.AABB(board).inflate(NEAR, 3, NEAR), o -> o != c && o.isPassenger() && board.equals(o.offShift().board()) && c.friends().isPal(o))) pal = o;
        for (BlockPos p : BlockPos.betweenClosed(board.offset(-NEAR, -2, -NEAR), board.offset(NEAR, 2, NEAR))) {
            double d = pal == null ? p.distSqr(board) : p.distToCenterSqr(pal.position()); // beside its pal, if that one is there already
            if (d >= least || !c.level().isLoaded(p) || !(c.level().getBlockState(p).getBlock() instanceof SeatBlock) || c.travel().isAvoided(p) || !isFree(p)) continue;
            least = d;
            best = p.immutable();
        }
        return best;
    }

    private boolean drinks() { return board != null && there && c.shownItem().isEmpty() && c.tension() > 0 && !c.isPaused(); }

    private void sip() {
        if (sips > 0) {
            if (mate == null || !mate.isAlive() || mate.offShift().sips == 0 && sips > 1 || !mate.offShift().there) sips = 1; // called away
            else if (sips % 5 == 0) c.faceMate(mate);
            if (--sips == 0) {
                tea = 0;
                mate = null;
            } else if (sips % ROUND == 0) c.raiseCan();
            return;
        }
        if (tea <= 0 || (c.tickCount + c.getId()) % 20 != 0 || !drinks()) return;
        int busy = 0;
        Cogling near = null;
        double least = 4.5 * 4.5;
        for (Cogling o : c.level().getEntities(ModRegistry.COGLING.get(), c.getBoundingBox().inflate(16, 4, 16), o -> o != c && o.offShift().isOn())) {
            OffShift with = o.offShift();
            if (with.sips > 0) busy++;
            else if (with.tea > 0 && with.drinks() && o.distanceToSqr(c) < 4.5 * 4.5 && (c.friends().isPal(o) ? 0 : o.distanceToSqr(c)) < least && c.hasLineOfSight(o)) {
                least = c.friends().isPal(o) ? 0 : o.distanceToSqr(c);
                near = o;
            }
        }
        if (near == null || busy >= MOST) return;
        for (Cogling o : new Cogling[] {c, near}) {
            o.offShift().sips = ROUNDS * ROUND;
            o.offShift().mate = o == c ? near : c;
            o.faceMate(o.offShift().mate);
            o.raiseCan();
        }
    }

    void save(CompoundTag t) {
        if (board != null) t.putLong("OffShift", board.asLong());
    }

    void load(CompoundTag t) {
        board = t.contains("OffShift") ? BlockPos.of(t.getLong("OffShift")) : null;
    }
}
