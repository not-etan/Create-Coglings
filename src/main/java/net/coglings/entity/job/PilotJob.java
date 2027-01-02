package net.coglings.entity.job;

import com.simibubi.create.AllSoundEvents;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import javax.annotation.Nullable;
import net.coglings.CoglingsConfig;
import net.coglings.Talent;
import net.coglings.card.Job;
import net.coglings.card.WorkCard;
import net.coglings.card.WorkPoint;
import net.coglings.entity.Claims;
import net.coglings.entity.Cogling;
import net.coglings.entity.CoglingStatus;
import net.coglings.entity.Passengers;
import net.coglings.entity.Travel;
import net.coglings.machine.Dial;
import net.coglings.machine.Dials;
import net.coglings.machine.Setting;
import net.coglings.route.Fleet;
import net.coglings.route.Helm;
import net.coglings.route.Order;
import net.coglings.route.Yards;
import net.coglings.ships.Ships;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.event.entity.living.LivingEvent;

/**
 * Takes a ship along a route, with the ship's own controls and nothing else: what it is shown on the card is all it does. Where to steer, the {@link Helm} says.
 * Which end of the ship is the bow it sees by itself, from where the ship goes when it goes ahead.
 */
final class PilotJob extends RouteJob {
    private static final int LOOK = 5, STILL = 200, LONG_STOP = 100, NOTCHES = 32;
    private static final double SLOW = 0.7;

    private final List<Order.Way> ways;
    private final boolean enough;
    /** The first control: whoever has claimed it is the pilot. And the one it steers with, where it stands on the way. */
    private final BlockPos helmAt;
    @Nullable private final BlockPos wheel;
    @Nullable private final Helm helm;
    /** Where the bow is, on the ship itself. */
    @Nullable private Vec3 bow;
    private boolean under, placed;
    /** It is the one who steers; a mate may be on standby. */
    private boolean charge;
    /** Coming to a halt first, whatever is wanted of it, and because of its spring. */
    private boolean halting, low;
    private int stopped, straight;
    /** For how long it has been at a halt on the way with nothing it could do about it; how long its controls have been out of order; how often it got stuck here, and how far from the next stop. */
    private int halted, trouble, fails;
    private double stuckAt;
    /** At this stop every control has been put to rest. */
    private boolean settled;

    PilotJob(Cogling c, WorkCard card) {
        super(c, card, Order.UP.on(card) == null && Order.DOWN.on(card) == null);
        ways = Order.all(card);
        enough = Order.isEnough(card);
        helmAt = work.get(0).pos();
        wheel = Order.LEFT.on(card) instanceof Order.Way w ? w.at().pos() : null;
        helm = track == null ? null : new Helm();
        if (helm != null) {
            helm.rises = Order.UP.on(card) != null;
            helm.sinks = Order.DOWN.on(card) != null;
        }
    }

    @Override protected double place() { return helm == null ? 0 : helm.s; }

    @Override
    public void save(CompoundTag t) {
        if (helm == null || !placed) return;
        helm.save(t);
        saveBerth(t);
        t.putBoolean("Under", under);
        t.putBoolean("Ready", ready);
        t.putBoolean("Told", told);
        t.putInt("Fails", fails);
        t.putDouble("StuckAt", stuckAt);
        if (bow != null) {
            t.putDouble("BowX", bow.x);
            t.putDouble("BowZ", bow.z);
        }
    }

    @Override
    public void load(CompoundTag t) {
        if (helm == null || !t.contains("S")) return;
        helm.load(t);
        loadBerth(t);
        placed = true;
        under = t.getBoolean("Under");
        ready = t.getBoolean("Ready");
        told = t.getBoolean("Told");
        fails = t.getInt("Fails");
        stuckAt = t.getDouble("StuckAt");
        if (t.contains("BowX")) bow = new Vec3(t.getDouble("BowX"), 0, t.getDouble("BowZ"));
        if (under) helm.resume(track);
    }

    /** At a stop with everything switched off, or brought to a halt, or somebody else has the helm. */
    @Override public boolean isAtRest() { return !charge || !placed || (under ? stopped > 0 || aground > 0 && calm : settled) || !isAboard(); }

