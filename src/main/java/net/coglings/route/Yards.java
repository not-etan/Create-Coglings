package net.coglings.route;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;
import java.util.function.Predicate;
import javax.annotation.Nullable;
import net.coglings.CoglingsConfig;
import net.coglings.card.Job;
import net.coglings.card.WorkPoint;
import net.coglings.entity.Cogling;
import net.coglings.ships.Ships;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.event.server.ServerStoppingEvent;

/**
 * The berths that yardmasters look after, and who has which. A vehicle with a stop near a berth comes straight in when that is free, and waits outside when it isn't. Of ships only one moves in front of the berths at a time.
 * The yardmaster waves to all of them, but nobody has to wait for that.
 * Nothing of this is saved: whoever is there reports within seconds. And nobody has to wait for a yardmaster who doesn't report any more: then everything goes as it does without one.
 */
public final class Yards {
    /** Berths for one yardmaster. */
    public static final int MOST = 8;
    /** How near a stop has to be to a berth to belong to it. */
    private static final double HOME = 32;
    private static final int STALE = 100, GONE = 200, UNHEARD = 1200, QUIET = 20, CROSSING = 1200, AROUND = 48;
    /** With only this far to go, a ship is out of the way of the next one. */
    private static final double NEARLY = 24;

    public enum State { FREE, ASKS, COMING, DOCKED, DONE, LEAVING }

    /** A place for one vehicle, known by the block that was marked. */
    public static final class Berth {
        public final BlockPos at;
        private State state = State.FREE;
        @Nullable private UUID vehicle, pilot;
        private Component name = Component.empty();
        private boolean ship;
        /** Somebody has come, or goes, and nobody has waved yet. */
        private boolean wave;
        /** How far it still has to come. */
        private double left;
        /** On its way out, and off the berths: another one may follow. */
        private boolean off;
        private long since, seen, moved;
        /** When the yardmaster last turned the key of whoever drives. */
        private long wound = -1000;

        private Berth(BlockPos at) { this.at = at; }
        public State state() { return state; }
        public Component who() { return name; }
        /** Lies there, and may be looked after. */
        public boolean isIn() { return state == State.DOCKED || state == State.DONE; }
        @Nullable public UUID pilot() { return pilot; }
        /** It waits until this is done. */
        public void winds(long now) { wound = now; }

        private void set(State s, long now) {
            state = s;
            since = now;
            off = false;
            wave = s == State.COMING || s == State.LEAVING || wave && s == State.DOCKED;
            if (s == State.FREE) vehicle = pilot = null;
        }
    }

    private static final class Yard {
        @Nullable UUID owner;
        ResourceKey<Level> where;
        long seen;
        final List<Berth> berths = new ArrayList<>();
        /** Those that found no berth, in the order in which they came, and when they last asked. */
        final Map<UUID, Long> queue = new java.util.LinkedHashMap<>();
        /** Its yardmaster has a Starting Handle and can spare some winding. Those with passengers come first, and who they are. */
        boolean winds, firstClass;
        final java.util.Set<UUID> passengers = new java.util.HashSet<>();

        /** Whether the first of these two goes before the other one. */
        boolean isBefore(Berth a, Berth b) {
            boolean x = firstClass && passengers.contains(a.vehicle), y = firstClass && passengers.contains(b.vehicle);
            return x != y ? x : a.since < b.since;
        }
    }

    /** Whoever wants in. @param blocked for a berth that is this far from the usual one: whether it can't be used. None for the usual one */
    public record Guest(UUID id, Cogling pilot, boolean ship, Predicate<Vec3> blocked, boolean passengers) {}
    /** @param shift from where the vehicle usually stops to where it stops this time */
    public record Answer(boolean go, Vec3 shift) {}

    /** By who looks after them. */
    private static final Map<UUID, Yard> YARDS = new HashMap<>();

    private Yards() {}

    public static void closes(ServerStoppingEvent e) {
        YARDS.clear();
        FLAGGED.clear();
    }

    // ------------------------------------------------------------------------------------------------ for the yardmaster

    /** Every tick while it is on duty. */
    public static void report(ServerLevel level, Cogling master, List<WorkPoint> marks) {
        long now = level.getGameTime();
        Yard y = YARDS.computeIfAbsent(master.getUUID(), id -> new Yard());
        y.owner = master.getOwnerUUID();
        y.where = level.dimension();
        y.seen = now;
        y.berths.removeIf(b -> marks.stream().noneMatch(p -> p.pos().equals(b.at)));
        for (WorkPoint p : marks) if (y.berths.stream().noneMatch(b -> b.at.equals(p.pos())) && isNobodys(level, p.pos())) y.berths.add(new Berth(p.pos()));
        for (Berth b : y.berths) if (b.state != State.FREE && (now - b.seen > GONE || now < b.seen)) b.set(State.FREE, now);
        y.queue.values().removeIf(t -> now - t > STALE || now < t);
        y.winds = master.is(net.coglings.Specialty.STARTING_HANDLE) && master.tension() > LEAST * master.maxTension();
        y.firstClass = master.knows(net.coglings.Talent.FIRST_CLASS);
        if (now % 200 == 0) y.passengers.removeIf(id -> !y.queue.containsKey(id) && y.berths.stream().noneMatch(b -> id.equals(b.vehicle)));
    }

