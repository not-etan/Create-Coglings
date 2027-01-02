package net.coglings.entity;

import java.util.HashMap;
import java.util.Map;
import java.util.function.Supplier;
import javax.annotation.Nullable;
import net.coglings.CoglingsConfig;
import net.coglings.Upgrade;
import net.coglings.ships.Ships;
import net.minecraft.core.BlockPos;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.level.PathNavigationRegion;
import net.minecraft.world.level.pathfinder.Node;
import net.minecraft.world.level.pathfinder.Path;
import net.minecraft.world.level.pathfinder.PathFinder;
import net.minecraft.world.phys.Vec3;

/**
 * A Drop Parasol: whoever wears one floats down from any height, so its way may lead over the edge of a cliff or a roof.
 * It only takes such a way at work when it finds another one back up. Otherwise it would sit at the bottom of a shaft for good, far from its dock.
 */
final class Parasol {
    /** Blocks that everybody jumps down, blocks a tick under the parasol, and how far it falls before that opens. */
    private static final int STEP = 3;
    private static final double SINKS = 0.3, OPENS = 1.2;
    private static final int KNOWN = 20 * 60 * 2, UNKNOWN = 20 * 60 * 5, MOST = 32;
    private final Cogling c;
    /** While a way is looked for that may lead down a cliff. */
    private boolean deep;
    private boolean open;
    private record Back(boolean is, long until) {}
    private record Trip(BlockPos from, BlockPos to) {}
    private final Map<Trip, Back> back = new HashMap<>();

    Parasol(Cogling c) { this.c = c; }

    /** How many blocks down its way may lead at once. */
    int most(int usual) { return deep ? Math.max(usual, CoglingsConfig.PARASOL_HEIGHT.get()) : usual; }

    /** The way to a place far below with jumps, or the one without if there would be no way back from down there. */
    @Nullable
    Path find(BlockPos to, Supplier<Path> look) {
        if (!c.has(Upgrade.PARASOL) || to.getY() > c.getY() - STEP || c.travel().side() != null || Ships.under(c) != null || c.isInWater()) return look.get();
        Path p;
        deep = true;
        try {
            p = look.get();
        } finally {
            deep = false;
        }
        if (p == null || !p.canReach()) return look.get();
        if (c.party().isIn()) return p; // its player waits down there, and takes it along again
        for (int i = 1; i < p.getNodeCount(); i++) {
            Node top = p.getNode(i - 1), below = p.getNode(i);
            if (top.y - below.y > STEP && !hasWayBack(p.getEndNode().asBlockPos(), top.asBlockPos())) return look.get();
        }
        return p;
    }

    private boolean hasWayBack(BlockPos from, BlockPos to) {
        long now = c.level().getGameTime();
        Trip trip = new Trip(from, to);
        Back known = back.get(trip);
        if (known != null && known.until > now) return known.is;
        if (back.size() >= MOST) back.clear();
        float range = (float) c.getAttributeValue(Attributes.FOLLOW_RANGE);
        int r = (int) range + 8; // it looks a little less far than it would on its way, so that it surely finds it again from there
        Paths paths = new Paths();
        paths.setCanPassDoors(true);
        paths.from = from;
        Path p = new PathFinder(paths, Mth.floor(range * 16)).findPath(new PathNavigationRegion(c.level(), from.offset(-r, -r, -r), from.offset(r, r, r)), c, java.util.Set.of(to), 0.9F * range, 1, 1.5F);
        boolean is = p != null && p.canReach();
        back.put(trip, new Back(is, now + (is ? KNOWN : UNKNOWN)));
        return is;
    }

    /** Every tick before it is moved, on the server. */
    void move() {
        if (!c.has(Upgrade.PARASOL) || c.onGround() || c.isInWater() || c.isPassenger() || Climb.isOn(c) || c.travel().chain().isOn()) {
            open = false;
            return;
        }
        Vec3 v = c.getDeltaMovement();
        if (!open && (c.fallDistance < OPENS || v.y > -0.2)) return;
        if (!open) c.playSound(SoundEvents.ARMOR_EQUIP_LEATHER.value(), 0.5F, 1.5F);
        open = true;
        double x = v.x * 0.8, z = v.z * 0.8;
        Path p = c.getNavigation().getPath();
        if (p != null && !p.isDone() && Ships.under(c) == null) { // down the middle of the shaft, past every ledge
            Node n = p.getNextNode();
            double dx = n.x + 0.5 - c.getX(), dz = n.z + 0.5 - c.getZ();
            if (dx * dx + dz * dz < 2 * 2) {
                x = Mth.clamp(dx * 0.3, -0.12, 0.12);
                z = Mth.clamp(dz * 0.3, -0.12, 0.12);
            }
        }
        c.setDeltaMovement(x, Math.max(v.y, -SINKS), z);
    }

    /** Available on both sides: whether it is seen hanging under it. */
    static boolean isOpen(Cogling c) { return c.has(Upgrade.PARASOL) && !c.onGround() && !c.isPassenger() && !c.isInWater() && c.getY() - c.yo < -0.12 && !Climb.isOn(c); }
}
