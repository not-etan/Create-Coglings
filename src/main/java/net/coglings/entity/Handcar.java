package net.coglings.entity;

import com.simibubi.create.Create;
import com.simibubi.create.content.trains.entity.Carriage;
import com.simibubi.create.content.trains.entity.CarriageContraption;
import com.simibubi.create.content.trains.entity.CarriageContraptionEntity;
import com.simibubi.create.content.trains.entity.Train;
import com.simibubi.create.content.trains.schedule.ScheduleRuntime;
import javax.annotation.Nullable;
import net.coglings.CoglingsConfig;
import net.coglings.ModRegistry;
import net.coglings.dock.Docks;
import net.coglings.dock.WindingDockBlockEntity;
import net.coglings.mixin.optional.CarriageAccess;
import net.coglings.mixin.optional.CarriageBogeyAccess;
import net.createmod.catnip.data.Couple;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

/**
 * Pumping a handcar of Steam 'n' Rails. It is a train of Create without controls, so nobody but a player could make it go. A wound Cogling on one of its seats counts as its conductor:
 * give it a Schedule, as on any train, and it pumps from station to station for the price of driving. Run down, it stops where it is until somebody winds it.
 */
public final class Handcar {
    private static final String STYLE = "railways:handcar";
    /** From the place of the vehicle: how high the middle of the handle is, and how far its end is from there. */
    private static final double PIVOT = 1.4375, END = 0.9;
    /** A pin on the big cog goes round (its circle, how far that is below and beside the middle of the handle) and moves the handle through a rod and a short arm. */
    private static final double PIN = 0.265, BELOW = 1.6875, BESIDE = 0.21875, ROD = 1.125, ARM = 0.875, LEVEL = Math.toRadians(32.5);
    private static final int DOCK_NEAR = 4;
    /** Without anyone at the handle it needs up to 35 blocks to stand. If a station is nearer than that, it rolls in: past the marker there would be no way back to it. */
    private static final double ROLLS = 40;
    private final Cogling c;
    @Nullable private BlockPos dock;
    private boolean winding, holds;
    private int look;

    Handcar(Cogling c) { this.c = c; }

    static boolean is(Train t) {
        return t.carriages.size() == 1 && t.carriages.get(0).leadingBogey() != null && t.carriages.get(0).leadingBogey().getStyle().id.toString().equals(STYLE);
    }

    /** The one it sits on. */
    @Nullable
    private static Carriage under(Entity rider) {
        return rider.getVehicle() instanceof CarriageContraptionEntity e && e.getCarriage() != null && e.getCarriage().train != null && is(e.getCarriage().train) ? e.getCarriage() : null;
    }

    boolean isWinding() { return winding; }

    /** Every tick, also when it is run down or stopped. */
    void tick() {
        winding = false;
        Carriage car = under(c);
        if (car == null || !(c.getVehicle() instanceof CarriageContraptionEntity e) || !(e.getContraption() instanceof CarriageContraption body)) {
            leaveDock();
            return;
        }
        BlockPos seat = body.getSeatOf(c.getUUID());
        if (seat == null) return;
        if (!CoglingsConfig.DRIVE.get()) {
            body.conductorSeats.remove(seat);
            return;
        }
        Train t = car.train;
        boolean able = c.tension() > 0 && !c.isPaused() || isRollingIn(t);
        body.conductorSeats.put(seat, Couple.create(able, able)); // stays when it can't pump, so that the schedule can still be taken back
        boolean goes = t.speed != 0;
        if (goes) c.getNavigation().stop();
        if (goes && t.navigation.destination != null) c.spend(CoglingsConfig.DRIVE_COST.get()); // with a player at the handle there is no destination
        if (goes) leaveDock();
        else wind(t);
        if (t.runtime.getSchedule() != null || goes) { // facing the handle
            Vec3 to = e.position().subtract(c.position());
            if (to.horizontalDistanceSqr() > 0.04) c.faceYaw((float) Math.toDegrees(Math.atan2(-to.x, to.z)));
        }
    }

    private static boolean isRollingIn(Train t) { return t.speed != 0 && t.navigation.destination != null && Math.abs(t.navigation.distanceToDestination) < ROLLS; }