    /** Also while it is at a dock: the ship stays loaded as long as someone has it in hand. */
    @Override
    public void observe() {
        super.observe();
        if (c.tickCount % 20 != 0 || helm == null || !placed || !isAboard() || !Claims.isFree(level(), helmAt, c.getUUID())) return;
        if (isAtRest() && (c.isCalledOff() || !CoglingsConfig.allows(Job.ROUTE))) return; // off duty, and so is the ship: it is let go after a while
        UUID ship = work.get(0).ship().get(), owner = c.getOwnerUUID();
        if (charge && !under) stays(ship, true, Yards.isHandled(level(), ship, Ships.centre(level(), helmAt)));
        boolean docks = c.status() == CoglingStatus.DOCKED || c.status() == CoglingStatus.WALKING;
        int nap = docks ? 0 : under ? Math.max(aground, halted > STILL && !queues ? 6000 : 0) : nap(hold);
        if (nap > 0) Fleet.rests(level(), ship, owner, card.runsAway(), nap, fares.on() && !under ? track : null, Fares.reach(c));
        else Fleet.sails(level(), ship, owner, card.runsAway(), under, under ? track.at(helm.s + Math.clamp(8 * helm.speed, 48, 128) * helm.dir) : null);
        if (charge) log(ship);
    }

    private void log(UUID ship) {
        CompoundTag t = new CompoundTag();
        save(t);
        t.putInt("Route", card.route().hashCode());
        Fleet.log(level(), ship, t);
    }

    /** A mate goes on from here. This one lets go at once: it may have to wait for its turn at the dock, and nobody should wait for the helm meanwhile. */
    private CoglingStatus handOver(UUID ship) {
        log(ship);
        c.setCrank(null);
        Claims.release(level(), helmAt, c.getUUID());
        charge = false;
        doing = null;
        straight = 0;
        helm.lost();
        handed = c.tickCount;
        return CoglingStatus.STANDBY;
    }

    private int handed = -10_000;

    /** Takes the helm, where the last one left off. */
    private void takeOver(UUID ship) {
        charge = true;
        for (Order.Way w : ways) if (w.order() == Order.LEFT) helm.rudder = Dials.of(level(), w.at().pos(), w.to()) instanceof Dial d && d.isRudder();
        aground = 0; // someone may have freed it meanwhile
        CompoundTag t = Fleet.log(level(), ship);
        if (t != null && t.getInt("Route") == card.route().hashCode()) load(t);
        else if (under) helm.resume(track);
    }

    /** Whether anyone else aboard is still doing something that this ship may be waiting for. */
    private boolean isCrewBusy(UUID ship) {
        for (Cogling o : level().getEntitiesOfClass(Cogling.class, c.getBoundingBox().inflate(48), o -> o != c)) {
            boolean busy = switch (o.status()) {
                case WORKING, WALKING -> true;
                case CRANKING, DOCKED -> hold == Hold.WINDING;
                default -> false;
            };
            if (busy && ship.equals(Ships.under(o))) return true;
        }
        return false;
    }

    /** Someone else with this card who could steer. */
    private boolean hasRelief(UUID ship) {
        return !level().getEntitiesOfClass(Cogling.class, c.getBoundingBox().inflate(48), o -> o != c && o.status() == CoglingStatus.STANDBY && o.workCard().marks() == card.marks() && ship.equals(Ships.under(o)) && o.tension() > o.maxTension() / 2).isEmpty();
    }

    /** Nobody can bring the ship to a halt after this, so every control goes back to rest at once, or it would fly on by itself. */
    @Override
    public void abandon() {
        if (isAtRest()) return;
        Order[] rest = { Order.STOP, Order.STRAIGHT, Order.LEVEL };
        for (int axis = 0; axis < Order.AXES; axis++) for (Map.Entry<Knob, Setting> e : targets(rest, axis).entrySet()) {
            BlockPos pos = e.getKey().pos;
            Setting to = e.getValue();
            net.minecraft.core.Direction side = sideOf(pos);
            Dial dial = Dials.of(level(), pos, to);
            if (dial == null || !ticking(pos) || dial.isHeld(level(), pos)) continue;
            for (int i = 0; i < NOTCHES && !dial.isAt(level(), pos, side, to); i++) {
                Setting now = dial.read(level(), pos, side, to), step = to;
                if (dial.notch() > 0 && now != null && now.row() == to.row()) step = to.withValue(now.value() + Integer.signum(to.value() - now.value()));
                if (!dial.write(level(), pos, side, step, c.hands())) break;
            }
        }
    }

