package net.coglings.entity.job;

import com.simibubi.create.content.kinetics.KineticNetwork;
import com.simibubi.create.content.kinetics.crank.HandCrankBlockEntity;
import net.coglings.CoglingsConfig;
import net.coglings.Talent;
import net.coglings.WorkedCrank;
import net.coglings.card.WorkCard;
import net.coglings.entity.Claims;
import net.coglings.entity.Cogling;
import net.coglings.entity.CoglingStatus;
import net.minecraft.core.BlockPos;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.AABB;

/** With a Load Gauge at a crank: it only cranks while the other power on the shaft isn't enough, and as fast as that power turns it. */
final class Reserve {
    private static final int SURE = 20, LONGEST = 16, RELAPSE = 60 * 20;
    private static final double WEARY = 0.3;
    private final Cogling c;
    private final WorkCard card;
    private boolean cranks;
    /** For how long it has been too much, or how long there has been enough without it. */
    private int ticks, shy = 1, speed;
    private long letGo = Long.MIN_VALUE / 2, roused = Long.MIN_VALUE / 2;

    Reserve(Cogling c, WorkCard card) {
        this.c = c;
        this.card = card;
    }

    void reset() {
        cranks = false;
        ticks = 0;
    }

    /** The first moments after a standstill. */
    boolean isRoused() { return c.knows(Talent.EMERGENCY) && c.level().getGameTime() - roused < 400; }

    /** How fast to crank now, 0 for not at all. */
    int speed(HandCrankBlockEntity be, int most) {
        ticks++;
        boolean early = c.knows(Talent.FORESIGHT);
        long now = c.level().getGameTime();
        if (!cranks) {
            boolean dead = be.getTheoreticalSpeed() == 0, over = be.isOverStressed(), relieves = c.knows(Talent.FAIR_TURNS);
            if (!dead && !over) {
                boolean looks = (early || relieves) && now % 20 == 0;
                if (!looks || !(Shafts.at(c.level(), be.getBlockPos(), be) instanceof Shafts s) || !(s.isOver(early ? Shafts.EARLY : 1) || relieves && s.stress() > s.capacity() - tired(be))) {
                    if (!(early || relieves) || looks) ticks = 0;
                    return 0;
                }
                ticks = SURE;
            } else if (c.knows(Talent.EMERGENCY)) {
                ticks = SURE;
                roused = now;
            }
            if (ticks < SURE || !mayChange(be)) return 0;
            shy = now - letGo < RELAPSE ? Math.min(2 * shy, LONGEST) : 1;
            cranks = true;
            ticks = 0;
            speed = pace(be, most);
            return speed;
        }
        if (now % 20 != 0) return Math.min(speed, most);
        speed = pace(be, most);
        Shafts s = Shafts.at(c.level(), be.getBlockPos(), be);
        if (s == null || s.capacity() <= 0 || s.isOver(early ? 0.8F : Shafts.EARLY) || c.knows(Talent.FAIR_TURNS) && s.stress() > s.capacity() - tired(be)) ticks = 0;
        else if (ticks >= (c.knows(Talent.QUICK_BACK) ? 60 : 200) * shy && mayChange(be)) {
            cranks = false;
            ticks = 0;
            letGo = now;
            return 0;
        }
        return speed;
    }

    /** What those at other cranks give who will have to go to a dock soon. */
    private float tired(HandCrankBlockEntity be) {
        float sum = 0;
        for (var g : be.getOrCreateNetwork().sources.keySet())
            if (g != be && g instanceof WorkedCrank && !c.level().getEntitiesOfClass(Cogling.class, new AABB(g.getBlockPos()).inflate(2), o -> o != c && o.status() == CoglingStatus.CRANKING && o.tension() < WEARY * o.maxTension() && g.getBlockPos().equals(o.crank())).isEmpty()) sum += be.getOrCreateNetwork().getActualCapacityOf(g);
        return sum;
    }

    /** Alone as fast as the card says. Beside others as fast as they turn the shaft, because all machines would need more at a higher speed. */
    private int pace(HandCrankBlockEntity be, int most) {
        Shafts s = Shafts.at(c.level(), be.getBlockPos(), be);
        if (s == null || s.capacity() <= 0) return most;
        float others = 0;
        KineticNetwork n = be.getOrCreateNetwork();
        for (var g : n.sources.keySet()) if (g != be && g.getGeneratedSpeed() != 0) others = Math.max(others, Math.abs(g.getGeneratedSpeed() * ratio(be, g)));
        int pace = others == 0 ? most : Mth.clamp((int) others, 1, most);
        if (!c.knows(Talent.JUST_ENOUGH)) return pace;
        float each = Math.max(0.1F, CoglingsConfig.crankPower(32) / 32F);
        return Mth.clamp(Mth.ceil((s.stress() * 1.1F - s.capacity()) / each), 1, pace);
    }

    /** How fast this crank turns for each turn of another source. */
    private static float ratio(HandCrankBlockEntity be, com.simibubi.create.content.kinetics.base.KineticBlockEntity g) {
        float there = g.getTheoreticalSpeed();
        return there == 0 ? 1 : be.getTheoreticalSpeed() / there;
    }

    /** One at a time for each shaft, or all of them would take hold and let go together. */
    private boolean mayChange(HandCrankBlockEntity be) {
        KineticNetwork n = be.getOrCreateNetwork();
        return n == null || n.id == null || Claims.claim(c.level(), BlockPos.of(n.id).offset(0, -90000, 0), c.getUUID());
    }
}
