package net.coglings.entity;

import java.util.List;
import java.util.Objects;
import java.util.UUID;
import javax.annotation.Nullable;
import net.coglings.CoglingsConfig;
import net.coglings.Coglings;
import net.coglings.ModRegistry;
import net.coglings.ships.Ships;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * The dive team: a swimmer that belongs to a ship goes over the side while the ship lies still, works on marks of its card that are in the water, and comes back to where it stood.
 * It goes out and in on its safety line, so a closed submarine needs no door. The ship never loses it: once it sails, or doesn't see it come, the line is hauled in.
 */
public final class Dive {
    /** Ticks: how long a ship has to lie still, how long a diver may have nothing to do, how long it swims home before it is hauled in, and how long it stays aboard after a dive for nothing. */
    private static final int STILL = 40, IDLE = 60, HOMEWARDS = 200, DRY = 600, LOOK = 10;
    /** Blocks: how far a ship may drift in that time and still lie still, how far from it they work, and how near it has to come to climb aboard. */
    private static final double DRIFT = 0.15, FAR = 40, NEAR = 1.5;
    private final Cogling c;
    private boolean out;
    /** Called back by whoever steers, until then. */
    private long called;
    private long aboardUntil;
    private int still, idle, homewards, asked = -100;
    @Nullable private Vec3 was;
    @Nullable private BlockPos exit, askedFor;
    private boolean worked;

    Dive(Cogling c) { this.c = c; }

    public boolean isOut() { return out; }

    /** Every now and then, with the ship it belongs to, whether it is out or not. */
    void watch(UUID ship) {
        if (c.tickCount % LOOK != 0) return;
        Vec3 is = Ships.place(c.level(), ship);
        still = was != null && is != null && is.distanceToSqr(was) < DRIFT * DRIFT ? still + LOOK : 0;
        was = is;
    }

    boolean isShipMoving() { return still == 0 && was != null; }

    /** The ship wants to go. True while this one is still out there. */
    private void call() { called = c.level().getGameTime() + 60; }

    /** Those of a ship who are out there at the moment. */
    private static List<? extends Cogling> divers(ServerLevel level, UUID ship) {
        AABB b = Ships.bounds(level, ship);
        return b == null ? List.of() : level.getEntities(ModRegistry.COGLING.get(), b.inflate(FAR + 24), o -> o.aboard().dive().out && ship.equals(o.aboard().mother()));
    }

    /** Whoever steers wants to leave: all divers are called back. @return how many are still out there */
    public static int recall(ServerLevel level, UUID ship) {
        List<? extends Cogling> all = divers(level, ship);
        all.forEach(o -> o.aboard().dive().call());
        return all.size();
    }

    // ------------------------------------------------------------------------------------------------ over the side

    private boolean mayGo(UUID ship) {
        return CoglingsConfig.DIVE_TEAM.get() && c.swims() && CoglingsConfig.CLIMB_BACK.get() && still >= STILL && c.level().getGameTime() >= Math.max(called, aboardUntil) && !c.isPassenger() && !c.party().isIn() && !c.isLeashed() && !c.isCalledOff()
            && c.tension() > c.maxTension() * (CoglingsConfig.LOW_TENSION.get() + 0.1) && ship.equals(Ships.under(c));
    }

    /** Something in the water, or right beside it. */
    private static boolean isWet(Level level, BlockPos p) {
        if (!level.isLoaded(p)) return false;
        if (isWater(level, p)) return true;
        for (Direction d : Direction.values()) if (level.isLoaded(p.relative(d)) && isWater(level, p.relative(d))) return true;
        return false;
    }

    private static boolean isWater(Level level, BlockPos p) { return level.getFluidState(p).is(FluidTags.WATER); }

    /** From the deck to work outside. True once it is in the water. */
    boolean leaves(UUID ship, BlockPos to) {
        if (!mayGo(ship) || Ships.isShipSpace(c.level(), to) || !isWet(c.level(), to)) return false;
        if (!to.equals(askedFor) || c.tickCount - asked > 40) { // it is asked every tick
            askedFor = to.immutable();
            asked = c.tickCount;
            exit = exit(ship, to);
        }
        if (exit == null) return false;
        out = true;
        idle = homewards = 0;
        worked = false;
        splash();
        c.travel().forget();
        c.setPos(exit.getX() + 0.5, exit.getY() + 0.1, exit.getZ() + 0.5);
        c.setDeltaMovement(Vec3.ZERO);
        c.fallDistance = 0;
        c.spend(CoglingsConfig.ACTION_COST.get());
        splash();
        c.award("dive_team");
        Coglings.LOG.debug("{} left its ship at {} for {}", c.getName().getString(), exit, to);
        exit = null;
        return true;
    }

