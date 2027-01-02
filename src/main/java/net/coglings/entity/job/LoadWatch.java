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
    private static final int SURE = 2, PAUSE = 5, LONGEST = 160, RELAPSE = 60;
    private final Cogling c;
    private int over, calm, wait, shy = 1, sinceBack = RELAPSE;
    private float before = -1;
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
                roll.loads.add(Math.max(0, before - now.stress()));
                before = -1;
            }
            return;
        }
        if (high) {
            calm = 0;
            if (++over < SURE) return;
            for (int i = work.size() - 1; i >= 0; i--) {
                int steps = roll.level(i) < Roll.LOW ? steps(work.get(i)) : 0;
                if (steps == 0) continue;
                if (sinceBack < RELAPSE) shy = Math.min(shy * 2, LONGEST); // it came back too soon
                before = now.stress();
                roll.set(i, Math.min(Roll.LOW, roll.level(i) + Roll.LOW / steps), time, false);
                over = 0;
                wait = PAUSE;
                return;
            }
            return;
        }
        over = 0;
        int next = -1;
        for (int i = work.size() - 1; i >= 0; i--) if (roll.level(i) > 0) next = i; // the most important one
        if (next < 0) {
            roll.loads.clear();
            return;
        }
        float its = roll.loads.isEmpty() ? 0 : roll.loads.get(roll.loads.size() - 1);
        calm = now.isOver(1) || now.stress() + its * 1.1F > now.capacity() * (c.knows(Talent.FORESIGHT) ? Shafts.EARLY : 1) ? 0 : calm + 1;
        if (calm < Math.min(LONGEST, (c.knows(Talent.QUICK_BACK) ? 3 : 10) * shy)) return;
        calm = 0;
        if (!roll.loads.isEmpty()) roll.loads.remove(roll.loads.size() - 1);
        int steps = Math.max(1, steps(work.get(next)));
        roll.set(next, Math.max(0, roll.level(next) - Roll.LOW / steps), time, false);
        if (sinceBack > 10 * RELAPSE) shy = 1;
        sinceBack = 0;
        wait = PAUSE;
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
