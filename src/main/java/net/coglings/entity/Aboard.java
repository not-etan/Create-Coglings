package net.coglings.entity;

import com.simibubi.create.AllSoundEvents;
import java.util.UUID;
import javax.annotation.Nullable;
import net.coglings.CoglingsConfig;
import net.coglings.Specialty;
import net.coglings.Upgrade;
import net.coglings.card.WorkPoint;
import net.coglings.ships.Ships;
import net.minecraft.world.entity.player.Player;
import net.minecraft.network.chat.Component;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.phys.Vec3;

/**
 * Keeps a Cogling with its ship. The ship carries whoever stands on it, but it can be unloaded while the Cogling is not, and in a wild turn anyone can slide off.
 * So a Cogling remembers its last safe place on deck: it hangs on there while the ship is away, and climbs back up its safety line after going overboard.
 */
public final class Aboard {
    private static final int SETTLE_TICKS = 100, PATIENCE = 20 * 60;
    private static final double SAFE_TILT = 30;
    private final Cogling c;
    @Nullable private UUID ship;
    @Nullable private Vec3 berth;
    /** Where Grip Soles hold it right now, on the ship. */
    @Nullable private Vec3 hold;
    private boolean waiting;
    private int waited;
    /** How long it has stood on a ship that it has no work on. */
    private int astray;
    /** When it was last awake. The world can stand still around it for a moment while its ship flies on. */
    private long awake;

    private final Dive dive;

    Aboard(Cogling c) {
        this.c = c;
        dive = new Dive(c);
    }

    /** The ship it works on, also while that is not loaded. */
    @Nullable public UUID ship() { return dive.isOut() ? null : ship; }
    /** The same, but also while it is out in the water. */
    @Nullable UUID mother() { return ship; }
    public Dive dive() { return dive; }

    /** On the way to this block: whether that means going over the side, or back aboard. */
    boolean crosses(BlockPos to) {
        if (ship == null) return false;
        if (!dive.isOut()) return dive.leaves(ship, to);
        if (!ship.equals(Ships.of(c.level(), to))) return false;
        dive.headsHome();
        return true;
    }

    /** What a diver does while it is on its way back to its ship. */
    @Nullable CoglingStatus dives(CoglingStatus now) { return ship == null ? null : dive.tick(ship, now); }

    /** A diver comes in on its line. */
    void hauledIn() {
        if (ship == null || berth == null || !(Ships.ashore(c.level(), ship, berth) instanceof Vec3 place)) return;
        climbBack(place);
        if (c.position().distanceToSqr(place) > 1) { // something stands there now
            forget();
            return;
        }
        dive.ends();
        waiting = true; // until it stands there: the water it came from may still cling to it for a tick, and that is not a way ashore
        c.spend(CoglingsConfig.ACTION_COST.get());
        c.playSound(SoundEvents.CHAIN_PLACE, 0.7F, 1.1F);
    }

    /** While it is out there only the ship itself counts, not what it happens to touch. */
    private void tickOut() {
        if (Ships.ashore(c.level(), ship, berth) == null) {
            if (!(c.level() instanceof ServerLevel s && Ships.isAway(s, ship)) && c.tickCount > SETTLE_TICKS) forget(); // no such ship any more
            return;
        }
        dive.watch(ship);
        if (dive.isShipMoving() || c.tension() <= 0) hauledIn();
    }
    /** Hanging on in the air until its ship is back. */
    public boolean isWaiting() { return waiting; }
    public boolean isSteep() { return ship != null && !dive.isOut() && Ships.tilt(c.level(), ship) > SAFE_TILT; }

    /** Grip Soles: on a steep deck it stays where it stands until that levels out, and works what it reaches from there. */
    private void grip() {
        if (!grips() || c.isPassenger() || !isSteep() || !isFast() && Ships.tilt(c.level(), ship) > CoglingsConfig.SOLES_HOLD.get()) {
            hold = null;
            return;
        }
        if (hold == null && c.onGround()) hold = Ships.aboard(c.level(), ship, c.position());
        Vec3 place = hold == null ? null : Ships.ashore(c.level(), ship, hold);
        if (place == null) return;
        c.setPos(place.x, place.y, place.z);
        c.setDeltaMovement(Vec3.ZERO);
        c.fallDistance = 0;
        c.setOnGround(true); // the slope itself doesn't count as one
        berth = hold;
    }

    /** Until when one of the crew with Storm Boots holds on to it as well. */
    private long held;
    void heldBy(long until) { held = until; }
    /** However the deck lies, also upside down. */
    private boolean isFast() { return c.is(Specialty.STORM_BOOTS) || held > c.level().getGameTime(); }
    private boolean grips() { return c.has(Upgrade.SOLES) || held > c.level().getGameTime(); }

    /** Standing fast on a steep deck: it can work from here, but not go anywhere. */
    public boolean isHeld() { return hold != null; }

