package net.coglings.entity.job;

import com.simibubi.create.AllSoundEvents;
import com.simibubi.create.content.logistics.filter.FilterItemStack;
import java.util.List;
import java.util.UUID;
import javax.annotation.Nullable;
import net.coglings.CoglingsConfig;
import net.coglings.card.Job;
import net.coglings.card.PointMode;
import net.coglings.card.WorkCard;
import net.coglings.card.WorkPoint;
import net.coglings.entity.Cogling;
import net.coglings.entity.CoglingStatus;
import net.coglings.entity.ItemPort;
import net.coglings.route.Cars;
import net.coglings.route.Fleet;
import net.coglings.route.Track;
import net.coglings.ships.Ships;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.animal.Animal;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.items.IItemHandler;
import net.neoforged.neoforge.items.ItemHandlerHelper;

/**
 * Drives a car along a route. The way is known, so nothing has to be searched for: it steers for a point some way ahead on the line, slows down for bends, stops for whoever stands in the
 * way, and backs out when it gets stuck. At a stop it loads and unloads without getting out, and gets out for a Winding Dock.
 * Where nobody is near, the car goes on as a note in the {@link Fleet}.
 */
final class DriveJob extends RouteJob implements Fleet.Driver {
    private static final int FIND = 24, LOOK = 4, TOSS_EVERY = 10, OUT = 50, LONGEST = 6000;
    private static final double GENTLE = 0.04, CREEP = 0.12;

    @Nullable private UUID car;
    private double s, left, usual = 0.45;
    private int dir = 1;
    private boolean under, placed;
    private final FilterItemStack filter;
    private final List<WorkPoint> sources;

    DriveJob(Cogling c, WorkCard card) {
        super(c, card, false);
        filter = CardFilter.of(card);
        sources = card.points(PointMode.TAKE);
    }

    // ------------------------------------------------------------------------------------------------ what the fleet asks

    @Override public Cogling who() { return c; }
    @Override public boolean isStopped() { return !under && (outside > 0 || nap(hold) == 0); }
    @Override public int nap() { return under ? aground : nap(hold); }
    @Override public double s() { return s; }
    @Override public double left() { return under ? left : 0; }
    @Override public int dir() { return dir; }
    @Override public double speed() { return usual; }
    @Override public Track track() { return track; }
    @Override protected double place() { return s; }

    @Override
    public void save(CompoundTag t) {
        if (!placed) return;
        t.putDouble("S", s);
        t.putDouble("Left", under ? left : 0);
        t.putDouble("Usual", usual);
        t.putInt("Dir", dir);
        t.putBoolean("Ready", ready);
        t.putBoolean("Loading", loading && !under);
        t.putBoolean("Told", told);
        t.putInt("Fails", fails);
        if (car != null) t.putUUID("Car", car);
    }

    @Override
    public void load(CompoundTag t) {
        if (track == null || !t.contains("S")) return;
        placed = true;
        s = track.wrap(t.getDouble("S"));
        left = t.getDouble("Left");
        under = left > 0.01;
        usual = Math.clamp(t.getDouble("Usual"), 0.1, 2);
        dir = t.getInt("Dir") < 0 ? -1 : 1;
        ready = t.getBoolean("Ready");
        loading = t.getBoolean("Loading");
        told = t.getBoolean("Told");
        fails = t.getInt("Fails");
        car = t.hasUUID("Car") ? t.getUUID("Car") : null;
        fresh();
    }

    /** Stops, whatever the reason; asked again every tick as long as there is one. */
    @Override
    public void interrupt() {
        super.interrupt();
        Entity v = c.getVehicle();
        if (Cars.isCar(v) && v.getFirstPassenger() == c) Cars.park(v);
        aboard = false;
    }

    private int steered = -1;
    /** Whether it had its hands on the wheel in this tick. */
    @Override public boolean steers() { return steered == c.tickCount; }

    /** For how long it has been out of its car at a stop. */
    private int outside;