    /** The place in the water right outside the ship that is nearest to there. */
    @Nullable
    private BlockPos exit(UUID ship, BlockPos to) {
        AABB b = Ships.bounds(c.level(), ship);
        Vec3 there = to.getCenter();
        if (b == null || b.distanceToSqr(there) > FAR * FAR) return null;
        AABB around = b.inflate(1.2);
        BlockPos best = null;
        double least = Double.MAX_VALUE;
        for (BlockPos p : BlockPos.betweenClosed(BlockPos.containing(around.minX, around.minY, around.minZ), BlockPos.containing(around.maxX, around.maxY, around.maxZ))) {
            Vec3 v = Vec3.atBottomCenterOf(p);
            double d = v.distanceToSqr(there);
            if (d >= least || b.inflate(0.3).intersects(c.getBoundingBox().move(v.subtract(c.position()))) || !isWater(c.level(), p) || !c.level().noCollision(c, c.getBoundingBox().move(v.add(0, 0.1, 0).subtract(c.position())))) continue;
            least = d;
            best = p.immutable();
        }
        return best;
    }

    private void splash() {
        ServerLevel l = (ServerLevel) c.level();
        l.sendParticles(c.isInWater() ? ParticleTypes.BUBBLE : ParticleTypes.SPLASH, c.getX(), c.getY() + 0.4, c.getZ(), 12, 0.25, 0.25, 0.25, 0.05);
        c.playSound(SoundEvents.PLAYER_SPLASH, 0.3F, 1.5F);
    }

    // ------------------------------------------------------------------------------------------------ and back

    /** It has to go to something aboard. */
    void headsHome() { if (homewards == 0) homewards = 1; }

    /** What it does instead of its work while it is on its way back. Null if it isn't. */
    @Nullable
    CoglingStatus tick(UUID ship, CoglingStatus now) {
        if (!out) return null;
        idle = Cogling.hasNothing(now) || now == CoglingStatus.IDLE ? idle + 1 : 0;
        worked |= now == CoglingStatus.WORKING;
        if (idle > IDLE && !worked) aboardUntil = c.level().getGameTime() + DRY;
        if (homewards == 0 && (idle > IDLE || c.isCalledOff() || c.level().getGameTime() < called || !CoglingsConfig.DIVE_TEAM.get() || !c.hasJob() || c.tension() < c.maxTension() * CoglingsConfig.LOW_TENSION.get())) homewards = 1;
        if (homewards == 0) return null;
        AABB b = Ships.bounds(c.level(), ship);
        if (b == null) return null;
        Vec3 at = c.position();
        if (homewards++ > HOMEWARDS || b.distanceToSqr(at) < NEAR * NEAR) {
            c.aboard().hauledIn();
            return CoglingStatus.WALKING;
        }
        c.travel().stop();
        c.getMoveControl().setWantedPosition(Math.clamp(at.x, b.minX, b.maxX), Math.clamp(at.y, b.minY, b.maxY), Math.clamp(at.z, b.minZ, b.maxZ), 1);
        return CoglingStatus.WALKING;
    }

    /** It is aboard again, or has no ship any more. */
    void ends() {
        if (out) {
            splash();
            c.travel().forget();
        }
        out = false;
        idle = homewards = 0;
    }

    /** All that it remembers of the ship it was on. */
    void forget() {
        out = false;
        still = idle = homewards = 0;
        was = null;
    }

    void save(CompoundTag t) { if (out) t.putBoolean("Out", true); }
    void load(CompoundTag t) { out = t.getBoolean("Out"); }

    /** The ship that somebody belongs to, also while they are out in the water for it. */
    @Nullable
    public static UUID crewOf(Cogling c) { return c.aboard().dive().out ? c.aboard().mother() : Ships.under(c); }
    static boolean isCrew(Cogling c, @Nullable UUID ship) { return Objects.equals(crewOf(c), ship); }
}