    /** A yardmaster that winds others keeps this much for itself. */
    public static final double LEAST = 0.25;
    /** Whoever drives this doesn't have to get out for a dock: the yardmaster comes to it. */
    public static boolean isWound(@Nullable UUID vehicle) {
        if (vehicle == null) return false;
        for (Yard y : YARDS.values()) if (y.winds) for (Berth b : y.berths) if (vehicle.equals(b.vehicle) && b.isIn()) return true;
        return false;
    }

    /** Who was waved off by a master, and until when that carries them. */
    private static final Map<UUID, Long> FLAGGED = new HashMap<>();
    private static final int CARRIES = 1200;
    public static void flag(ServerLevel level, UUID pilot) { FLAGGED.put(pilot, level.getGameTime() + CARRIES); }
    /** Goes along without any winding for now. */
    public static boolean isFlagged(Cogling c) {
        if (FLAGGED.isEmpty()) return false;
        Long until = FLAGGED.get(c.getUUID());
        if (until == null) return false;
        long left = until - c.level().getGameTime();
        if (left > 0 && left <= CARRIES) return true;
        FLAGGED.remove(c.getUUID());
        return false;
    }

    /** One berth, one yardmaster: a second one with the same card stands by. */
    private static boolean isNobodys(ServerLevel level, BlockPos at) {
        for (Yard y : YARDS.values()) if (isOpen(level, y)) for (Berth b : y.berths) if (b.at.equals(at)) return false;
        return true;
    }

    private static boolean isOpen(ServerLevel level, Yard y) { return y.where == level.dimension() && Math.abs(level.getGameTime() - y.seen) <= STALE; }

    public static void leaves(Cogling master) { YARDS.remove(master.getUUID()); }

    public static List<Berth> berths(Cogling master) {
        Yard y = YARDS.get(master.getUUID());
        return y == null ? List.of() : y.berths;
    }

    public static int waiting(Cogling master) {
        Yard y = YARDS.get(master.getUUID());
        return y == null ? 0 : y.queue.size();
    }

    /** Whom to wave to next: those that leave first, they are gone sooner. */
    @Nullable
    public static Berth next(Cogling master) {
        Berth best = null;
        for (Berth b : berths(master)) if (b.wave && (best == null || b.state != best.state && b.state == State.LEAVING || b.state == best.state && b.since < best.since)) best = b;
        return best;
    }

    public static void waved(Berth b) { b.wave = false; }

    /** Ships need the water, or the air, in front of the berths for themselves. Those that want to leave go first, they make room; of the others, whoever asked first. */
    private static boolean isClear(Yard y, Berth b, long now) {
        if (!b.ship) return true;
        for (Berth o : y.berths) {
            if (!o.ship || o == b) continue;
            boolean moves = o.state == State.LEAVING && !(o.off && b.state == State.DONE) || o.state == State.COMING && (o.left > NEARLY || b.state != State.ASKS);
            if (moves && now - o.since < CROSSING) return false;
            if (b.state == State.ASKS && (o.state == State.DONE || o.state == State.ASKS && y.isBefore(o, b))) return false;
        }
        return true;
    }

    // ------------------------------------------------------------------------------------------------ for whoever drives

    /** Where this stop belongs. */
    @Nullable
    private static Map.Entry<Yard, Berth> home(ServerLevel level, @Nullable UUID owner, Vec3 stop) {
        Yard yard = null;
        Berth best = null;
        double least = HOME * HOME;
        for (Yard y : YARDS.values()) if (isOpen(level, y) && Objects.equals(y.owner, owner)) for (Berth b : y.berths) {
            double d = b.at.distToCenterSqr(stop);
            if (d < least) {
                least = d;
                best = b;
                yard = y;
            }
        }
        return best == null ? null : Map.entry(yard, best);
    }

    private static Vec3 shift(Berth from, Berth to) { return Vec3.atLowerCornerOf(to.at.subtract(from.at)); }

