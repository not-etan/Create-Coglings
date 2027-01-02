package net.coglings.entity.job;

import javax.annotation.Nullable;
import net.coglings.CoglingsConfig;
import net.coglings.Specialty;
import net.coglings.card.WorkCard;
import net.coglings.entity.Cogling;
import net.coglings.route.Fleet;
import net.coglings.route.Track;
import net.coglings.route.Yards;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;

/** Goes along the route on its card, from stop to stop. What is the same by car, by ship and on foot: the stops, and when to leave them. */
abstract class RouteJob extends WorkJob {
    /** How long it stays awake at a stop where it only waits for something, with nobody around, and how long it then sleeps until it looks again. */
    private static final int AWAKE = 200, NAP = 1200, SENT = 10;
    /** The way, this time: at a yard it may lead to another berth. And as it is on the card. */
    @Nullable protected Track track;
    @Nullable private final Track usual;
    /** How far its next stop, or the one it is at, is from where it usually is, and which one that is. */
    private Vec3 shift = Vec3.ZERO;
    private double shifted = -1;
    /** It has pulled over. */
    protected boolean aside;
    /** Waits outside until it may come in. */
    protected boolean queues;
    /** Ticks since it came to this stop, and since there was last something to do. */
    protected int here, idle;
    /** Why it is still at this stop. */
    @Nullable protected Hold hold;
    /** It has been here for as long as the card says. */
    protected boolean ready;
    /** Its owner knows why it doesn't leave. */
    protected boolean told;
    /** Only asked with a Ticket Punch. */
    protected final Fares fares;

    RouteJob(Cogling c, WorkCard card, boolean flat) {
        super(c, card);
        fares = new Fares(c);
        track = usual = card.route().isEmpty() ? null : new Track(card.route(), flat);
    }

    protected ServerLevel level() { return (ServerLevel) c.level(); }
    @Override public boolean wantsFull() { return hold == Hold.WINDING; }

    /** Whether anything was loaded or unloaded at this stop, and nobody else does that for it. */
    protected boolean hasTraded() { return false; }

    /** Where its vehicle is. */
    protected Vec3 at() { return c.position(); }
    /** Somebody rides along who isn't one of the crew. */
    protected boolean hasPassengers() { return false; }
    /** For one tick on the way. A yardmaster's green flag makes the first stretch easy. */
    protected void spend(double cost) {
        if (!Yards.isFlagged(c)) c.spend(cost);
        else if (c.tickCount % 10 == 0) level().sendParticles(net.minecraft.core.particles.ParticleTypes.HAPPY_VILLAGER, c.getX(), c.getY() + 0.6, c.getZ(), 1, 0.4, 0.2, 0.4, 0);
    }
    /** Whether one more could get in. */
    protected boolean hasRoom() { return true; }
    /** With a Loading List: not full yet. */
    protected boolean waitsForCargo() { return false; }

    /** What keeps it at this stop; null when it can go. */
    enum Hold { BUSY, TIME, PASSENGER, CARGO, SIGNAL, WINDING, OWNER, CONTROLS, YARD, DIVERS }