    /** Also while it is at a dock: the car stays, and so does everything around it. */
    @Override
    public void observe() {
        super.observe();
        if (c.isPassenger() || !placed || under || car == null || c.isCalledOff() || !mayDrive() || !CoglingsConfig.allows(Job.ROUTE)) {
            outside = 0;
            return;
        }
        if (++outside > LONGEST) { // it doesn't get back in: nobody has to keep the place loaded for that
            if (outside == LONGEST + 1) tell(Component.translatable("create_coglings.route.stuck", c.getDisplayName(), place(c.position())));
            return;
        }
        if (level().getEntity(car) instanceof Entity v && Cars.isCar(v)) Fleet.drives(level(), v, this);
    }

    // ------------------------------------------------------------------------------------------------ getting in

    @Override
    public CoglingStatus tick() {
        if (track == null) return CoglingStatus.NOTHING;
        if (!Cars.exist() || !mayDrive()) return CoglingStatus.UNFIT;
        Entity v = c.getVehicle();
        if (!Cars.isCar(v)) return board();
        if (v.getFirstPassenger() != c) { // someone took the wheel
            placed = aboard = false;
            return CoglingStatus.RIDING;
        }
        steered = c.tickCount;
        aboard = true;
        out = 0;
        if (!v.getUUID().equals(car) || !placed || lost && c.tickCount % 20 == 0) locate(v);
        if (lost) return offRoute(v);
        Fleet.drives(level(), v, this);
        return under ? drive(v) : stop(v);
    }

    /** Too far away to go there across country. */
    private CoglingStatus offRoute(Entity v) {
        Cars.park(v);
        c.setAt(Component.translatable("create_coglings.goggles.off_route"));
        return CoglingStatus.STUCK;
    }

    private int out, seek, pushed, seats;
    /** At the wheel until just now; and nowhere near its route. */
    private boolean aboard, lost;

    private CoglingStatus board() {
        if (aboard) { // it didn't get out by itself: a player wants the car
            aboard = false;
            pushed = 100;
        }
        if (pushed > 0) {
            pushed--;
            return CoglingStatus.RESTING;
        }
        Entity v = car == null ? null : level().getEntity(car);
        if (!Cars.isCar(v) || !isFree(v)) {
            if (seek-- > 0 || Cars.isCar(v) && placed) return waiting("no_car"); // its own car is only taken for now
            seek = 40;
            v = nearestCar();
            car = v == null ? null : v.getUUID();
            if (v == null) return waiting("no_car");
        }
        if (out > 0 && --out > 0 && (c.tension() < 0.7 * c.maxTension() || wantsFull())) return CoglingStatus.RESTING; // got out for a dock: that comes first
        if (c.travel().isAvoided(v.blockPosition()) && v.distanceToSqr(c) > 2.6 * 2.6) return waiting("no_car");
        switch (c.travel().near(v.blockPosition(), 2.6)) {
            case MOVING -> { return CoglingStatus.WALKING; }
            case FAILED -> { return waiting("no_car"); }
            case ARRIVED -> { }
        }
        // cars take in every animal that touches them: whoever has made themselves at home gets a seat behind the driver, if there is one
        List<Entity> others = List.copyOf(v.getPassengers());
        others.forEach(Entity::stopRiding);
        if (!c.startRiding(v, true)) return waiting("no_car");
        for (Entity o : others) if (v.getPassengers().size() < seats) o.startRiding(v, true);
        if (c.getOwnerUUID() != null) v.getPersistentData().putUUID(Cars.DRIVER, c.getOwnerUUID());
        c.playSound(net.minecraft.sounds.SoundEvents.ARMOR_EQUIP_IRON.value(), 0.5F, 1.4F);
        return CoglingStatus.WORKING;
    }

    /** Nobody at the wheel, or an animal that strayed in, or in its own car only someone who has no business there. */
    private boolean isFree(Entity v) {
        Entity at = v.getFirstPassenger();
        return at == null || at instanceof Animal || placed && v.getUUID().equals(car) && !(at instanceof Player) && !(at instanceof Cogling && Fleet.isTaken(level(), v, c));
    }