    private boolean isAboard() { return work.get(0).ship().isPresent() && work.get(0).isHere(level()) && work.get(0).ship().get().equals(Ships.under(c)); }

    @Override
    public void interrupt() {
        super.interrupt();
        if (helm != null) helm.lost();
        if (charge) {
            c.setCrank(null);
            Claims.release(level(), helmAt, c.getUUID());
        }
        charge = false;
        doing = null;
        straight = 0;
    }

    // ------------------------------------------------------------------------------------------------ the voyage

    @Override
    public CoglingStatus tick() {
        if (track == null) return CoglingStatus.NOTHING;
        if (!enough) {
            c.setAt(Component.translatable("create_coglings.goggles.order_missing", Order.next(card).title()));
            return CoglingStatus.NOTHING;
        }
        if (!isAboard()) return unreachableOr(CoglingStatus.ADRIFT);
        if (c.tickCount - handed < 100 || !Claims.claim(level(), helmAt, c.getUUID())) { // one at the helm is enough
            charge = false;
            return CoglingStatus.STANDBY;
        }
        UUID ship = work.get(0).ship().get();
        if (!charge) takeOver(ship);
        Vec3 at = Ships.place(level(), ship);
        if (at == null) return CoglingStatus.ADRIFT;
        if (!placed && !begin(at, ship)) return CoglingStatus.STUCK;
        if (fares.on()) passengers(ship);
        if (!under) return stop(ship);

        double share = c.tension() / (double) c.maxTension();
        if (share < CoglingsConfig.LOW_TENSION.get() && c.tickCount % 40 == 0 && c.tickCount - handed > 1200 && hasRelief(ship)) return handOver(ship);
        boolean was = low;
        low = low ? share < 0.3 : share < 0.02 || share < 0.1 && c.tickCount % 40 == 0 && c.knowsDock();
        if (low && !was && !c.knowsDock()) {
            BlockPos p = BlockPos.containing(at);
            tell(Component.translatable("create_coglings.route.ran_down", c.getDisplayName(), p.getX(), p.getY(), p.getZ()));
        }
        double length = Ships.length(level(), ship);
        if (c.tickCount % 10 == 0 && (aground == 0 || queues && halting)) { // also when it got stuck while it waited
            Yards.sails(level(), ship, leg - helm.left > length + 8, !Yards.isMeeting(level(), ship, at));
            if (helm.goal() >= 0 && (halting || !passes())) {
                line = length / 2 + MOST + 4 + (length + 12) * Yards.ahead(level(), c.getOwnerUUID(), ship, track.at(helm.goal()));
                hail(ship, true, helm.goal(), helm.left, line + 46 + 8 * helm.speed);
            }
        }
        boolean queue = queues && helm.left < line + 6 * helm.speed, call = queue || c.isCalledOff() || c.isPaused() || low || !CoglingsConfig.allows(Job.ROUTE);
        if (queue) c.setAt(Component.translatable("create_coglings.goggles.for_berth"));
        if (call != halting) {
            halting = call;
            stopped = halted = 0;
            helm.lost();
            if (!halting) {
                aground = 0;
                helm.resume(track);
            }
        }
        if (stopped > 0) halted++;
        else if (aground == 0) spend(CoglingsConfig.STEER_COST.get());
        if (fails > 0 && c.tickCount % 20 == 0 && stuckAt - helm.left > 32) fails = 0;
        if (c.tickCount % 20 == 0 && aground == 0) tellWay(helm.left);
        if ((c.tickCount + c.getId()) % LOOK == 0) look(ship, at);
        if (under && !halting && c.tickCount % 20 == 0 && (aground == 0 || dry)) {
            boolean empty = isDry();
            if (empty && aground == 0) return aground("no_fuel");
            if (!empty && dry) {
                dry = false;
                aground = Math.min(aground, 1);
                fails = 0;
            }
        }
        if (under && aground > 0 && !halting) {
            if (--aground == 0) helm.resume(track);
            CoglingStatus s = handle(Order.STOP, Order.STRAIGHT, Order.LEVEL);
            calm = s == null || (trouble = hasHands(s) ? 0 : trouble + 1) > 100;
            return s == null ? CoglingStatus.STUCK : s;
        }
        if (halting) {
            CoglingStatus s = handle(Order.STOP, Order.STRAIGHT, Order.LEVEL);
            if (s != null && (trouble = hasHands(s) ? 0 : trouble + 1) > 100) stopped = 1; // it can't do any more for the ship
            if (s == null && stopped == 0 && (helm.speed < SLOW || ++slowing > STILL)) stopped = 1;
            return s != null ? s : CoglingStatus.WATCHING;
        }
        slowing = 0;
        Order go = helm.ahead ? Order.AHEAD : Order.STOP, turn = helm.turn < 0 ? Order.LEFT : helm.turn > 0 ? Order.RIGHT : Order.STRAIGHT, climb = helm.climb > 0 ? Order.UP : helm.climb < 0 ? Order.DOWN : Order.LEVEL;
        if (bow == null) { // it has to get going before it can tell which way it goes
            go = Order.AHEAD;
            turn = Order.STRAIGHT;
            climb = Order.LEVEL;
            if (helm.speed >= 0.3) blind = 0;
            else if (++blind > 900) return aground("no_headway");
        }
        CoglingStatus s = handle(go, turn, climb);
        straight = go == Order.AHEAD && !helm.astern && turn == Order.STRAIGHT && done[0] && done[1] ? straight + 1 : 0;
        BlockPos post = post(go, turn, climb);
        if (s != null || post == null) return s == null ? CoglingStatus.WATCHING : s;
        if (!c.travel().inReach(post) && !c.isPassenger()) return c.travel().isAvoided(post) ? CoglingStatus.WATCHING : switch (c.travel().beside(post, sideOf(post))) { // back to the wheel
            case MOVING -> CoglingStatus.WALKING;
            default -> CoglingStatus.WATCHING;
        };
        c.setCrank(post);
        c.face(post);
        return CoglingStatus.STEERING;
    }

