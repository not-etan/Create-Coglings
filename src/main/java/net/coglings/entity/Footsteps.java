package net.coglings.entity;

import com.simibubi.create.AllSoundEvents;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.UUID;
import javax.annotation.Nullable;
import net.coglings.CoglingsConfig;
import net.coglings.ships.Ships;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;

/**
 * Where the player of a party stepped aboard a ship or ashore. There is no walking between the two, so a Cogling that comes along walks to where the player left its side
 * and swings over from there, by the same line that brings it back after going overboard. It only reaches as far as a gangway or a rope ladder: a ship that has left is gone.
 */
final class Footsteps {
    private static final double GAP = 8, BESIDE = 6;
    private static final int SURE = 10, MOST = 8;
    /** A place on a ship, in its own coordinates, or on the ground (null). */
    private record Spot(@Nullable UUID side, Vec3 at) {
        static Spot of(Player p, @Nullable UUID side) {
            Vec3 local = side == null ? p.position() : Ships.aboard(p.level(), side, p.position());
            return local == null ? null : new Spot(side, local);
        }

        BlockPos block() { return BlockPos.containing(at.x, at.y + 0.05, at.z); }
        @Nullable Vec3 world(Cogling c) { return side == null ? at : Ships.ashore(c.level(), side, at); }
        boolean isOn(@Nullable UUID other) { return Objects.equals(side, other); }
    }
    private record Step(Spot from, Spot to) {}

    private final Cogling c;
    private final List<Step> steps = new ArrayList<>();
    /** Where the player was last, and where they seem to have gone: a ship can lose sight of who is aboard for a moment. */
    @Nullable private Spot last, next;
    private int sure;

    Footsteps(Cogling c) {
        this.c = c;
    }

    void forget() {
        steps.clear();
        last = next = null;
        sure = 0;
    }

    /** Every tick. */
    void watch(Player p) {
        if (!p.onGround() && !p.isPassenger()) return;
        Spot now = Spot.of(p, Ships.under(p));
        if (now == null) return;
        if (last == null || now.isOn(last.side)) {
            last = now;
            next = null;
            sure = 0;
            return;
        }
        if (next == null || !now.isOn(next.side)) {
            next = now;
            sure = 0;
        }
        if (++sure < SURE) return;
        if (steps.size() >= MOST) steps.remove(0);
        steps.add(new Step(last, next));
        last = now;
        next = null;
        sure = 0;
    }

    /** On the same side as its player. */
    boolean isWith(Player p) {
        if (!Objects.equals(last == null ? Ships.under(p) : last.side, c.travel().side())) return false;
        steps.clear();
        return true;
    }

    /** The block on its own side from which it can follow, or null. */
    @Nullable
    BlockPos edge() { return step() instanceof Step s && isNear(s.from.world(c), s.to.world(c), GAP) ? s.from.block() : null; }

    @Nullable
    private Step step() {
        UUID side = c.travel().side();
        for (int i = steps.size() - 1; i >= 0; i--) if (steps.get(i).from.isOn(side)) return steps.get(i);
        return null;
    }

    private static boolean isNear(@Nullable Vec3 a, @Nullable Vec3 b, double range) { return a != null && b != null && a.distanceToSqr(b) <= range * range; }

    /** Over to the other side: from the edge, or from where it is when it can't get there. */
    boolean cross(Player p, boolean stuck) {
        Step s = step();
        if (s != null && (stuck || isNear(c.position(), s.from.world(c), 2.5) || isNear(c.position(), s.to.world(c), 2.5)) && isNear(c.position(), s.to.world(c), GAP) && swing(s.to)) return true;
        return stuck && last != null && !last.isOn(c.travel().side()) && isNear(c.position(), p.position(), BESIDE) && swing(last);
    }

    private boolean swing(Spot to) {
        BlockPos at = to.block(), best = null;
        for (BlockPos b : BlockPos.betweenClosed(at.offset(-2, -1, -2), at.offset(2, 1, 2)))
            if ((best == null || b.distSqr(at) < best.distSqr(at)) && Travel.canStand(c.level(), b) && c.level().getBlockState(b.above()).getCollisionShape(c.level(), b.above()).isEmpty()) best = b.immutable();
        if (best == null) return false;
        Vec3 land = new Spot(to.side, best.equals(at) ? to.at : Vec3.atBottomCenterOf(best)).world(c);
        if (land == null) return false;
        puff();
        c.stopRiding();
        c.travel().stop();
        c.aboard().forget(); // or its line would pull it back
        c.setPos(land.x, land.y + 0.05, land.z);
        c.setDeltaMovement(Vec3.ZERO);
        c.fallDistance = 0;
        c.spend(CoglingsConfig.ACTION_COST.get());
        AllSoundEvents.CONTRAPTION_ASSEMBLE.playFrom(c, 0.3F, 1.4F);
        c.playSound(SoundEvents.CHAIN_PLACE, 0.7F, 0.9F);
        puff();
        return true;
    }

    private void puff() { ((ServerLevel) c.level()).sendParticles(ParticleTypes.POOF, c.getX(), c.getY() + 0.3, c.getZ(), 4, 0.2, 0.2, 0.2, 0.02); }
}