    /** A Winding Dock right next to the stop reaches over to the seat. With little left in the spring the handcar waits for it. */
    private void wind(Train t) {
        double share = c.tension() / (double) c.maxTension();
        if (c.isPaused() || share >= 0.98) {
            leaveDock();
            return;
        }
        if (dock == null) {
            if (look-- > 0) return;
            look = 20;
            dock = Docks.nearest(c.level(), c.position(), DOCK_NEAR, p -> Claims.isFree(c.level(), p, c.getUUID()), WindingDockBlockEntity::canWind);
            if (dock == null) return;
        }
        WindingDockBlockEntity be = Docks.at(c.level(), dock);
        if (be == null || !be.canWind() || !Claims.claim(c.level(), dock, c.getUUID())) {
            leaveDock();
            return;
        }
        c.setTension(c.tension() + be.wind(c.maxTension() - c.tension(), c.windingRate()));
        winding = true;
        holds = share < CoglingsConfig.LOW_TENSION.get() || holds && share < 0.9;
        if (holds && t.runtime.getSchedule() != null && t.runtime.state == ScheduleRuntime.State.PRE_TRANSIT) t.runtime.startCooldown();
    }

    private void leaveDock() {
        if (dock != null) Claims.release(c.level(), dock, c.getUUID());
        dock = null;
        holds = false;
    }

    /** Off the handcar: whoever sits there next is no conductor. */
    void leave(Entity vehicle) {
        if (vehicle instanceof CarriageContraptionEntity e && e.getCarriage() != null && e.getCarriage().train != null && is(e.getCarriage().train) && e.getContraption() instanceof CarriageContraption body) {
            BlockPos seat = body.getSeatOf(c.getUUID());
            if (seat != null) body.conductorSeats.remove(seat);
        }
        leaveDock();
    }

    // ------------------------------------------------------------------------------------------------ far from every player

    /** A train goes on where nobody sees it, and those aboard are only notes then. The spring of a Cogling runs down there, too. */
    public static void away(ServerTickEvent.Post event) {
        if (event.getServer().getTickCount() % 20 != 0) return;
        for (Train t : Create.RAILWAYS.trains.values()) if (is(t)) pay(t, t.carriages.get(0));
    }

    private static void pay(Train t, Carriage car) {
        if (!((Object) car instanceof CarriageAccess a) || a.coglings$away().isEmpty()) return;
        String name = BuiltInRegistries.ENTITY_TYPE.getKey(ModRegistry.COGLING.get()).toString();
        int cost = t.speed != 0 && t.navigation.destination != null ? 20 * CoglingsConfig.DRIVE_COST.get() : 0, most = CoglingsConfig.spring(false);
        for (CompoundTag x : a.coglings$away().values()) {
            if (!x.getString("id").equals(name)) continue; // there is one seat on it
            if (!CoglingsConfig.DRIVE.get()) {
                if (!isRollingIn(t)) car.presentConductors = Couple.create(false, false);
                continue;
            }
            int left = x.getInt("Tension") - cost;
            if (left <= 0) left = Packs.wound(x, most, 20 * CoglingsConfig.DRIVE_COST.get());
            x.putInt("Tension", left);
            if ((left == 0 || x.getBoolean("Paused")) && !isRollingIn(t)) car.presentConductors = Couple.create(false, false);
        }
    }

    // ------------------------------------------------------------------------------------------------ client

    /** Whether it can be seen pumping. */
    static boolean isPumping(Cogling c) {
        Carriage car = c.status() == CoglingStatus.CONDUCTING ? under(c) : null;
        return car != null && c.getVehicle().position().distanceToSqr(c.getVehicle().xo, c.getVehicle().yo, c.getVehicle().zo) > 1e-5;
    }

    /** Where its end of the handle is, or null. */
    @Nullable
    public static Vec3 grip(Cogling c, float pt) {
        Carriage car = under(c);
        if (car == null || !((Object) car.leadingBogey() instanceof CarriageBogeyAccess b)) return null;
        CarriageContraptionEntity e = (CarriageContraptionEntity) c.getVehicle();
        Vec3 middle = e.getPosition(pt), out = c.getPosition(pt).subtract(middle).multiply(1, 0, 1);
        if (out.lengthSqr() < 0.04) return null;
        out = out.normalize();
        double turn = Math.toRadians(-b.coglings$wheels().getValue(pt) - 22.5), down = BELOW - PIN * Math.cos(turn), over = BESIDE - PIN * Math.sin(turn), far = Math.hypot(down, over);
        double a = LEVEL - Math.acos((ARM * ARM + far * far - ROD * ROD) / (2 * ARM * far)) - Math.atan2(over, down);
        return middle.add(out.scale(END * Math.cos(a))).add(0, PIVOT + END * Math.sin(a), 0);
    }
}