    /** On the way to a stop, a little before it. Null when nobody looks after that place. Asked again every now and then until it may go in. */
    @Nullable
    public static Answer hail(ServerLevel level, Guest g, Vec3 stop, double left) {
        var home = home(level, g.pilot.getOwnerUUID(), stop);
        if (home == null) return null;
        Yard y = home.getKey();
        Berth usual = home.getValue();
        long now = level.getGameTime();
        if (g.passengers) y.passengers.add(g.id);
        else y.passengers.remove(g.id);
        for (Berth b : y.berths) if (g.id.equals(b.vehicle) && b.state != State.LEAVING) {
            b.seen = now;
            b.left = left;
            if (b.state == State.ASKS && (isClear(y, b, now) || now - b.since > UNHEARD)) b.set(State.COMING, now);
            return new Answer(b.state != State.ASKS, shift(usual, b));
        }
        List<Berth> free = new ArrayList<>(y.berths);
        free.removeIf(b -> b.state != State.FREE);
        free.sort(java.util.Comparator.comparingDouble(b -> b.at.distSqr(usual.at)));
        for (UUID first : y.queue.keySet()) { // whoever came first gets the first one that becomes free
            if (first.equals(g.id) || free.isEmpty()) break;
            if (y.firstClass && g.passengers && !y.passengers.contains(first)) continue;
            free.removeFirst();
        }
        for (Berth b : free) {
            if (g.blocked.test(shift(usual, b))) continue;
            b.vehicle = g.id;
            b.pilot = g.pilot.getUUID();
            b.ship = g.ship;
            b.name = g.pilot.getDisplayName();
            b.seen = b.moved = now;
            b.left = left;
            b.set(State.ASKS, now);
            if (isClear(y, b, now)) b.set(State.COMING, now);
            y.queue.remove(g.id);
            return new Answer(b.state == State.COMING, shift(usual, b));
        }
        y.queue.put(g.id, now);
        return new Answer(false, Vec3.ZERO);
    }

    @Nullable
    private static Berth of(UUID vehicle) {
        Berth other = null;
        for (Yard y : YARDS.values()) for (Berth b : y.berths) if (vehicle.equals(b.vehicle)) {
            if (b.state != State.LEAVING) return b;
            other = b;
        }
        return other;
    }

    /** Every tick, also while its pilot is at a dock. @param busy something is being loaded or unloaded */
    public static void stays(ServerLevel level, Guest g, Vec3 stop, Vec3 shift, boolean busy) {
        if (YARDS.isEmpty()) return;
        long now = level.getGameTime();
        Berth b = of(g.id);
        if (b == null || b.state == State.LEAVING && now - b.since > STALE) { // it was there before the yardmaster was, or it was told to go and hasn't
            if (b != null) b.set(State.FREE, now);
            var home = home(level, g.pilot.getOwnerUUID(), stop);
            if (home == null) return;
            BlockPos at = home.getValue().at.offset(BlockPos.containing(shift.add(0.5, 0.5, 0.5)));
            for (Berth o : home.getKey().berths) if (o.at.equals(at) && o.state == State.FREE) b = o;
            if (b == null || b.state != State.FREE) return;
            b.vehicle = g.id;
            b.pilot = g.pilot.getUUID();
            b.ship = g.ship;
            b.name = g.pilot.getDisplayName();
            b.moved = now;
            b.set(State.DOCKED, now);
        }
        b.seen = now;
        b.pilot = g.pilot.getUUID();
        if (b.state == State.ASKS || b.state == State.COMING) {
            b.set(State.DOCKED, now);
            b.moved = now;
        }
        if (busy) b.moved = now;
    }

    /** At a stop, and ready to go but for this. */
    public static boolean holds(ServerLevel level, UUID vehicle) {
        Berth b = YARDS.isEmpty() ? null : of(vehicle);
        if (b == null) return false;
        long now = level.getGameTime();
        Yard yard = YARDS.values().stream().filter(y -> isOpen(level, y) && y.berths.contains(b)).findFirst().orElse(null);
        if (yard == null) return false;
        if (b.state == State.DOCKED && (!b.ship || now - b.moved > QUIET || now - b.since > 20L * CoglingsConfig.YARD_HOLD.get())) b.set(State.DONE, now);
        if (b.state == State.DONE && now - b.wound < 20 && now >= b.wound) return true;
        if (b.state == State.DONE && (isClear(yard, b, now) || now - b.since > UNHEARD)) b.set(State.LEAVING, now);
        return b.state != State.LEAVING;
    }

    /** How many others wait outside before this one may come in. */
    public static int ahead(ServerLevel level, @Nullable UUID owner, UUID vehicle, Vec3 stop) {
        var home = YARDS.isEmpty() ? null : home(level, owner, stop);
        if (home == null) return 0;
        Berth own = home.getKey().berths.stream().filter(b -> vehicle.equals(b.vehicle)).findFirst().orElse(null);
        int n = 0;
        for (Berth b : home.getKey().berths) if (b.state == State.ASKS && b != own && (own == null || b.since < own.since)) n++;
        if (own == null) for (UUID id : home.getKey().queue.keySet()) {
            if (id.equals(vehicle)) break;
            n++;
        }
        return n;
    }

