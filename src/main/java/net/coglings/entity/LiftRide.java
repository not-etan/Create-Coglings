package net.coglings.entity;

import com.simibubi.create.AllBlocks;
import com.simibubi.create.content.contraptions.AbstractContraptionEntity;
import com.simibubi.create.content.contraptions.elevator.ElevatorColumn;
import com.simibubi.create.content.contraptions.elevator.ElevatorContactBlock;
import com.simibubi.create.content.contraptions.elevator.ElevatorContraption;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import javax.annotation.Nullable;
import net.coglings.CoglingsConfig;
import net.coglings.ships.Ships;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.EmptyBlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.pathfinder.Path;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * Another floor that no stairs lead to, and a Create elevator nearby that stops at both: the Cogling walks to where the cabin stops, calls it as a redstone signal
 * on its Elevator Contact would, steps in, sends it to the other floor, and steps out there. One Cogling has the elevator at a time; the others wait for it.
 */
public final class LiftRide {
    private enum Step { TO_DOOR, WAITING, BOARDING, RIDING, LEAVING }

    /** How far from it an elevator may be, how long it waits for the cabin and for the ride, and for how long it keeps an elevator to itself. */
    private static final int NEAR = 24, PATIENCE = 900, LONGEST = 1800, CLAIM = 200;
    /** Who has which elevator, and until when, in each world. */
    private static final Map<Level, Map<ElevatorColumn.ColumnCoords, Claim>> CLAIMS = new java.util.WeakHashMap<>();
    private record Claim(UUID who, long until) {}
    /** Two places that belong together: where the cabin is stood on, and the floor beside it. */
    private record Door(BlockPos seat, BlockPos floor, int contactY) {}

    private final Cogling c;
    @Nullable private Step step;
    @Nullable private ElevatorColumn.ColumnCoords coords;
    @Nullable private Door in, out;
    private int ticks;
    /** Where it has needed an elevator before, so that it doesn't look for stairs there every time. */
    private final Set<BlockPos> known = new HashSet<>();

    LiftRide(Cogling c) { this.c = c; }

    public boolean isBusy() { return step != null; }
    public boolean isWaiting() { return step == Step.WAITING || step == Step.TO_DOOR && c.getNavigation().isDone(); }
    public boolean isAboard() { return step == Step.BOARDING || step == Step.RIDING || step == Step.LEAVING; }
    boolean knows(BlockPos target) { return known.contains(target); }

    void leave() {
        if (step != null && coords != null) release();
        step = null;
        coords = null;
        in = out = null;
    }

    private void release() {
        Map<ElevatorColumn.ColumnCoords, Claim> claims = CLAIMS.get(c.level());
        if (claims != null && claims.get(coords) instanceof Claim cl && cl.who().equals(c.getUUID())) claims.remove(coords);
    }

    /** True if the elevator is this Cogling's for now. */
    private boolean claim() {
        Map<ElevatorColumn.ColumnCoords, Claim> claims = CLAIMS.computeIfAbsent(c.level(), l -> new HashMap<>());
        long now = c.level().getGameTime();
        Claim cl = claims.get(coords);
        if (cl != null && !cl.who().equals(c.getUUID()) && cl.until() > now) return false;
        claims.put(coords, new Claim(c.getUUID(), now + CLAIM));
        return true;
    }

    @Nullable private static AbstractContraptionEntity cabin(Level level, ElevatorColumn.ColumnCoords coords) {
        AABB box = new AABB(coords.x() - 8, level.getMinBuildHeight(), coords.z() - 8, coords.x() + 9, level.getMaxBuildHeight(), coords.z() + 9);
        for (AbstractContraptionEntity e : level.getEntitiesOfClass(AbstractContraptionEntity.class, box, e -> e.isAlive() && e.getContraption() instanceof ElevatorContraption ec && ec.getGlobalColumn().equals(coords))) return e;
        return null;
    }