    /** Not one that somebody else's Cogling drives, and nothing that is protected from them. */
    private boolean mayTake(Entity v) {
        if (Fleet.isTaken(level(), v, c)) return false;
        if (v.getPersistentData().hasUUID(Cars.DRIVER)) return v.getPersistentData().getUUID(Cars.DRIVER).equals(c.getOwnerUUID());
        if (net.neoforged.neoforge.common.CommonHooks.onInteractEntity(c.hands(), v, InteractionHand.MAIN_HAND) == null) return true;
        c.travel().avoid(v.blockPosition());
        return false;
    }

    private CoglingStatus waiting(String why) {
        c.setAt(Component.translatable("create_coglings.goggles." + why));
        return CoglingStatus.NOTHING;
    }

    @Nullable
    private Entity nearestCar() {
        List<Entity> all = new java.util.ArrayList<>(level().getEntities(c, c.getBoundingBox().inflate(FIND, 8, FIND), e -> Cars.isCar(e) && isFree(e) && !c.travel().isAvoided(e.blockPosition())));
        all.removeIf(e -> track.offLine(e.position(), track.nearest(e.position())) >= FIND);
        all.sort(java.util.Comparator.comparingDouble(e -> e.distanceToSqr(c)));
        for (Entity e : all) if (mayTake(e)) return e;
        return null;
    }

    /** Where on the route this car is. */
    private void locate(Entity v) {
        Vec3 p = v.position();
        double known = placed ? track.nearest(p, track.wrap(s - 24), 48, 1) : -1;
        boolean near = known >= 0 && track.offLine(p, known) < 12;
        s = near ? known : track.nearest(p);
        car = v.getUUID();
        placed = true;
        double off = track.offLine(p, s);
        lost = off > 2 * FIND;
        if (near && under) left = Math.max(0.5, track.toNextStop(s, dir));
        else { // between two stops it sets off like from one: when it may, and with enough winding
            double stop = off < 12 ? nearStop() : -1;
            if (stop >= 0) s = stop;
            under = false;
            ready = stop < 0;
            loading = false;
            here = idle = 0;
            hold = null;
        }
        fresh();
    }

    /** The stop it is at, or -1. */
    private double nearStop() {
        for (int d : new int[] {1, -1}) {
            double n = track.toNextStop(track.wrap(s - 0.6 * d), d);
            if (n < 8) return track.wrap(s + (n - 0.6) * d);
        }
        return -1;
    }

    // ------------------------------------------------------------------------------------------------ at a stop

    private int tossIn;
    private boolean loading, wound, tired;

    private CoglingStatus stop(Entity v) {
        Cars.park(v);
        boolean busy = false;
        if (tired && c.tension() >= 0.05 * c.maxTension()) idle = 0; // on with the cargo
        tired = c.tension() < 0.05 * c.maxTension(); // tossing things is work, too, and nobody would find it here with its spring run down
        if (tossIn > 0) {
            tossIn--;
            busy = true;
        } else if (!tired && track.stopAt(s) >= 0 && Cars.speed(v) < 0.05 && (idle < 20 || here % 20 == 0)) busy = cargo(v); // then once a second will do
        if (hold == Hold.WINDING && here % 200 == 0) wound = false;
        if (!busy && !wound && (c.tension() < 0.7 * c.maxTension() || hold == Hold.WINDING) && here % 40 == 20 && c.knowsDock()) {
            wound = true;
            aboard = false;
            out = OUT;
            seats = v.getPassengers().size();
            Cars.letGo(c);
            c.stopRiding();
            return CoglingStatus.RESTING;
        }
        double next = track.toNextStop(s, track.turn(s, dir));
        hold = reason(busy, v.getUUID(), false, next / usual, CoglingsConfig.DRIVE_COST.get());
        if (hold == null) {
            dir = track.turn(s, dir);
            left = next;
            under = left > 0.01;
            go();
            loading = wound = false;
            fresh();
            return under ? CoglingStatus.DRIVING : CoglingStatus.NOTHING;
        }
        if (here % 20 == 1) tellStop(hold);
        return switch (hold) {
            case BUSY -> CoglingStatus.WORKING;
            case SIGNAL -> CoglingStatus.WATCHING;
            default -> CoglingStatus.RESTING;
        };
    }

