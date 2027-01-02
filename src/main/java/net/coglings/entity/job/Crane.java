package net.coglings.entity.job;

import java.util.Map;
import java.util.WeakHashMap;
import net.coglings.CoglingsConfig;
import net.coglings.Specialty;
import net.coglings.Talent;
import net.coglings.entity.Cogling;
import net.minecraft.core.BlockPos;

/** The Folding Crane: how far somebody can hand a block to where it goes. Also for those who work beside a crane that lends a hand. */
final class Crane {
    private Crane() {}

    private static final int FAR = 18, LONG = 24, CREW = 12, ASK_EVERY = 40;
    private record Asked(long when, int far) {}
    private static final Map<Cogling, Asked> ASKED = new WeakHashMap<>();

    static boolean isOn(Cogling c) { return c.is(Specialty.FOLDING_CRANE); }

    static int reach(Cogling c) {
        int toss = CoglingsConfig.TOSS.get();
        if (isOn(c)) return Math.max(toss, c.knows(Talent.LONG_JIB) ? LONG : FAR);
        long now = c.level().getGameTime();
        Asked a = ASKED.get(c);
        if (a == null || now - a.when >= ASK_EVERY || now < a.when) {
            boolean crane = !c.level().getEntitiesOfClass(Cogling.class, c.getBoundingBox().inflate(CREW), o -> o != c && o.knows(Talent.CRANE_CREW) && !o.isPaused() && java.util.Objects.equals(o.getOwnerUUID(), c.getOwnerUUID())).isEmpty();
            ASKED.put(c, a = new Asked(now, crane ? Math.max(toss, FAR) : toss));
        }
        return a.far;
    }

    /** From here on it is not a toss any more, but a swing of the crane: that takes longer, and more winding. */
    static boolean isSwing(Cogling c, BlockPos to) { return isOn(c) && to.distToCenterSqr(c.position()) > CoglingsConfig.TOSS.get() * CoglingsConfig.TOSS.get(); }

    /** Its chest hangs on the hook as well: it doesn't walk there. */
    static boolean hoists(Cogling c) { return c.knows(Talent.HOIST); }
}
