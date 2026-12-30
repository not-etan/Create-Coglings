package net.coglings.entity.job;

import javax.annotation.Nullable;
import net.coglings.entity.Cogling;
import net.coglings.entity.Travel;
import net.coglings.ships.Ships;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;

/** Walking up to someone who doesn't stand still. A new way is only looked for when they have moved on by a few steps. */
final class Approach {
    private final Cogling c;
    @Nullable private Entity who;
    @Nullable private BlockPos aim;
    private int failed;

    Approach(Cogling c) { this.c = c; }

    void stop() {
        who = null;
        aim = null;
        failed = 0;
    }

    Travel.Result to(Entity e, double reach) {
        if (e != who) {
            stop();
            who = e;
        }
        if (c.getBoundingBox().inflate(reach, 1, reach).intersects(e.getBoundingBox()) && c.hasLineOfSight(e)) {
            aim = null;
            failed = 0;
            c.travel().stop();
            return Travel.Result.ARRIVED;
        }
        BlockPos now = Ships.blockAt(e);
        if (aim == null || aim.distSqr(now) > 4) aim = now;
        if (c.distanceToSqr(e) < 4 * 4 && c.hasLineOfSight(e) && c.getNavigation().isDone()) straightTo(e); // the last steps don't need a map
        return switch (c.travel().to(aim)) {
            case MOVING -> Travel.Result.MOVING;
            case ARRIVED -> {
                aim = null;
                straightTo(e);
                yield ++failed > 60 ? Travel.Result.FAILED : Travel.Result.MOVING;
            }
            case FAILED -> {
                aim = null;
                failed += 20;
                yield failed > 40 ? Travel.Result.FAILED : Travel.Result.MOVING;
            }
        };
    }

    /** Not over an edge and not into lava, whoever stands on the other side. */
    private void straightTo(Entity e) {
        BlockPos frame = Ships.blockAt(e);
        Vec3 from = Ships.toLocal(c.level(), frame, c.position()), way = Ships.toLocal(c.level(), frame, e.position()).subtract(from).multiply(1, 0, 1);
        int steps = Math.min(8, (int) Math.ceil(way.length() * 2));
        for (int i = 1; i <= steps; i++) {
            BlockPos p = BlockPos.containing(from.add(way.scale(i / (double) steps)).add(0, 0.05, 0));
            if (!c.canBeIn(p) && !c.canBeIn(p.below()) && !c.canBeIn(p.above())) return;
        }
        Vec3 at = e.position();
        c.getMoveControl().setWantedPosition(at.x, at.y, at.z, 1);
    }
}
