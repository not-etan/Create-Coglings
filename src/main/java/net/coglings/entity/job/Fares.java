package net.coglings.entity.job;

import com.simibubi.create.AllSoundEvents;
import java.util.Collection;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import net.coglings.Specialty;
import net.coglings.Talent;
import net.coglings.card.WorkPoint;
import net.coglings.entity.Cogling;
import net.coglings.entity.Passengers;
import net.coglings.route.Track;
import net.minecraft.core.particles.ItemParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.Vec3;

/**
 * With a Ticket Punch it goes by its passengers, not by the clock: it waits until somebody is aboard, and comes when somebody waits at another stop.
 * The same by boat, by car and by ship; who is aboard, the job says.
 */
public final class Fares {
    static final int EVERY = 5;
    /** Time to get out, and for others to get in, after the last one did; on a ship they have further to walk. How long it honks before it leaves, and how long it then waits for whoever comes running. */
    private static final int OUT = 100, IN = 60, IN_SHIP = 200, HORN = 60, LATE = 300, COMFORT = 60, STANDS = 2;
    /** How near to a stop somebody waits there, and from how far off they still get it. */
    private static final double AT = 6, RUNS = 24;
    private final Cogling c;
    private Set<UUID> aboard = Set.of();
    private boolean passengers, known;
    /** Somebody wants to get out at the next stop. */
    private boolean bell;
    private int settled, horn = -1, stood;
    /** The stop where somebody waits for it, or -1. And the one that it has seen somebody at just now. */
    private double target = -1, seen = -1;
    private final Passengers.Late late = new Passengers.Late();

    Fares(Cogling c) { this.c = c; }

    boolean on() { return c.is(Specialty.TICKET_PUNCH); }

    /** Every few ticks. @param all who rides along, the crew as well @param stopped it stands at a stop */
    void look(ServerLevel level, Collection<? extends LivingEntity> all, boolean stopped) {
        settled += EVERY;
        Set<UUID> now = new HashSet<>();
        passengers = false;
        for (LivingEntity e : all) {
            now.add(e.getUUID());
            passengers |= !(e instanceof Cogling);
            if (known && !aboard.contains(e.getUUID()) && !(e instanceof Cogling)) punch(level, e);
        }
        if (known) for (UUID id : aboard) if (!now.contains(id)) {
            settled = 0;
            if (stopped && c.knows(Talent.HOP_OFF) && level.getEntity(id) instanceof LivingEntity e && e.isAlive()) Passengers.hopsOff(level, e);
        }
        aboard = now;
        known = true;
        if (!stopped && c.knows(Talent.SOFT_SEATS) && c.tickCount % COMFORT < EVERY) Passengers.comfort(level, all);
    }

    private void punch(ServerLevel level, LivingEntity e) {
        settled = 0;
        AllSoundEvents.CONTROLLER_CLICK.playOnServer(level, e.blockPosition(), 1, 1.4F);
        level.sendParticles(new ItemParticleOption(ParticleTypes.ITEM, new ItemStack(Items.PAPER)), e.getX(), e.getY() + 1, e.getZ(), 5, 0.2, 0.2, 0.2, 0.03);
        c.swing(e.blockPosition());
        c.award("step/ferryman");
    }

    /** How near to a stop somebody has to be for it to come. */
    double reach() { return reach(c); }
    /** The same, and nothing for one that doesn't go by its passengers. */
    public static double reach(Cogling c) { return !c.is(Specialty.TICKET_PUNCH) ? 0 : c.knows(Talent.LAST_CALL) ? RUNS : AT; }

    boolean hasPassengers() { return passengers; }

    /** Somebody has pressed jump in their seat, or jumped next to the captain. */
    void ring(ServerLevel level) {
        if (bell || !c.knows(Talent.NON_STOP)) return;
        bell = true;
        AllSoundEvents.DESK_BELL_USE.playOnServer(level, c.blockPosition(), 0.8F, 1.1F);
        level.sendParticles(ParticleTypes.NOTE, c.getX(), c.getY() + c.getBbHeight() + 0.3, c.getZ(), 1, 0, 0, 0, 0);
    }

    /** It has come to a stop. */
    void arrives() {
        bell = false;
        target = seen = -1;
        horn = -1;
        stood = 0;
        late.forget();
    }

    /** Every tick at a stop, once there is nothing else to do. @param here since when it is there */
    boolean waits(ServerLevel level, Track track, double s, Vec3 at, int here, boolean ship, boolean room) {
        if (!passengers) {
            if (target < 0) horn = -1;
            if (here % 20 == 0) {
                double to = isWaited(level, track, s) ? -1 : called(level, track, s, reach());
                stood = to >= 0 && to == seen ? stood + 1 : 0;
                seen = to;
                target = stood >= STANDS ? to : -1;
            }
            if (target < 0) return true;
        } else {
            target = -1;
            if (here < OUT || settled < (ship ? IN_SHIP : IN)) {
                horn = -1;
                return true;
            }
        }
        if (!c.knows(Talent.LAST_CALL) || !room) return false;
        if (horn < 0) {
            horn = here;
            (ship ? AllSoundEvents.WHISTLE_TRAIN_LOW : AllSoundEvents.WHISTLE_HIGH).playOnServer(level, c.blockPosition(), 0.7F, 1);
        }
        if (here % 10 == 0) late.look(level, at, RUNS, aboard);
        return here - horn < HORN || late.comes() && here - horn < LATE;
    }

    /** Which way it sets off: to whoever waits for it, straight away, even if that is back where it came from. */
    int heading(Track track, double s, int dir) { return target < 0 || track.isRound() || Math.abs(target - s) < 0.5 ? dir : target > s ? 1 : -1; }

    /** Whether it goes past this stop. Never past the ends of a way that is no round trip, it has to turn there. */
    boolean passes(ServerLevel level, Track track, double stop, List<WorkPoint> cargo, double reach) {
        int n = track.stopAt(track.wrap(stop));
        if (n < 0 || !track.isRound() && (n == 0 || n == track.stopCount() - 1) || (passengers ? bell || !c.knows(Talent.NON_STOP) : target < 0 || Math.abs(track.stop(stop) - target) < 0.5)) return false;
        Vec3 at = track.at(stop);
        for (WorkPoint p : cargo) if (p.pos().distToCenterSqr(at) < reach * reach) return false;
        return !isWaited(level, track, stop);
    }

    public static void jumps(net.neoforged.neoforge.event.entity.living.LivingEvent.LivingJumpEvent e) { PilotJob.jumps(e); }

    private static boolean isWaited(ServerLevel level, Track track, double stop) {
        Vec3 at = track.at(stop);
        for (Player p : level.players()) if (Passengers.isOnFoot(p) && p.distanceToSqr(at) < AT * AT) return true;
        return false;
    }

    /** The stop at which somebody waits, or -1: the nearest one. Also for a vehicle that is only a note. */
    public static double called(ServerLevel level, Track track, double but, double within) {
        double best = Double.MAX_VALUE, which = -1;
        for (Player p : level.players()) {
            if (!Passengers.isOnFoot(p)) continue;
            double here = p.distanceToSqr(track.at(but));
            for (double stop : track.stops()) {
                double d = Math.abs(stop - but);
                if (track.isRound()) d = Math.min(d, track.length() - d);
                if (d < 0.5 || d >= best || p.distanceToSqr(track.at(stop)) > Math.min(here, within * within)) continue;
                best = d;
                which = stop;
            }
        }
        return which;
    }
}