    /** Whether a ship on its way out still has to get past one that waits outside. */
    public static boolean isMeeting(ServerLevel level, UUID ship, Vec3 at) {
        for (Yard y : YARDS.values()) for (Berth b : y.berths) if (ship.equals(b.vehicle) && b.state == State.LEAVING) {
            Vec3 from = Vec3.atCenterOf(b.at), way = at.subtract(from).multiply(1, 0, 1);
            List<UUID> waiting = new ArrayList<>(y.queue.keySet());
            for (Berth o : y.berths) if (o.state == State.ASKS) waiting.add(o.vehicle);
            for (UUID id : waiting) if (Ships.place(level, id) instanceof Vec3 p) {
                Vec3 to = p.subtract(from).multiply(1, 0, 1);
                if (to.length() > way.length() && to.normalize().dot(way.normalize()) > 0.5) return true;
            }
        }
        return false;
    }

    /** On its way. @param off it has left its berth behind. @param clear nobody who wants in has to wait for it any more */
    public static void sails(ServerLevel level, UUID vehicle, boolean off, boolean clear) {
        if (YARDS.isEmpty()) return;
        long now = level.getGameTime();
        for (Yard y : YARDS.values()) for (Berth b : y.berths) if (vehicle.equals(b.vehicle)) {
            b.seen = now;
            b.off = off;
            if (off && clear && b.state != State.ASKS && b.state != State.COMING) b.set(State.FREE, now);
        }
    }

    // ------------------------------------------------------------------------------------------------ for everyone else

    /** Waits outside for a berth, or for the signal. */
    public static boolean isQueued(UUID vehicle) {
        for (Yard y : YARDS.values()) if (y.queue.containsKey(vehicle)) return true;
        return !YARDS.isEmpty() && of(vehicle) instanceof Berth b && b.state == State.ASKS;
    }

    /** A yardmaster gives a hand: what takes this many ticks elsewhere takes less at a berth. */
    public static int quick(int ticks) { return Math.max(1, Math.round(ticks * 100F / (100 + CoglingsConfig.YARD_SPEED.get()))); }

    private static final net.minecraft.resources.ResourceLocation HASTE = net.coglings.Coglings.id("berth");

    /** Those who carry things to or from a vehicle at a berth walk faster. A mob's real speed goes with the square of this. */
    public static void hurries(Cogling c, boolean now) {
        var speed = c.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.MOVEMENT_SPEED);
        if (speed == null || speed.hasModifier(HASTE) == now) return;
        if (!now) speed.removeModifier(HASTE);
        else speed.addTransientModifier(new net.minecraft.world.entity.ai.attributes.AttributeModifier(HASTE, Math.sqrt(1 + CoglingsConfig.YARD_SPEED.get() / 100.0) - 1, net.minecraft.world.entity.ai.attributes.AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));
    }

    /** At a berth, or about to be: its cargo is handled faster there. */
    public static boolean isServed(@Nullable UUID vehicle) {
        return vehicle != null && !YARDS.isEmpty() && of(vehicle) instanceof Berth b && (b.state == State.DOCKED || b.state == State.DONE || b.state == State.COMING && b.left < NEARLY);
    }

    /** Lies at a berth and is being looked after: whatever is to be done for it comes first. */
    public static boolean isDocked(@Nullable UUID vehicle) {
        return vehicle != null && !YARDS.isEmpty() && of(vehicle) instanceof Berth b && b.state == State.DOCKED;
    }

    /** Its vehicle lies at a berth, and it goes on as soon as this one is wound. */
    public static boolean isExpected(Cogling c) {
        if (YARDS.isEmpty()) return false;
        for (Yard y : YARDS.values()) for (Berth b : y.berths) if (b.state == State.DOCKED && c.getUUID().equals(b.pilot)) return true;
        return false;
    }

    /** Whether the crew, or someone ashore, is still carrying things to or from this ship. */
    public static boolean isHandled(ServerLevel level, UUID ship, Vec3 at) {
        return !level.getEntitiesOfClass(Cogling.class, net.minecraft.world.phys.AABB.ofSize(at, 2 * AROUND, 2 * AROUND, 2 * AROUND), o -> {
            if (o.workCard().job() != Job.HAUL || o.isPaused() || o.workCard().points().stream().noneMatch(p -> ship.equals(p.ship().orElse(null)))) return false;
            return switch (o.status()) {
                case WORKING, WALKING -> true;
                default -> false;
            };
        }).isEmpty();
    }
}
