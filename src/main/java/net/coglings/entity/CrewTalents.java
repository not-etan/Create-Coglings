package net.coglings.entity;

import javax.annotation.Nullable;
import net.coglings.Specialty;
import net.coglings.Talent;
import net.coglings.Training;
import net.coglings.card.PointMode;
import net.coglings.card.WorkCard;
import net.coglings.entity.job.GatherJob;

/** The talents for its crew that any trade can have. Looked at once a second, and only for specialists that have one. */
final class CrewTalents {
    private final Cogling c;

    CrewTalents(Cogling c) { this.c = c; }

    /** Once a second, on the server. */
    void look() {
        Specialty s = c.specialist();
        Training t = c.training();
        if (s == null || t.pick(4) == 0) return;
        switch (s.talent(4, t.pick(4))) {
            case HELPING_HAND -> helpingHand();
            case SPEAKS_UP -> speaksUp();
            default -> {} // those of fighters are looked at in job/Moves, a teacher's by whoever learns, an alarm is blown by the Whistle, and TIDY is asked when there is nothing else to do
        }
    }

    /** A little of its own winding for a run-down mate nearby, enough for the way to a dock. */
    private void helpingHand() {}

    // ------------------------------------------------------------------------------------------------ TIDY: it takes along what lies around, if its card has a place for that

    @Nullable private GatherJob gather;
    @Nullable private WorkCard of;
    private boolean tidying;

    /** Instead of its work, for as long as it is on its way with something from the ground. Null when it isn't. */
    @Nullable
    CoglingStatus tidying() {
        if (!tidying) return null;
        if (!c.knows(Talent.TIDY) || c.workCard() != of) {
            tidying = false;
            return null;
        }
        CoglingStatus s = gather.tick();
        boolean goes = s == CoglingStatus.WALKING || s == CoglingStatus.WORKING;
        tidying = goes && gather.isBusy();
        return goes ? s : null;
    }

    /** Its work is done for now, so it has a look. */
    void rest() {
        if (!c.knows(Talent.TIDY) || c.isCarrying() || c.isPassenger()) return;
        if (of != c.workCard()) {
            of = c.workCard();
            gather = new GatherJob(c, of, of.points(PointMode.DEPOSIT).isEmpty() ? PointMode.TAKE : PointMode.DEPOSIT);
        }
        gather.tick();
        tidying = gather.isBusy();
    }

    /** It tells its owner when something has kept it from working for a while. */
    private void speaksUp() {}
}