    private static boolean solid(@Nullable net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate.StructureBlockInfo b) {
        return b != null && !b.state().getCollisionShape(EmptyBlockGetter.INSTANCE, BlockPos.ZERO).isEmpty();
    }

    /** Every way in and out of the cabin while it stands at this contact: a place on its floor with headroom, and a floor of the building right beside it. */
    private static List<Door> doors(Level level, AbstractContraptionEntity cabin, int contactY) {
        ElevatorContraption ec = (ElevatorContraption) cabin.getContraption();
        var blocks = ec.getBlocks();
        BlockPos anchor = BlockPos.containing(cabin.getAnchorVec().x + 0.01, contactY - ec.getContactYOffset(), cabin.getAnchorVec().z + 0.01);
        List<Door> doors = new ArrayList<>();
        for (var e : blocks.entrySet()) {
            BlockPos local = e.getKey().above();
            BlockState under = e.getValue().state();
            if (local.getX() == 0 && local.getZ() == 0) continue; // the rope comes down there
            if (!under.isCollisionShapeFullBlock(EmptyBlockGetter.INSTANCE, BlockPos.ZERO) || solid(blocks.get(local)) || solid(blocks.get(local.above()))) continue;
            BlockPos seat = anchor.offset(local);
            for (Direction d : Direction.Plane.HORIZONTAL) {
                BlockPos side = local.relative(d), floor = seat.relative(d);
                if (blocks.containsKey(side.below()) || solid(blocks.get(side)) || solid(blocks.get(side.above()))) continue; // more cabin, or its wall
                if (!Travel.canStand(level, floor) || !level.getBlockState(floor).getCollisionShape(level, floor).isEmpty() || !level.getBlockState(floor.above()).getCollisionShape(level, floor.above()).isEmpty()) continue;
                doors.add(new Door(seat, floor, contactY));
            }
        }
        return doors;
    }

    /** Looks for an elevator that stops at this floor and at the one the block is on. */
    boolean plan(BlockPos target) {
        leave();
        Level level = c.level();
        BlockPos here = c.blockPosition();
        if (!CoglingsConfig.LIFTS.get() || Ships.under(c) != null || c.isPassenger() || Math.abs(target.getY() - here.getY()) < 3) return false;
        double best = Double.MAX_VALUE;
        for (var e : ElevatorColumn.LOADED_COLUMNS.get(level).entrySet()) {
            ElevatorColumn col = e.getValue();
            if (!col.isActive() || Math.abs(e.getKey().x() - here.getX()) > NEAR || Math.abs(e.getKey().z() - here.getZ()) > NEAR) continue;
            AbstractContraptionEntity cabin = cabin(level, e.getKey());
            if (cabin == null) continue;
            ElevatorContraption ec = (ElevatorContraption) cabin.getContraption();
            Door on = null, off = null;
            double onCost = Double.MAX_VALUE, offCost = Double.MAX_VALUE;
            for (BlockPos contact : col.getContacts()) {
                if (ec.isTargetUnreachable(contact.getY())) continue;
                for (Door d : doors(level, cabin, contact.getY())) {
                    double near = d.floor().distSqr(here), far = d.floor().distSqr(target);
                    if (Math.abs(d.floor().getY() - here.getY()) <= 1 && near < onCost) {
                        onCost = near;
                        on = d;
                    }
                    if (Math.abs(d.floor().getY() - target.getY()) <= 3 && far < offCost) {
                        offCost = far;
                        off = d;
                    }
                }
            }
            if (on == null || off == null || on.contactY() == off.contactY() || onCost + offCost >= best) continue;
            best = onCost + offCost;
            coords = e.getKey();
            in = on;
            out = off;
        }
        if (coords == null) return false;
        step = Step.TO_DOOR;
        ticks = 0;
        if (known.size() > 8) known.clear();
        known.add(target.immutable());
        return true;
    }