    /** First everything that is meant for this stop goes out, then everything that is waiting here comes in. True as long as something moved. */
    private boolean cargo(Entity v) {
        IItemHandler hold = Cars.hold(v);
        if (hold == null) hold = new Arms(c);
        if (!loading) {
            if (unload(v, hold) || c.isCarrying() && !(hold instanceof Arms) && unload(v, new Arms(c))) return true;
            loading = true;
        }
        return load(v, hold);
    }

    private boolean inThrow(Entity v, WorkPoint p) {
        double r = CoglingsConfig.TOSS.get() + 2;
        return ticking(p.pos()) && p.isHere(level()) && Ships.centre(level(), p.pos()).distanceToSqr(v.position()) <= r * r;
    }

    private boolean unload(Entity v, IItemHandler hold) {
        for (WorkPoint p : deposits) if (inThrow(v, p) && c.port(p) instanceof ItemPort port) for (int i = 0; i < hold.getSlots(); i++) {
            ItemStack seen = hold.extractItem(i, c.loadLimit(), true);
            if (seen.isEmpty() || !filter.test(level(), seen)) continue;
            int fits = seen.getCount() - port.insert(seen, true).getCount();
            if (fits <= 0) continue;
            ItemStack got = hold.extractItem(i, fits, false);
            if (got.isEmpty()) continue;
            ItemStack shown = got.copy();
            keep(hold, port.insert(got, back -> keep(p, back)));
            tossed(p, shown, false);
            return true;
        }
        return false;
    }

    private boolean load(Entity v, IItemHandler hold) {
        for (WorkPoint p : sources) if (inThrow(v, p) && c.port(p) instanceof ItemPort port) for (int i = 0; i < port.slots(); i++) {
            ItemStack seen = port.peek(i, c.loadLimit());
            if (seen.isEmpty() || !filter.test(level(), seen)) continue;
            int fits = seen.getCount() - fill(hold, seen.copy(), true).getCount();
            if (fits <= 0) continue;
            ItemStack got = port.take(i, fits);
            if (got.isEmpty()) continue;
            ItemStack shown = got.copy();
            keep(p, fill(hold, got, false));
            tossed(p, shown, true);
            return true;
        }
        return false;
    }

    private void tossed(WorkPoint p, ItemStack what, boolean back) {
        c.toss(p.pos(), what, back);
        tossIn = TOSS_EVERY;
    }

    /** What didn't fit after all goes back where it came from, or falls at its feet. */
    private void keep(IItemHandler hold, ItemStack rest) {
        rest = fill(hold, rest, false);
        if (!rest.isEmpty()) c.spawnAtLocation(rest);
    }

    private void keep(WorkPoint p, ItemStack rest) {
        if (!rest.isEmpty() && c.port(p) instanceof ItemPort port) rest = port.insert(rest, false);
        if (!rest.isEmpty()) c.spawnAtLocation(rest);
    }

    /** Arms have no slots to choose from: what there is room for, there is room for once. */
    private static ItemStack fill(IItemHandler hold, ItemStack s, boolean simulate) { return hold instanceof Arms a ? a.insertItem(0, s, simulate) : ItemHandlerHelper.insertItemStacked(hold, s, simulate); }

    /** For a car without a chest: what the driver can hold on to. */
    private record Arms(Cogling c) implements IItemHandler {
        @Override public int getSlots() { return c.load().getContainerSize(); }
        @Override public ItemStack getStackInSlot(int i) { return c.load().getItem(i); }
        @Override public int getSlotLimit(int i) { return c.loadLimit(); }
        @Override public boolean isItemValid(int i, ItemStack s) { return true; }

        @Override
        public ItemStack insertItem(int i, ItemStack s, boolean simulate) {
            if (i != 0 || s.isEmpty()) return s; // all of them at once
            return simulate ? s.copyWithCount(s.getCount() - Math.min(s.getCount(), c.roomFor(s))) : c.pickUp(s);
        }