    /** @param busy it has something to do here; @param vehicle its own id, or null on foot; @param ticks how long it takes to the next stop, as far as it knows; @param cost of each of them */
    @Nullable
    protected Hold reason(boolean busy, @Nullable java.util.UUID vehicle, boolean ship, double ticks, double cost) {
        here++;
        idle = busy ? 0 : idle + 1;
        if (busy) return Hold.BUSY;
        if (!ready && vehicle != null && fares.on()) {
            if (fares.waits(level(), usual, place(), at(), here, ship, hasRoom())) return Hold.PASSENGER;
        } else if (!ready && vehicle != null && c.is(Specialty.LOADING_LIST)) {
            if (waitsForCargo()) return Hold.CARGO;
        } else if (!ready && here < card.interval() * 20 && !(idle >= SENT && hasTraded() && vehicle != null && Yards.isDocked(vehicle))) return Hold.TIME; // a yardmaster sends it off as soon as its cargo is done
        ready = true;
        int signal = signal();
        if (signal == UNKNOWN || signal >= 0 && !says(lookout, signal)) return Hold.SIGNAL; // one out of its range is about another stop
        // better here than somewhere on the way; what a pack on its back can wind counts as well. A dock takes nobody in who is almost full
        double needs = Math.clamp(1.15 * ticks * cost - c.packs().turns(), 0.06 * c.maxTension(), 0.9 * c.maxTension());
        if (c.tension() < needs) {
            if (!told) tell(Component.translatable("create_coglings.route.needs_winding", c.getDisplayName(), stopName(), place(c.position())));
            told = true;
            if (!ship && vehicle != null && here % 20 == 0) Fleet.keep(level(), c.chunkPosition(), 4); // with nobody around, only the places next to it work, and the dock may be a bit further off
            return Hold.WINDING;
        }
        if (vehicle != null && !Fleet.mayGo(level(), c.getOwnerUUID(), vehicle, ship, card.runsAway())) return Hold.OWNER; // on foot it is one of the crew: it works where the world runs, whoever is there
        if (vehicle != null && Yards.holds(level(), vehicle)) return Hold.YARD;
        told = false;
        return null;
    }

    // ------------------------------------------------------------------------------------------------ at a yard

    /** How much of the way before a stop is the same for every berth there, and over how many blocks it then leads to another one. */
    protected double flat() { return 4; }
    protected double swing(Vec3 by) { return Math.clamp(1.5 * by.horizontalDistance() + 4, 8, 24); }
    /** Whether there is no room for it on this way, near this stop. */
    protected boolean isBlocked(Track way, double stop, boolean asUsual) { return false; }

    /** Every few ticks on the way to a stop. @param to where that is, @param left how far it is to there, @param soon from how far off it asks */
    protected void hail(java.util.UUID vehicle, boolean ship, double to, double left, double soon) {
        if (shifted >= 0 && !isNear(shifted, flat() + swing(shift) + 2)) straighten();
        double goal = track.stop(to);
        if (left > soon || track.stopAt(goal) < 0) {
            queues = false;
            if (aside) straighten();
            return;
        }
        Yards.Answer a = Yards.hail(level(), new Yards.Guest(vehicle, c, ship, by -> isBlocked(by.lengthSqr() < 0.01 ? usual : way(goal, by), goal, by.lengthSqr() < 0.01), hasPassengers()), usual.at(goal), left);
        queues = a != null && !a.go();
        if (a == null) {
            if (aside) straighten();
            return;
        }
        if (queues && pullOver(goal)) return;
        Vec3 by = a.shift();
        if (aside) straighten();
        if (Math.abs(shifted - goal) < 0.01 && by.equals(shift) || by.lengthSqr() < 0.01 && shifted < 0) return;
        straighten();
        if (by.lengthSqr() < 0.01) return;
        shift = by;
        shifted = goal;
        track = way(goal, by);
    }

    /** Outside, where it waits, it makes room for those that come out. Whether it did. @param stop where it is going */
    protected boolean pullOver(double stop) { return false; }

    protected Vec3 usualAt(double s) { return usual.at(s); }

    /** The way runs over there for a while, around a place on it that is no stop. */
    protected void swerve(double at, Vec3 by, double flat, double swing) {
        straighten();
        track = usual.shifted(at, by, flat, swing);
        aside = true;
    }

    /** Two berths of a yard have to be far enough from the other stops for the way to lead over to them and back. */
    protected boolean isCramped(Track way, double stop, double room) {
        for (int d : new int[] {1, -1}) {
            double n = way.toNextStop(stop, d);
            if (n > 0 && n < room) return true;
        }
        return false;
    }

    private Track way(double stop, Vec3 by) { return usual.shifted(stop, by, flat(), swing(by)); }

