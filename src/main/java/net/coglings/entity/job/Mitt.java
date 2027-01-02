package net.coglings.entity.job;

import java.util.Objects;
import javax.annotation.Nullable;
import net.coglings.CoglingsConfig;
import net.coglings.Specialty;
import net.coglings.Talent;
import net.coglings.card.WorkPoint;
import net.coglings.entity.Cogling;
import net.coglings.entity.Toss;
import net.coglings.ships.Ships;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/**
 * A Catcher's Mitt: whoever carries something throws it to a mate with a mitt who is nearer to where it goes, and turns back for more. Nobody has a place of its own in the line.
 * They meet wherever the one that comes back empty meets the one that comes loaded, so the line always finds its own balance, and a load only ever gets nearer.
 */
final class Mitt {
    /** Ticks between two looks, the least that a throw has to gain, the winding for each 16 things, and the rest after a throw. */
    private static final int LOOK_EVERY = 5, GAIN = 3, COST = 40, PILE = 16, REST = 30;
    private static final int LONG = 16;
    private final HaulJob job;
    private final Cogling c;
    private long again;

    Mitt(HaulJob job, Cogling c) {
        this.job = job;
        this.c = c;
    }

    private static double range(Cogling c) { return c.knows(Talent.FAR_THROW) ? Math.max(LONG, CoglingsConfig.TOSS.get()) : CoglingsConfig.TOSS.get(); }

    /** Whether it has just thrown what it carries to somebody. @param goal where that goes */
    boolean pass(@Nullable WorkPoint goal, @Nullable ServerPlayer reader) {
        if (!c.is(Specialty.CATCHERS_MITT) || goal == null && reader == null || (c.tickCount + c.getId()) % LOOK_EVERY != 0 || c.level().getGameTime() < again || !c.isSteady()) return false;
        Vec3 to = reader != null ? reader.position() : Ships.centre(c.level(), goal.pos());
        double mine = Math.sqrt(c.distanceToSqr(to)), r = range(c);
        if (mine < GAIN + 1) return false;
        Cogling best = null;
        double least = mine - GAIN;
        for (Cogling m : c.level().getEntitiesOfClass(Cogling.class, c.getBoundingBox().inflate(r, 6, r), m -> m != c && m.is(Specialty.CATCHERS_MITT))) {
            double d = Math.sqrt(m.distanceToSqr(to));
            if (d > least || m.distanceToSqr(c) > r * r || !isReady(m) || !(m.workJob() instanceof HaulJob h) || !(reader != null ? h.brings(c.load().getItems(), reader) : h.takesTo(goal, c.load().getItems()))) continue;
            least = d;
            best = m;
        }
        if (best == null) return false;
        HaulJob h = (HaulJob) best.workJob();
        WorkPoint from = job.from == null ? null : h.card.pointAt(job.from.pos());
        boolean stops = !c.knows(Talent.IN_STRIDE);
        if (!hand(c, best, s -> true)) return false;
        if (c.knows(Talent.SPRING_STEP)) c.pace().spring();
        if (c.knows(Talent.GOOD_RHYTHM) || best.knows(Talent.SPRING_STEP)) best.pace().spring();
        h.from = from;
        h.caught(Toss.TIME);
        job.threw(stops ? Toss.TIME : 0);
        again = c.level().getGameTime() + (stops ? REST : Toss.TIME);
        c.award("step/mitt");
        return true;
    }

    /** One that could begin with something new right now, and could catch it from here. */
    private boolean isReady(Cogling m) { return isReady(c, m); }

    private static boolean isReady(Cogling c, Cogling m) {
        return !m.isCarrying() && !m.isPaused() && !m.isCalledOff() && !m.isAtDock() && !m.isPassenger() && !m.party().isIn() && m.tension() > 0.05 * m.maxTension() && m.workJob() instanceof HaulJob h && h.isFree()
            && Objects.equals(m.getOwnerUUID(), c.getOwnerUUID()) && Objects.equals(m.travel().side(), c.travel().side()) && (c.hasLineOfSight(m) || c.knows(Talent.HIGH_BALL) && isOpenAbove(c, m));
    }

    /** Whether a throw gets over what is between them. As high as it is seen to fly. */
    private static boolean isOpenAbove(Cogling c, Cogling m) {
        Vec3 from = c.getEyePosition(), to = m.getEyePosition(), top = from.lerp(to, 0.5).add(0, 0.5 + 0.18 * from.distanceTo(to), 0);
        return isOpen(c, from, top) && isOpen(c, to, top);
    }

    private static boolean isOpen(Cogling c, Vec3 a, Vec3 b) { return c.level().clip(new ClipContext(a, b, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, c)).getType() == HitResult.Type.MISS; }

    /** Everything that the other one has room for and that is meant for it. What is left stays where it was. */
    private static boolean hand(Cogling c, Cogling to, java.util.function.Predicate<ItemStack> which) {
        ItemStack shown = ItemStack.EMPTY;
        int n = 0;
        for (int i = 0; i < c.load().getContainerSize(); i++) {
            ItemStack s = c.load().getItem(i);
            if (s.isEmpty() || !which.test(s)) continue;
            ItemStack rest = to.pickUp(s.copy());
            if (rest.getCount() == s.getCount()) continue;
            if (shown.isEmpty()) shown = s.copyWithCount(1);
            n += s.getCount() - rest.getCount();
            c.load().setItem(i, rest);
        }
        if (n == 0) return false;
        c.loadChanged();
        c.travel().stop();
        c.faceTo(to.position());
        to.faceTo(c.position());
        c.toss(at(to), shown, false);
        c.spend(COST * Math.ceilDiv(n, PILE));
        return true;
    }

    private static BlockPos at(Cogling c) { return BlockPos.containing(c.getX(), c.getY() + 0.5, c.getZ()); }

    // ------------------------------------------------------------------------------------------------ out of the field

    /** Anyone of the crew who is on the way to a chest throws it to a master who stands there with empty arms, so that the field crew never has to leave the field. */
    static boolean passOn(WorkJob field) {
        Cogling c = field.c;
        if ((c.tickCount + c.getId()) % 20 != 0 || !c.isCarrying() || c.isPassenger()) return false;
        for (Cogling m : c.level().getEntitiesOfClass(Cogling.class, c.getBoundingBox().inflate(LONG, 6, LONG), m -> m != c && m.knows(Talent.FIELD_CATCH))) {
            double r = range(m);
            if (m.distanceToSqr(c) > r * r || !isReady(c, m) || !(m.workJob() instanceof HaulJob h)) continue;
            if (!hand(c, m, h::hasUseFor)) continue;
            h.from = null;
            h.caught(Toss.TIME);
            return true;
        }
        return false;
    }
}