        @Override
        public ItemStack extractItem(int i, int n, boolean simulate) {
            ItemStack s = getStackInSlot(i);
            if (simulate || s.isEmpty()) return s.copyWithCount(Math.min(n, s.getCount()));
            ItemStack got = c.load().removeItem(i, n);
            c.loadChanged();
            return got;
        }
    }

    // ------------------------------------------------------------------------------------------------ on the road

    private int blocked, back, tries, slow, aground, fails;
    /** Where it was stuck the last time: how far from the next stop. */
    private double stuckAt;
    /** Turning round: for how long, to which side, whether it goes backwards just now, and since when. */
    private int swing, side, leg, going;
    private boolean rev;
    private double was, best, lane, cap;
    @Nullable private Entity ahead;

    private void fresh() {
        blocked = back = tries = slow = aground = swing = going = 0;
        lane = 0;
        cap = 1;
        was = best = left;
        ahead = null;
    }

    private CoglingStatus drive(Entity v) {
        Vec3 p = v.position();
        double h = Cars.speed(v);
        double next = track.nearest(p, s, Math.min(left, 6 + 4 * Math.abs(h)), dir), on = (next - s) * dir;
        if (on < -1e-6 && track.isRound()) on += track.length();
        s = next;
        left -= Math.max(0, on);
        if (c.tickCount % 20 == 0) {
            double off = track.offLine(p, s);
            if (off > FIND && (off > 2 * FIND || track.offLine(p, track.nearest(p)) < off - 4)) { // carried off, or pushed
                locate(v);
                return lost ? offRoute(v) : CoglingStatus.RESTING;
            }
            if (fails > 0 && stuckAt - left > 32) fails = 0;
            tellWay(left);
        }
        if (aground > 0) {
            Cars.park(v);
            if (--aground == 0) tries = 0;
            return CoglingStatus.STUCK;
        }
        if (left < 0.6 || left < 2 && Math.abs(h) < 0.05 && slow > 10) return arrive(v);
        c.spend(CoglingsConfig.DRIVE_COST.get().doubleValue());
        usual += 0.002 * (Math.clamp(Math.abs(h), 0.05, 2) - usual);

        // where to
        double far = Math.clamp(4 + 10 * Math.abs(h), 4, 14);
        Vec3 aim = track.at(s + Math.min(far, left) * dir), along = Vec3.directionFromRotation(0, track.yaw(s + Math.min(far, left) * dir, dir));
        if (left < far) aim = aim.add(along.scale(far - left)); // straight on past the stop, or it would circle around it
        if (lane != 0) aim = aim.add(new Vec3(-along.z, 0, along.x).scale(lane));
        float error = Mth.wrapDegrees((float) (Mth.atan2(aim.z - p.z, aim.x - p.x) * Mth.RAD_TO_DEG) - 90F - v.getYRot());

        if ((c.tickCount + c.getId()) % LOOK == 0) {
            cap = Math.min(bends(), Math.sqrt(2 * GENTLE * Math.max(0, left - 0.5)) + 0.06);
            look(v, h, along);
        }
        double most = cap;
        slow = Math.abs(h) < 0.06 ? slow + 1 : 0;
        if (back > 0) return backOut(v, error);
        if (Math.abs(error) > 70 || swing > 0 && Math.abs(error) > 25) return turnRound(v, h, error);
        swing = 0;
        if (blocked > 0) {
            boolean horn = blocked % 100 > 60 && blocked % 100 < 68;
            if (blocked < 300 || ahead == null || h > 0.05) {
                Cars.steer(v, false, h > 0.03, Mth.clamp(error / 20F, -1F, 1F), horn);
                return CoglingStatus.YIELDING;
            }
            creep = 60; // slowly on: whoever is still there is pushed aside, and too slow a car hurts nobody
        }
        if (creep > 0) {
            creep--;
            most = CREEP;
        } else if (ahead != null) most = Math.min(most, 0.16);
        boolean brake = h > most + 0.12, go = !brake && h < most;
        Cars.steer(v, go, brake, Mth.clamp(error / 20F, -1F, 1F), false);
        progress(v, h);
        return CoglingStatus.DRIVING;
    }