    // ------------------------------------------------------------------------------------------------ passengers

    private static final double PULLS = 14, FAR = 160, NEXT_TO = 5;
    @Override protected Vec3 at() { return work.get(0).ship().isPresent() && Ships.place(level(), work.get(0).ship().get()) instanceof Vec3 p ? p : c.position(); }

    /** With a Ticket Punch: who is on deck, and who wants to be. */
    private void passengers(UUID ship) {
        if (c.tickCount % Fares.EVERY != 0) return;
        Vec3 at = at();
        List<Player> aboard = new ArrayList<>(), ashore = new ArrayList<>();
        for (Player p : level().players()) if (!p.isSpectator() && p.distanceToSqr(at) < FAR * FAR) (ship.equals(Ships.under(p)) ? aboard : ashore).add(p);
        fares.look(level(), aboard, !under);
        if (!under || !c.knows(Talent.CATCH_A_RIDE) || ashore.isEmpty() || !(Ships.bounds(level(), ship) instanceof AABB hull)) return;
        for (Player p : ashore) {
            Vec3 eye = p.getEyePosition(), side = new Vec3(Math.clamp(eye.x, hull.minX, hull.maxX), Math.clamp(eye.y, hull.minY, hull.maxY), Math.clamp(eye.z, hull.minZ, hull.maxZ));
            if (!Passengers.beckons(p, side.distanceToSqr(eye) < 1 ? hull.getCenter() : side, PULLS)) continue;
            net.coglings.entity.Toss.show(c, p.blockPosition(), net.minecraft.world.item.Items.LEAD.getDefaultInstance(), true);
            p.teleportTo(c.getX(), c.getY() + 0.1, c.getZ());
            p.setDeltaMovement(Vec3.ZERO);
            p.fallDistance = 0;
            p.hurtMarked = true;
            Passengers.catches(level(), p);
            return;
        }
    }

    @Override
    protected boolean hasPassengers() {
        UUID ship = work.get(0).ship().orElse(null);
        for (Player p : level().players()) if (ship != null && !p.isSpectator() && ship.equals(Ships.under(p))) return true;
        return false;
    }

    /** Whoever jumps next to the captain wants to get out at the next stop. */
    public static void jumps(LivingEvent.LivingJumpEvent e) {
        if (!(e.getEntity() instanceof ServerPlayer p) || !Ships.exist() || !(Ships.under(p) instanceof UUID ship)) return;
        for (Cogling o : p.serverLevel().getEntitiesOfClass(Cogling.class, p.getBoundingBox().inflate(NEXT_TO), o -> o.knows(Talent.NON_STOP) && ship.equals(Ships.under(o)))) if (o.workJob() instanceof PilotJob j) j.fares.ring(p.serverLevel());
    }

