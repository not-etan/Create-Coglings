package net.coglings.entity;

import java.util.Comparator;
import java.util.Objects;
import javax.annotation.Nullable;
import net.coglings.CoglingsConfig;
import net.coglings.ModRegistry;
import net.coglings.Talent;
import net.coglings.ships.Ships;

/** What specialists of any trade can learn to do for their crew. TEACHER is in {@link Mastery}, ALARM in {@link Whistle}, and TIDY in the Harvest job. */
final class CrewTalents {
    private static final int LOOK_EVERY = 40, GIVE_UP = 200;
    private static final double NEAR = 8, CLOSE = 1.5;
    /** It helps whoever has less than this left, up to that much, as long as its own spring is fuller than the last. */
    private static final float LOW = 0.35F, ENOUGH = 0.6F, SPARE = 0.65F;
    /** A turn costs its own spring a quarter more than it gives, so a Mechanic with a Winding Pack or a dock is the better way. */
    private static final double LOSS = 1.25;
    private final Cogling c;
    @Nullable private Cogling mate;
    private int look, way;

    CrewTalents(Cogling c) { this.c = c; }

    void stop() {
        mate = null;
        way = 0;
    }

    /** GOOD_TURN: with nothing else to do, it turns the key of a crewmate who is running down. Null when nobody near needs it. */
    @Nullable
    CoglingStatus tick() {
        if (!c.knows(Talent.GOOD_TURN) || c.isPassenger()) {
            stop();
            return null;
        }
        if (mate != null && !needs(mate, ENOUGH)) stop();
        if (mate == null) {
            if (look-- > 0) return null;
            look = LOOK_EVERY;
            if (c.wound() < SPARE) return null;
            mate = c.level().getEntities(ModRegistry.COGLING.get(), c.getBoundingBox().inflate(NEAR), o -> o != c && needs(o, LOW)).stream().min(Comparator.comparingDouble(c::distanceToSqr)).orElse(null);
            if (mate == null) return null;
        }
        if (c.distanceToSqr(mate) > CLOSE * CLOSE) {
            if (++way > GIVE_UP || c.travel().upTo(Ships.blockAt(mate)) == Travel.Result.FAILED) {
                look = GIVE_UP;
                stop();
                return null;
            }
            return CoglingStatus.WALKING;
        }
        c.travel().stop();
        mate.holdStill();
        c.face(Ships.blockAt(mate));
        if (c.tickCount % 10 == 0) c.swing(Ships.blockAt(mate));
        int turn = Math.min(Math.max(1, CoglingsConfig.HAND_WIND.get() / 10), mate.maxTension() - mate.tension());
        c.pass((int) Math.ceil(turn * LOSS));
        mate.rewind(turn);
        mate.turnKey();
        return CoglingStatus.WORKING;
    }

    private boolean needs(Cogling o, float below) {
        return o.isAlive() && o.wound() < below && c.wound() > LOW + 0.1F && !o.isPaused() && o.hasJob() && !o.isAtDock() && !o.isPassenger() && Objects.equals(o.getOwnerUUID(), c.getOwnerUUID()) && Objects.equals(Ships.under(o), Ships.under(c)) && o.distanceToSqr(c) < 2 * NEAR * NEAR;
    }
}
