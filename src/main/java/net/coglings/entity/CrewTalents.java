package net.coglings.entity;

import net.coglings.Specialty;
import net.coglings.Talent;
import net.coglings.Training;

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
            case TIDY -> tidy();
            case ALARM -> alarm();
            case SPEAKS_UP -> speaksUp();
            default -> {} // those of fighters are looked at in job/Moves, a teacher's by whoever learns
        }
    }

    /** A little of its own winding for a run-down mate nearby, enough for the way to a dock. */
    private void helpingHand() {}

    /** It takes along what lies around, if its card has a place for that. */
    private void tidy() {}

    /** It calls its owner's guards when a monster comes near. */
    private void alarm() {}

    /** It tells its owner when something has kept it from working for a while. */
    private void speaksUp() {}
}