    /** Nobody gets in or out at the next stop: on to the one after it, if there is winding enough. */
    private boolean passes() {
        if (!fares.on() || helm.goal() < 0 || !fares.passes(level(), track, helm.goal(), List.of(), 0)) return false;
        double more = track.toNextStop(helm.goal(), helm.dir);
        if (more < 1 || c.tension() + c.packs().turns() < 1.15 * 20 * (helm.left + more) / Math.max(2, 0.6 * helm.top()) * CoglingsConfig.STEER_COST.get()) return false;
        if (helm.left < helm.near) {
            helm.passes(track);
            leg += more;
        }
        return true;
    }

    /** Where it has to stay: at keys that are to be held down, otherwise at the wheel. */
    @Nullable
    private BlockPos post(Order... now) {
        for (Order.Way w : ways) if (!w.order().isRest() && w.order() == now[w.order().axis] && isKey(w)) return w.at().pos();
        return wheel;
    }

    private boolean isKey(Order.Way w) { return Dials.of(level(), w.at().pos(), w.to()) instanceof Dial d && d.released(w.to()) != null; }
    private static boolean hasHands(CoglingStatus s) { return s == CoglingStatus.WALKING || s == CoglingStatus.STEERING || s == CoglingStatus.YIELDING; }

    /** The longest swing over to another berth, and how long the way from the last stop to the next one is. */
    private static final double MOST = 64;
    private double leg = 1e6;
    /** How far from the next stop it waits when it has to, behind those that came before it. */
    private double line = 1e6, waits;

    /** To the right, by a ship's width, if there is room. */
    @Override
    protected boolean pullOver(double stop) {
        double place = track.wrap(stop - helm.dir * line);
        if (aside && Math.abs(place - waits) < 2) return true;
        UUID ship = work.get(0).ship().get();
        net.minecraft.world.phys.AABB room = Ships.bounds(level(), ship);
        Vec3 at = Ships.place(level(), ship);
        double way = helm.left - line, flat = flat() + 8 + (aside ? Math.max(0, way) : 0), swing = Math.min(aside ? line - flat : way - flat(), MOST);
        if (room == null || at == null || swing < 16) return aside;
        Vec3 to = track.at(track.wrap(place + helm.dir * 2)).subtract(track.at(track.wrap(place - helm.dir * 2))).multiply(1, 0, 1).normalize();
        Vec3 by = new Vec3(-to.z, 0, to.x).scale(Ships.beam(level(), ship) + 4);
        if (by.lengthSqr() < 1 || !level().noBlockCollision(null, room.move(usualAt(place).add(by).subtract(at)).deflate(1))) return false;
        swerve(place, by, flat, swing);
        waits = place;
        return true;
    }

    @Override protected double flat() { return Ships.length(level(), work.get(0).ship().get()) / 2 + 2; }
    @Override protected double swing(Vec3 by) { return Math.clamp(Math.max(2 * flat(), 2 * by.length()), 16, MOST); }

    /** With the room that the ship takes now, at some places on the way there. */
    @Override
    protected boolean isBlocked(net.coglings.route.Track way, double stop, boolean asUsual) {
        UUID ship = work.get(0).ship().get();
        net.minecraft.world.phys.AABB room = Ships.bounds(level(), ship);
        Vec3 at = Ships.place(level(), ship);
        if (room == null || at == null) return true;
        if (Ships.isShipIn(level(), room.move(way.at(stop).subtract(at)).deflate(1), ship)) return true;
        if (asUsual) return false;
        double far = flat() + MOST;
        if (isCramped(way, stop, 2 * far)) return true;
        for (double d = -far; d <= far; d += Math.max(4, flat())) if ((track.isRound() || stop + d >= 0 && stop + d <= track.length()) && !level().noBlockCollision(null, room.move(way.at(stop + d).subtract(at)).deflate(1))) return true;
        return !level().noBlockCollision(null, room.move(way.at(stop).subtract(at)).deflate(1));
    }

    private int slowing, blind, aground;
    /** Stuck for want of fuel: it goes on as soon as there is some. */
    private boolean dry;
    /** While it waits because the ship is stuck: everything is switched off, so it can do something else as well. */
    private boolean calm;
    @Nullable private Vec3 was, run;