    private CoglingStatus arrive(Entity v) {
        s = track.wrap(s + left * dir);
        left = 0;
        under = false;
        here = idle = 0;
        ready = loading = wound = told = false;
        fails = 0;
        hold = null;
        tossIn = 0;
        Cars.park(v);
        AllSoundEvents.CONFIRM.playFrom(c, 0.25F, 1.2F);
        c.award("route");
        c.service().add(net.coglings.card.Job.ROUTE, 1);
        return CoglingStatus.RESTING;
    }

    /** How fast the next bends can be taken. A car turns by about 2 degrees a tick, and by 4 more at full speed. */
    private double bends() {
        double most = 1;
        for (double d = 0; d <= 21; d += 3) {
            if (d > left + 3) break;
            double turn = Math.toRadians(Math.abs(Mth.wrapDegrees(track.yaw(s + (d + 3) * dir, dir) - track.yaw(s + (d - 3) * dir, dir))));
            if (turn < 0.05) continue;
            double k = 0.0111 * 6 / turn; // 6 blocks per this angle is the radius; a fifth of the steering stays in reserve
            double there = 4 * k >= 0.95 ? 1 : 2 * k / (1 - 4 * k);
            most = Math.min(most, Math.sqrt(there * there + 2 * GENTLE * Math.max(0, d - 2)));
        }
        return Math.max(0.09, most);
    }

    /** Someone in the way? */
    private void look(Entity v, double h, Vec3 along) {
        double reach = 2.5 + 8 * Math.max(0, h) + (h * h) / 0.2;
        Vec3 p = v.position(), nose = Vec3.directionFromRotation(0, v.getYRot());
        ahead = null;
        double near = Double.MAX_VALUE;
        if (h > -0.05 && back == 0) for (double d = 1.6; d <= reach; d += 1.6) {
            Vec3 at = d < 3 ? p.add(nose.scale(d)) : track.at(s + d * dir).add(new Vec3(-along.z, 0, along.x).scale(lane));
            AABB box = AABB.ofSize(new Vec3(at.x, p.y + (at.y - p.y) * Math.min(1, d / 4) + 0.8, at.z), 1.7, 1.8, 1.7);
            for (Entity e : level().getEntities(v, box, e -> (e instanceof LivingEntity || Cars.isCar(e)) && e.isAlive() && !e.isSpectator() && e.getRootVehicle() != v && e != c)) {
                if (d < near && (e.getRootVehicle().position().subtract(p)).dot(nose) > 0) {
                    near = d;
                    ahead = e.getRootVehicle();
                }
            }
            if (ahead != null) break;
        }
        if (ahead == null) {
            blocked = 0;
            if (lane != 0 && ++laneFor > 10) lane = 0;
            return;
        }
        blocked += LOOK;
        laneFor = 0;
        if (blocked < 24) return;
        boolean isCar = Cars.isCar(ahead), meets = isCar && nose.dot(Vec3.directionFromRotation(0, ahead.getYRot())) < 0, moves = isCar ? Math.abs(Cars.speed(ahead)) > 0.05 : ahead.getDeltaMovement().horizontalDistanceSqr() > 0.001;
        if (lane == 0 && (meets || blocked > 160 && !moves)) lane = isFree(along, 2.4) ? 2.4 : !meets && isFree(along, -2.4) ? -2.4 : 0; // everyone keeps to the right
        if (lane != 0) blocked = 0;
        else if (meets && blocked > 240 && v.getUUID().compareTo(ahead.getUUID()) < 0) squeeze(v);
    }

    private int laneFor, creep;

    /** Whether there is room beside the line. */
    private boolean isFree(Vec3 along, double off) {
        Vec3 right = new Vec3(-along.z, 0, along.x).scale(off);
        for (double d = 2; d <= 8; d += 2) {
            Vec3 at = track.at(s + d * dir).add(right);
            if (!hasRoom(at)) return false;
        }
        return true;
    }

    private boolean hasRoom(Vec3 at) {
        for (double y = 1; y >= -1; y -= 0.5) {
            AABB box = AABB.ofSize(at.add(0, y + 0.8, 0), 1.6, 1.4, 1.6);
            if (level().noCollision(box) && !level().noCollision(box.move(0, -0.55, 0))) return true;
        }
        return false;
    }