    private void call(int contactY) {
        ElevatorColumn col = ElevatorColumn.get(c.level(), coords);
        if (col == null) return;
        BlockPos contact = col.contactAt(contactY);
        BlockState state = c.level().getBlockState(contact);
        if (state.getBlock() instanceof ElevatorContactBlock block && !(col.isTargetAvailable() && col.getTargetedYLevel() == contactY && state.getValue(ElevatorContactBlock.CALLING))) block.callToContactAndUpdate(col, state, c.level(), contact, false);
    }

    private boolean isAt(Vec3 place, double within) {
        Vec3 off = c.position().subtract(place);
        return off.x * off.x + off.z * off.z < within * within && Math.abs(off.y) < 1.2;
    }

    /** One tick of the trip. MOVING while it lasts, ARRIVED once it has stepped out on the other floor, FAILED if the elevator let it down. */
    Travel.Result tick() {
        Level level = c.level();
        AbstractContraptionEntity cabin = coords == null ? null : cabin(level, coords);
        ElevatorColumn col = coords == null ? null : ElevatorColumn.get(level, coords);
        if (cabin == null || col == null || !col.isActive() || in == null || out == null || ++ticks > LONGEST) {
            leave();
            return Travel.Result.FAILED;
        }
        ElevatorContraption ec = (ElevatorContraption) cabin.getContraption();
        double cabinY = cabin.getAnchorVec().y;
        switch (step) {
            case TO_DOOR -> {
                Vec3 door = Vec3.atBottomCenterOf(in.floor());
                if (isAt(door, 0.8)) {
                    c.getNavigation().stop();
                    step = Step.WAITING;
                    ticks = 0;
                } else if (c.getNavigation().isDone() && ticks % 20 == 1) {
                    Path path = c.getNavigation().createPath(in.floor(), 0);
                    if (path == null || !path.canReach()) {
                        leave();
                        return Travel.Result.FAILED;
                    }
                    c.getNavigation().moveTo(path, 1.0);
                }
            }
            case WAITING -> {
                if (ticks > PATIENCE) {
                    leave();
                    return Travel.Result.FAILED;
                }
                c.getLookControl().setLookAt(Vec3.atCenterOf(in.seat()));
                if (!claim()) return Travel.Result.MOVING; // somebody else is in it
                boolean here = ec.arrived && Math.abs(cabinY - (in.contactY() - ec.getContactYOffset())) < 0.05;
                if (!here) {
                    if (ticks % 20 == 1) call(in.contactY());
                } else {
                    step = Step.BOARDING;
                    ticks = 0;
                }
            }
            case BOARDING -> {
                claim();
                Vec3 seat = Vec3.atBottomCenterOf(in.seat());
                if (isAt(seat, 0.3)) {
                    call(out.contactY());
                    step = Step.RIDING;
                    ticks = 0;
                } else c.getMoveControl().setWantedPosition(seat.x, seat.y, seat.z, 1.0);
            }
            case RIDING -> {
                claim();
                if (Math.abs(c.getY() - (cabinY + in.seat().getY() - (in.contactY() - ec.getContactYOffset()))) > 2.5) { // it is not in the cabin any more
                    leave();
                    return Travel.Result.FAILED;
                }
                if (ec.arrived && Math.abs(cabinY - (out.contactY() - ec.getContactYOffset())) < 0.05) {
                    if (ticks > 5) {
                        step = Step.LEAVING;
                        ticks = 0;
                    }
                } else if (ticks % 40 == 1) call(out.contactY());
            }
            case LEAVING -> {
                claim();
                Vec3 across = Vec3.atBottomCenterOf(out.seat()), floor = Vec3.atBottomCenterOf(out.floor());
                if (isAt(floor, 0.45)) {
                    leave();
                    return Travel.Result.ARRIVED;
                }
                Vec3 to = isAt(across, 0.4) || c.position().distanceToSqr(floor) < across.distanceToSqr(floor) ? floor : across; // across the cabin first, then out
                c.getMoveControl().setWantedPosition(to.x, to.y, to.z, 1.0);
            }
        }
        return Travel.Result.MOVING;
    }
}