    /** The first time: where on the route the ship is. */
    private boolean begin(Vec3 at, UUID ship) {
        helm.s = track.nearest(at);
        double off = track.offLine(at, helm.s);
        if (off > 64 + Ships.length(level(), ship)) {
            c.setAt(Component.translatable("create_coglings.goggles.off_route"));
            return false;
        }
        placed = true;
        under = settled = false;
        ready = true; // between two stops it sets off like from one: when it may, and with enough winding
        for (int d : new int[] {1, -1}) {
            double n = track.toNextStop(track.wrap(helm.s - 0.6 * d), d);
            if (n - 0.6 < Math.max(16, Ships.length(level(), ship))) {
                helm.s = track.wrap(helm.s + (n - 0.6) * d);
                ready = false;
                break;
            }
        }
        return true;
    }

    /** A few times a second. */
    private void look(UUID ship, Vec3 at) {
        double dt = LOOK / 20.0;
        Vec3 v = was == null ? Vec3.ZERO : at.subtract(was).scale(1 / dt);
        was = at;
        double fast = v.horizontalDistance();
        boolean runs = straight > (bow == null ? 40 : 20) && Math.abs(helm.spin) < 4;
        if (!runs) run = null;
        else if (run == null) run = at;
        Vec3 way = runs && fast > 1.5 ? v : runs && at.subtract(run).horizontalDistance() > 4 ? at.subtract(run) : null; // a slow ship shows it only over some distance
        if (way != null) {
            run = at;
            double l = way.horizontalDistance();
            Vec3 on = Ships.turnedBack(level(), helmAt, new Vec3(way.x / l, 0, way.z / l)), flat = new Vec3(on.x, 0, on.z).normalize();
            if (flat.lengthSqr() > 0.5) {
                boolean first = bow == null;
                Vec3 mixed = first ? flat : bow.scale(0.97).add(flat.scale(0.03));
                bow = mixed.lengthSqr() < 0.1 ? flat : mixed.normalize(); // gliding sideways after a turn says little, going the other way round for long says a lot
                if (first) helm.resume(track);
            }
        }
        if (bow == null) {
            helm.speed = fast;
            return;
        }
        boolean stuck = helm.isAground();
        helm.look(track, at, Ships.yaw(level(), helmAt, bow), Ships.length(level(), ship), dt);
        if (helm.isAground() && !stuck) aground("ship_stuck");
        if (helm.hasArrived() && !halting) {
            under = settled = ready = told = false;
            fares.arrives();
            here = idle = trouble = fails = 0;
            hold = null;
            AllSoundEvents.CONFIRM.playFrom(c, 0.3F, 1.2F);
            c.award("route");
            c.service().add(net.coglings.card.Job.ROUTE, 1);
        }
    }

    /** No fuel for the ship's engine. */
    private boolean isDry() {
        for (Order.Way w : ways) if (Dials.of(level(), w.at().pos(), w.to()) instanceof Dial d && d.isSpent(level(), w.at().pos())) return true;
        return false;
    }

    private CoglingStatus aground(String why) {
        dry = isDry();
        if (dry) why = "no_fuel";
        aground = patience(fails);
        calm = false;
        blind = trouble = 0;
        stuckAt = helm.left;
        c.setAt(Component.translatable("create_coglings.goggles." + why));
        if (fails++ == 0) tell(Component.translatable("create_coglings.route." + (dry ? "no_fuel" : "stuck"), c.getDisplayName(), place(c.position())));
        return CoglingStatus.STUCK;
    }

    // ------------------------------------------------------------------------------------------------ at a stop

    /** For how long it has waited for its divers, who have been called back. */
    private static final int RECALL = 300;
    private int waitedFor;