    /** Two cars on a lane that is too narrow for them would stand there for good: one is lifted past the other. */
    private void squeeze(Entity v) {
        for (double d = 5; d <= 11; d += 2) {
            if (d > left) return;
            Vec3 at = track.at(s + d * dir);
            if (!hasRoom(at)) continue;
            v.teleportTo(at.x, at.y + 0.3, at.z);
            level().sendParticles(net.minecraft.core.particles.ParticleTypes.POOF, at.x, at.y + 0.5, at.z, 12, 0.6, 0.3, 0.6, 0.02);
            AllSoundEvents.CONTRAPTION_ASSEMBLE.playFrom(c, 0.5F, 1.4F);
            blocked = 0;
            return;
        }
    }

    /** It should be getting on. If it isn't, it backs away and tries again a little to the side. */
    private void progress(Entity v, double h) {
        if (++going < 50) return;
        going = 0;
        if (best - left > 8) {
            best = left;
            tries = 0;
        }
        if (was - left < 0.5) failed(v);
        was = left;
    }

    private void failed(Entity v) {
        back = 26;
        swing = 0;
        if (++tries <= 4) return;
        aground = patience(fails);
        back = 0;
        stuckAt = left;
        c.setAt(Component.translatable("create_coglings.goggles.car_stuck"));
        if (fails++ == 0) tell(Component.translatable("create_coglings.route.stuck", c.getDisplayName(), place(v.position())));
    }

    private CoglingStatus backOut(Entity v, float error) {
        back = hasGround(v, -2) ? back - 1 : 0;
        going = 0;
        was = left;
        // the brake is the reverse gear, too; going backwards, the front swings to the other side
        if (back > 0) Cars.steer(v, false, Cars.speed(v) > -0.16, tries % 2 == 0 ? Math.signum(error) : -Math.signum(error), false);
        return CoglingStatus.DRIVING;
    }

    /** Whether there is ground a little way ahead, or behind with a number below 0. Walls don't matter: it goes up to them slowly. */
    private boolean hasGround(Entity v, double d) {
        AABB box = AABB.ofSize(v.position().add(Vec3.directionFromRotation(0, v.getYRot()).scale(d)), 0.8, 0.2, 0.8);
        return !level().noCollision(box.expandTowards(0, -1.2, 0).expandTowards(0, 0.8, 0));
    }

    /** In one go where there is room for that, otherwise to and fro. It looks for walls and for drops, before and behind. */
    private CoglingStatus turnRound(Entity v, double h, float error) {
        if (swing++ == 0) {
            Vec3 nose = Vec3.directionFromRotation(0, v.getYRot()), right = new Vec3(-nose.z, 0, nose.x);
            side = error > 0 ? 1 : -1;
            if (Math.abs(error) > 120 && !hasRoom(v.position().add(right.scale(4 * side))) && hasRoom(v.position().subtract(right.scale(4 * side)))) side = -side;
            rev = false;
            leg = 0;
        }
        leg++;
        if (leg % 2 == 0) {
            if (leg > 14 && Math.abs(h) < 0.03 || rev && leg > 40 || !hasGround(v, rev ? -2 : 2)) {
                rev = !rev;
                leg = 0;
            }
        }
        if (rev) Cars.steer(v, false, h > -0.14, -side, false);
        else Cars.steer(v, h < 0.15, h > 0.27 || h < -0.03 && leg > 30, side, false);
        going = 0;
        was = left;
        if (swing > 500) { // hardly wider than the car itself: turned by hand, so to speak
            v.setYRot(track.yaw(s, dir));
            level().sendParticles(net.minecraft.core.particles.ParticleTypes.POOF, v.getX(), v.getY() + 0.5, v.getZ(), 12, 0.8, 0.3, 0.8, 0.02);
            AllSoundEvents.CONTRAPTION_ASSEMBLE.playFrom(c, 0.5F, 1.4F);
            swing = 0;
            failed(v);
        }
        return CoglingStatus.DRIVING;
    }
}