    /** Every tick on the server, before the Cogling moves. */
    void tick() {
        long now = c.level().getGameTime();
        boolean left = awake != 0 && now - awake > 1;
        awake = now;
        if (dive.isOut()) {
            if (ship == null || berth == null) forget();
            else tickOut();
            return;
        }
        if (ship != null) dive.watch(ship);
        if (left && !waiting && ship != null && berth != null && CoglingsConfig.CLIMB_BACK.get() && Ships.ashore(c.level(), ship, berth) instanceof Vec3 was && was.distanceToSqr(c.position()) > 1.5 * 1.5) climbBack(was); // the ship went on without it
        UUID under = Ships.under(c);
        if (under == null && hold != null && grips() && !c.isPassenger() && Ships.ashore(c.level(), ship, hold) != null) under = ship; // hanging on by its feet counts as aboard
        if (under != null && isAstray(under)) {
            hold = null;
            waiting = false;
            if (++astray > 20 && astray % 20 == 1 && Ships.ashore(c.level(), ship, berth) instanceof Vec3 home && climbBack(home)) { // or its own ship is away, and it looks again when that is back
                astray = 0;
                c.spend(CoglingsConfig.ACTION_COST.get() * 10);
                c.playSound(SoundEvents.CHAIN_PLACE, 1F, 0.8F);
            }
            return;
        }
        astray = 0;
        if (under != null) {
            if (!under.equals(ship)) hold = null;
            if (!under.equals(ship)) berth = null;
            ship = under;
            waiting = false;
            if (c.onGround() && !isSteep() || c.isPassenger()) {
                Vec3 here = Ships.aboard(c.level(), ship, c.position());
                if (berth == null || here == null || c.isPassenger() || Travel.canStand(c.level(), BlockPos.containing(here.x, here.y + 0.05, here.z))) berth = here; // only a place it can come back to
            }
            grip();
            return;
        }
        hold = null;
        if (ship == null) return;
        Vec3 place = berth == null ? null : Ships.ashore(c.level(), ship, berth);
        if (place != null) {
            if (waiting) {
                waiting = false;
                climbBack(place);
            } else if (c.onGround() || c.isPassenger() || c.isInWater() && c.level().getFluidState(c.blockPosition().below()).isEmpty()) forget(); // it went ashore
            else if (!CoglingsConfig.CLIMB_BACK.get()) { if (c.fallDistance > 4 || c.isInWater()) forget(); }
            else if (c.fallDistance > 4 || c.isInWater()) {
                Component text = Component.translatable("create_coglings.cogling.overboard", c.getDisplayName());
                for (Player p : c.level().players()) if (ship.equals(Ships.under(p))) p.displayClientMessage(text, true);
                c.award("overboard");
                if (climbBack(place)) {
                    c.spend(CoglingsConfig.ACTION_COST.get() * 10);
                    AllSoundEvents.CONTRAPTION_ASSEMBLE.playFrom(c, 0.5F, 1.4F);
                    c.playSound(SoundEvents.CHAIN_PLACE, 1F, 0.8F);
                    ((ServerLevel) c.level()).sendParticles(ParticleTypes.POOF, c.getX(), c.getY() + 0.3, c.getZ(), 6, 0.2, 0.2, 0.2, 0.02);
                } else forget();
            }
            return;
        }
        if (c.isPassenger()) { // someone took it along
            forget();
            return;
        }
        if (!c.level().noCollision(c)) { // taken apart: its blocks snap into the grid, up to half a block over the feet
            for (double up = 0.0625; up <= 1.25; up += 0.0625) if (c.level().noCollision(c, c.getBoundingBox().move(0, up, 0))) {
                c.setPos(c.getX(), c.getY() + up, c.getZ());
                break;
            }
        }
        boolean away = berth != null && c.level() instanceof ServerLevel s && (Ships.isAway(s, ship) || c.tickCount < SETTLE_TICKS);
        if (away) waited = 0;
        else if (!waiting || ++waited > PATIENCE || !c.level().noCollision(c, c.getBoundingBox().move(0, -0.2, 0))) { // no such ship any more: it was taken apart, or fell to pieces
            forget();
            return;
        }
        waiting = true;
        c.setDeltaMovement(Vec3.ZERO);
        c.fallDistance = 0;
    }

    /** Pushed over to another ship, or stepped across where two lie close together, while all its work is on its own. Not if someone leads it there. */
    private boolean isAstray(UUID under) {
        if (ship == null || berth == null || under.equals(ship) || c.isPassenger() || c.isLeashed() || c.party().isIn() || !CoglingsConfig.CLIMB_BACK.get()) return false;
        boolean works = false;
        for (WorkPoint p : c.workCard().points()) if (p.ship().isPresent()) {
            if (p.ship().get().equals(under)) return false;
            works |= p.ship().get().equals(ship);
        }
        return works;
    }

    private boolean climbBack(Vec3 place) {
        BlockPos deck = BlockPos.containing(berth.x, berth.y + 0.05, berth.z);
        if (!c.isPassenger() && !Travel.canStand(c.level(), deck)) return false;
        c.setPos(place.x, place.y + 0.05, place.z);
        c.setDeltaMovement(Vec3.ZERO);
        c.fallDistance = 0;
        return true;
    }

    void forget() {
        dive.forget();
        hold = null;
        ship = null;
        berth = null;
        waiting = false;
        waited = 0;
        astray = 0;
    }

    void save(CompoundTag t) {
        if (ship == null || berth == null) return;
        CompoundTag s = new CompoundTag();
        s.putUUID("Ship", ship);
        s.putDouble("X", berth.x);
        s.putDouble("Y", berth.y);
        s.putDouble("Z", berth.z);
        dive.save(s);
        t.put("Aboard", s);
    }

    void load(CompoundTag t) {
        forget();
        CompoundTag s = t.getCompound("Aboard");
        if (!s.hasUUID("Ship")) return;
        ship = s.getUUID("Ship");
        berth = new Vec3(s.getDouble("X"), s.getDouble("Y"), s.getDouble("Z"));
        dive.load(s);
        waiting = !dive.isOut(); // a ship under way is saved a moment later than its crew, and is found some blocks further on: they belong back on deck
    }
}