    private CoglingStatus stop(UUID ship) {
        CoglingStatus s = handle(Order.STOP, Order.STRAIGHT, Order.LEVEL);
        helm.lost();
        trouble = s == null ? 0 : hasHands(s) && trouble == 0 ? 0 : trouble + 1;
        if (s == null || trouble > 100) settled = true;
        double next = track.toNextStop(helm.s, track.turn(helm.s, helm.dir));
        if (trouble > 0) { // a lever is gone, or behind a wall: it stays here, and nobody has to keep the place loaded for that
            here++;
            idle = trouble;
            hold = Hold.CONTROLS;
            if (trouble > 100 && !told) {
                tell(Component.translatable("create_coglings.route.controls", c.getDisplayName(), stopName(), place(c.position())));
                told = true;
            }
        } else hold = reason(s != null, ship, true, 20 * next / Math.max(2, 0.6 * helm.top()), CoglingsConfig.STEER_COST.get());
        if (hold == Hold.WINDING && c.tickCount % 40 == 0 && hasRelief(ship)) return handOver(ship); // a mate has enough left
        if ((hold == Hold.SIGNAL || hold == Hold.WINDING) && here % 20 == 0 && here < 12000 && isCrewBusy(ship)) idle = 0;
        if (hold == null && waitedFor < RECALL && net.coglings.entity.Dive.recall(level(), ship) > 0) {
            if (waitedFor++ % 40 == 0 && waitedFor < 100) level().playSound(null, c.blockPosition(), net.minecraft.sounds.SoundEvents.BELL_BLOCK, net.minecraft.sounds.SoundSource.NEUTRAL, 1, 1.2F);
            hold = Hold.DIVERS;
        }
        if (hold == null) {
            waitedFor = 0;
            under = next > 0.01;
            if (!under) return CoglingStatus.NOTHING;
            if (fares.on()) helm.dir = fares.heading(track, helm.s, helm.dir);
            go();
            helm.depart(track, quay(ship));
            leg = track.toNextStop(helm.s, helm.dir);
            was = null;
            return CoglingStatus.STEERING;
        }
        if (here % 20 == 1) tellStop(hold);
        return s != null ? s : hold == Hold.SIGNAL || hold == Hold.PASSENGER ? CoglingStatus.WATCHING : CoglingStatus.RESTING;
    }

    /** Which way the land is that the ship lies at: where most of what it could run into is, on its own height. Null if it lies free. */
    @Nullable
    private Vec3 quay(UUID ship) {
        net.minecraft.world.phys.AABB b = Ships.bounds(level(), ship);
        if (b == null) return null;
        Vec3 mid = b.getCenter();
        double reach = Math.min(40, Ships.length(level(), ship) / 2 + 6), x = 0, z = 0;
        int n = 0, step = reach > 16 ? 2 : 1;
        BlockPos.MutableBlockPos p = new BlockPos.MutableBlockPos();
        for (double dx = -reach; dx <= reach; dx += step) for (double dz = -reach; dz <= reach; dz += step) {
            double d = Math.hypot(dx, dz);
            if (d > reach || d < 1) continue;
            for (int y = Mth.floor(b.minY + 0.5), end = Math.min(y + 12, Mth.floor(b.maxY)); y <= end; y++) {
                p.set(mid.x + dx, y, mid.z + dz);
                if (!level().isLoaded(p) || !level().getBlockState(p).blocksMotion()) continue;
                x += dx / d;
                z += dz / d;
                n++;
                break;
            }
        }
        return n == 0 ? null : new Vec3(x / n, 0, z / n);
    }

    // ------------------------------------------------------------------------------------------------ hands on the controls

    /** One control, and what it should be at. */
    private record Knob(BlockPos pos, int box) {}
    @Nullable private Knob doing;
    private int pace, refused;
    /** What it does until then. */
    @Nullable private CoglingStatus until;
    private boolean aft;
    private final Order[] last = new Order[Order.AXES];
    private final boolean[] done = new boolean[Order.AXES];

    /** Puts every control where it belongs for these three orders, one after the other. Null when all of them are. */
    @Nullable
    private CoglingStatus handle(Order go, Order turn, Order climb) {
        Order[] want = {go, turn, climb};
        for (int i = 0; i < want.length; i++) if (last[i] != want[i]) {
            last[i] = want[i];
            done[i] = false;
        }
        if (aft != helm.astern) {
            aft = helm.astern;
            done[0] = done[1] = false;
        }
        if (pace > 0) {
            pace--;
            return until;
        }
        if (doing == null && done[0] && done[1] && done[2] && c.tickCount % 20 != 0) return null; // someone may have touched them: once a second will do
        // the course first, it can't wait
        for (int axis : new int[] {1, 0, 2}) {
            for (Map.Entry<Knob, Setting> k : targets(want, axis).entrySet()) {
                CoglingStatus s = put(k.getKey(), sideOf(k.getKey().pos), k.getValue());
                if (s != null) {
                    done[axis] = false;
                    return s;
                }
            }
            if (!done[axis]) {
                done[axis] = true;
                helm.answered(axis == 1, axis == 0, axis == 2);
            }
        }
        doing = null;
        c.setCrank(null);
        return null;
    }

    private net.minecraft.core.Direction sideOf(BlockPos pos) {
        WorkPoint p = card.pointAt(pos);
        return p == null ? net.minecraft.core.Direction.UP : p.side();
    }