    private boolean isNear(double stop, double within) {
        double d = Math.abs(place() - stop);
        return (track.isRound() ? Math.min(d, track.length() - d) : d) < within;
    }

    private void straighten() {
        track = usual;
        aside = false;
        shift = Vec3.ZERO;
        shifted = -1;
    }

    /** At a stop, every tick, also while it is out at a dock. */
    protected void stays(java.util.UUID vehicle, boolean ship, boolean busy) {
        queues = false;
        if (track.stopAt(place()) >= 0) Yards.stays(level(), new Yards.Guest(vehicle, c, ship, by -> false, false), usual.at(place()), shift, busy);
    }

    protected void saveBerth(net.minecraft.nbt.CompoundTag t) {
        if (shifted < 0) return;
        t.putDouble("Berth", shifted);
        t.putLong("Shift", BlockPos.containing(shift.add(0.5, 0.5, 0.5)).asLong());
    }

    protected void loadBerth(net.minecraft.nbt.CompoundTag t) {
        if (usual == null) return;
        straighten();
        if (!t.contains("Berth")) return;
        shifted = t.getDouble("Berth");
        shift = Vec3.atLowerCornerOf(BlockPos.of(t.getLong("Shift")));
        track = way(shifted, shift);
    }

    private static final int UNKNOWN = -2;

    /** With nobody around, the signal may be further off than what is kept loaded for a stop. It still counts, so it is loaded as well. */
    private int signal() {
        if (lookout == null || !c.inWorkRange(lookout.pos()) || !lookout.isHere(level())) return -1;
        if (lookout.ship().isPresent() || ticking(lookout.pos())) return sight(lookout);
        if (!keepsLoaded()) return -1;
        if (here % 20 == 0 || idle < 2) Fleet.keep(level(), new net.minecraft.world.level.ChunkPos(lookout.pos()), 1);
        return level().isLoaded(lookout.pos()) ? net.coglings.machine.Signals.read(level(), lookout.pos(), lookout.side()) : UNKNOWN;
    }

    /** A vehicle keeps what it needs at a stop loaded. Whoever walks doesn't. */
    protected boolean keepsLoaded() { return true; }

    /** It leaves this stop. */
    protected void go() {
        here = idle = 0;
        ready = false;
    }

    /** 0, or for how long nobody has to keep this place loaded for it. */
    protected int nap(@Nullable Hold h) { return h == null || h == Hold.BUSY || h == Hold.TIME || h == Hold.YARD || h == Hold.DIVERS || idle < AWAKE ? 0 : h == Hold.OWNER ? NAP / 6 : NAP; }

    protected abstract double place();

    protected Component stopName() {
        int n = track.stopAt(place());
        return n < 0 ? Component.translatable("create_coglings.route.between") : Component.translatable("create_coglings.route.stop", n + 1, track.stopCount());
    }

    /** The more often it got stuck in one place, the longer it waits before it tries again. */
    protected static int patience(int fails) { return 1200 * new int[] {1, 2, 5, 10}[Math.min(fails, 3)]; }

    protected static String place(Vec3 at) { return BlockPos.containing(at).toShortString(); }

    protected void tell(Component text) {
        ServerPlayer p = c.getOwnerUUID() == null ? null : level().getServer().getPlayerList().getPlayer(c.getOwnerUUID());
        if (p != null) p.sendSystemMessage(text);
    }

    /** For goggles; only sent on when it changes, so in round numbers. */
    protected void tellWay(double left) {
        int blocks = left < 50 ? (int) left / 10 * 10 + 10 : (int) Math.round(left / 50) * 50;
        c.setAt(Component.translatable("create_coglings.goggles.on_the_way", blocks));
    }

    protected void tellStop(Hold h) {
        c.setAt(Component.translatable("create_coglings.goggles.at_stop." + h.name().toLowerCase(java.util.Locale.ROOT), stopName()));
    }

    protected static boolean mayDrive() { return CoglingsConfig.DRIVE.get(); }
}
