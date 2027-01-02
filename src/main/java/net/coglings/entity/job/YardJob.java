package net.coglings.entity.job;

import java.util.List;
import javax.annotation.Nullable;
import net.coglings.card.Job;
import net.coglings.card.WorkCard;
import net.coglings.card.WorkPoint;
import net.coglings.entity.Cogling;
import net.coglings.entity.CoglingStatus;
import net.coglings.entity.Travel;
import net.coglings.route.Yards;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;

/**
 * The yardmaster: its marks are berths, for cars, boats, and ships on, above and under the water. It gives each vehicle that comes one of them, goes there to wave it in, and waves it out again once
 * its cargo is done. Who has which berth is kept in {@link Yards}.
 */
final class YardJob extends WorkJob {
    private static final int HANDS = 16, WAY = 160;
    private static final double NEAR = 5;
    @Nullable private Yards.Berth berth;
    private int walked, hands;

    YardJob(Cogling c, WorkCard card) { super(c, card); }

    @Override
    public void observe() {
        super.observe();
        if (c.isPaused() || c.isCalledOff() || !(c.level() instanceof ServerLevel level)) return;
        List<WorkPoint> marks = work.stream().filter(p -> ticking(p.pos()) && c.inWorkRange(p.pos()) && p.isHere(level)).toList();
        Yards.report(level, c, marks);
    }

    @Override
    public void interrupt() {
        super.interrupt();
        berth = null;
        walked = hands = 0;
    }

    @Override public boolean mayLeave() { return berth == null && Yards.berths(c).stream().allMatch(b -> b.state() == Yards.State.FREE); }

    @Override public boolean calls() { return super.calls() || !mayLeave(); }

    @Override
    public CoglingStatus tick() {
        ServerLevel level = (ServerLevel) c.level();
        List<Yards.Berth> all = Yards.berths(c);
        if (work.isEmpty()) return CoglingStatus.NOTHING;
        if (all.isEmpty()) return unreachableOr(CoglingStatus.STANDBY); // somebody else looks after them
        if (berth == null || hands == 0 && c.tickCount % 20 == 0) {
            Yards.Berth next = Yards.next(level, c);
            if (next != berth) walked = hands = 0;
            berth = next;
        }
        if (berth == null || berth.state() != Yards.State.ASKS && berth.state() != Yards.State.DONE) {
            berth = null;
            hands = 0;
            long free = all.stream().filter(b -> b.state() == Yards.State.FREE).count();
            int waiting = Yards.waiting(c);
            c.setAt(waiting > 0 ? Component.translatable("create_coglings.goggles.berths_waiting", free, all.size(), waiting) : Component.translatable("create_coglings.goggles.berths", free, all.size()));
            return CoglingStatus.WATCHING;
        }
        c.setAt(Component.translatable("create_coglings.goggles." + (berth.state() == Yards.State.ASKS ? "waves_in" : "waves_out"), berth.who()));
        // from further off it will do as well, if it can't get there
        if (hands == 0 && !c.travel().isAvoided(berth.at) && ++walked < WAY && c.travel().near(berth.at, NEAR) == Travel.Result.MOVING) return CoglingStatus.WALKING;
        c.travel().stop();
        c.face(berth.at);
        if (++hands < HANDS) return CoglingStatus.WORKING;
        c.act(berth.at);
        level.sendParticles(ParticleTypes.HAPPY_VILLAGER, c.getX(), c.getY() + c.getBbHeight() + 0.3, c.getZ(), 4, 0.25, 0.1, 0.25, 0);
        Yards.signal(level, berth);
        c.service().add(Job.MAINTAIN, 1);
        c.award("yardmaster");
        c.award("job/yardmaster");
        berth = null;
        walked = hands = 0;
        return CoglingStatus.WORKING;
    }
}
