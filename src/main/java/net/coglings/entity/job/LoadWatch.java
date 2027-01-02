package net.coglings.entity.job;

import java.util.List;
import net.coglings.Talent;
import net.coglings.card.WorkPoint;
import net.coglings.entity.Cogling;
import net.coglings.entity.Roll;
import net.coglings.machine.Dial;
import net.coglings.machine.Dials;
import net.coglings.machine.Setting;
import net.minecraft.server.level.ServerLevel;

/** With a Load Gauge: the machines on the card give way one by one when there is too much on the shafts, the last one on the card first, and come back when there is room. */
final class LoadWatch {
    private static final int SURE = 2, PAUSE = 5, LONGEST = 160, RELAPSE = 60, TURN = 60;
    private final Cogling c;
    private int over, calm, wait, shy = 1, sinceBack = RELAPSE, turn;
    /** What there was on the shafts before these machines gave way, or -1. */
    private float before = -1;
    private int first, until;
    /** Just after everything was stopped: they come back quickly. */
    private boolean hurry;
    Shafts last;

    LoadWatch(Cogling c) { this.c = c; }

    /** Once a second. @param idle whether everything is as it was decided the last time */
    void second(Shafts now, Roll roll, List<WorkPoint> work, boolean idle) {
        last = now;
        if (now == null || now.capacity() <= 0) return; // no power at all is nothing that switching off would help
        long time = c.level().getGameTime();
        sinceBack++;
        boolean high = now.still() || now.isOver(c.knows(Talent.FORESIGHT) ? Shafts.EARLY : 1);
        if (wait > 0) {
            if (idle) wait--;
            if (wait == 0 && before >= 0) {
                float each = Math.max(0, before - now.stress()) / (until - first + 1);
                for (int i = first; i <= until; i++) if (roll.level(i) > 0) roll.load(i, roll.load(i) + each);
                before = -1;
            }
            return;
        }
        if (high) {
            calm = 0;
            boolean all = now.still() && c.knows(Talent.EMERGENCY) && !hurry;
            if (++over < SURE && !all) return;
            int i = next(roll, work, false);
            if (i < 0) return;
            if (sinceBack < RELAPSE && !hurry) shy = Math.min(shy * 2, LONGEST); // it came back too soon
            before = now.stress();
            first = until = i;
            if (all) {
                first = 0;
                until = work.size() - 1;
                for (int k = 0; k < work.size(); k++) if (steps(work.get(k)) > 0) roll.set(k, Roll.LOW, time, false);
                hurry = true;
            } else {
                roll.set(i, Math.min(Roll.LOW, roll.level(i) + Roll.LOW / steps(work.get(i))), time, false);
                hurry = false;
            }
            over = 0;
            wait = PAUSE;
            return;
        }
        over = 0;
        int next = next(roll, work, true);
        if (next < 0) {
            hurry = false;
            turn = 0;
            return;
        }
        int step = Roll.LOW / Math.max(1, steps(work.get(next)));
        float its = roll.load(next) * step / Math.max(step, roll.level(next));
        calm = now.isOver(1) || now.stress() + its > 0.01F + now.capacity() * (c.knows(Talent.FORESIGHT) ? Shafts.EARLY : 1) ? 0 : calm + 1;
        if (calm < (hurry ? 2 : Math.min(LONGEST, (c.knows(Talent.QUICK_BACK) ? 3 : 10) * shy))) {
            if (calm == 0 && c.knows(Talent.FAIR_TURNS) && ++turn >= TURN) change(roll, work, next, time, now);
            return;
        }
        calm = 0;
        roll.load(next, roll.load(next) - its);
        roll.set(next, Math.max(0, roll.level(next) - step), time, false);
        if (sinceBack > 10 * RELAPSE) shy = 1;
        sinceBack = 0;
        wait = PAUSE;
    }

    /** One that has had to wait for a minute runs, and another one waits for it. */
    private void change(Roll roll, List<WorkPoint> work, int next, long time, Shafts now) {
        turn = 0;
        int other = next(roll, work, false);
        if (other < 0 || other == next) return;
        before = now.stress();
        first = until = other;
        roll.set(other, Roll.LOW, time, false);
        calm = 0;
        shy = 1;
        sinceBack = RELAPSE; // it is no mistake when this one is too much after all
        wait = PAUSE;
    }

    /** Which one is the next to come back, or to give way, and -1 for none. The order on the card decides, or who has waited or run for the longest. */
    private int next(Roll roll, List<WorkPoint> work, boolean back) {
        int best = -1;
        for (int i = work.size() - 1; i >= 0; i--) {
            if (back ? roll.level(i) == 0 : roll.level(i) >= Roll.LOW || steps(work.get(i)) == 0) continue;
            if (best < 0 || (c.knows(Talent.FAIR_TURNS) ? roll.since(i) < roll.since(best) : back)) best = i;
        }
        return best;
    }

    /** In how many steps this one can give way, 0 for not at all. */
    private int steps(WorkPoint p) {
        if (p.settings().isEmpty()) return 0;
        ServerLevel level = (ServerLevel) c.level();
        Setting a = p.settings().get(0), b = p.settings().size() > 1 ? p.settings().get(1) : null;
        Dial d = Dials.of(level, p.pos(), a);
        if (d == null || b == null && d.released(a) == null) return 0;
        return b != null && c.knows(Talent.JUST_ENOUGH) && !d.isTurn() && a.row() == b.row() && d.slides(level, p.pos(), p.side(), a) ? Roll.LOW : 1;
    }
}