    /** For one of the three: its control at the setting that was shown, and the others that are about the same thing back at rest. */
    private Map<Knob, Setting> targets(Order[] want, int axis) {
        Map<Knob, Setting> m = new LinkedHashMap<>();
        for (Order.Way w : ways) if (w.order().axis == axis) {
            Knob k = new Knob(w.at().pos(), w.to().box());
            if (!m.containsKey(k)) m.put(k, at(k, want));
        }
        return m;
    }

    /** Where this control belongs, with all three orders in mind: keys on one keyboard are held together. */
    private Setting at(Knob k, Order[] want) {
        Dial dial = Dials.of(level(), k.pos, Setting.inBox(k.box, 0, 0));
        List<Setting> all = new ArrayList<>();
        Setting rest = null, any = null;
        for (Order.Way w : ways) if (w.at().pos().equals(k.pos) && w.to().box() == k.box) {
            any = w.to();
            if (w.order() == want[w.order().axis]) all.add(w.to());
            if (w.order().isRest()) rest = w.to();
            else if (rest == null && dial != null) rest = dial.opposite(w.to());
        }
        if (all.isEmpty()) return rest != null ? rest : any == null ? Setting.inBox(k.box, 0, 0) : any.withValue(0);
        Setting s = all.get(0);
        for (Setting o : all) if (dial != null && dial.both(s, o) instanceof Setting b) s = b;
        else if (!o.equals(s) && isRest(s, k, want)) s = o; // a wheel that is also the throttle: whatever isn't at rest wins
        if (under && helm.astern && want[0] == Order.AHEAD && dial != null) s = dial.astern(s);
        if (!under && settled && here > LONG_STOP && dial != null && dial.ashore(s) instanceof Setting off) return off;
        return s;
    }

    private boolean isRest(Setting s, Knob k, Order[] want) {
        for (Order.Way w : ways) if (w.at().pos().equals(k.pos) && w.to().equals(s) && w.order() == want[w.order().axis] && !w.order().isRest()) return false;
        return true;
    }

    /** Null when it is there. */
    @Nullable
    private CoglingStatus put(Knob k, net.minecraft.core.Direction side, Setting to) {
        Dial dial = Dials.of(level(), k.pos, to);
        if (dial == null || !ticking(k.pos)) return unreachableOr(CoglingStatus.GONE);
        if (dial.isAt(level(), k.pos, side, to)) {
            if (k.equals(doing)) {
                if (dial.isBusy(level(), k.pos)) { // the wheel is still on its way
                    c.setCrank(k.pos);
                    return CoglingStatus.STEERING;
                }
                doing = null;
                refused = 0;
            }
            return null;
        }
        if (dial.isHeld(level(), k.pos)) { // a player has the helm
            helm.lost();
            pace = LOOK;
            return until = CoglingStatus.YIELDING;
        }
        boolean keys = dial.released(to) != null; // those have to be held, so it stays close
        if (c.travel().isAvoided(k.pos) && c.travel().seenFrom(k.pos).distanceToSqr(Vec3.atCenterOf(k.pos)) > 3.7 * 3.7) return CoglingStatus.UNREACHABLE; // looking for a way every tick would cost the server a lot
        switch (keys ? c.travel().beside(k.pos, side) : c.travel().upTo(k.pos)) {
            case MOVING -> { return CoglingStatus.WALKING; }
            case FAILED -> { return CoglingStatus.UNREACHABLE; }
            case ARRIVED -> { }
        }
        c.setCrank(k.pos);
        c.face(k.pos);
        Setting now = dial.read(level(), k.pos, side, to), step = to;
        if (dial.notch() > 0 && now != null && now.row() == to.row()) step = to.withValue(now.value() + Integer.signum(to.value() - now.value()));
        if (!k.equals(doing)) c.act(k.pos);
        doing = k;
        boolean moved = dial.write(level(), k.pos, side, step, c.hands());
        if (!moved && !dial.isAt(level(), k.pos, side, to) && ++refused > 20) {
            refused = 0;
            doing = null;
            pace = 100;
            c.setAt(Component.translatable("create_coglings.goggles.control_stuck", dial.name(level(), k.pos, side, to)));
            return until = CoglingStatus.STUCK;
        }
        pace = Math.max(0, dial.notch() - 1);
        return until = CoglingStatus.STEERING;
    }
}
