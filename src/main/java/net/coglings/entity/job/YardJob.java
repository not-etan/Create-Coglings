package net.coglings.entity.job;

import com.simibubi.create.AllSoundEvents;
import java.util.List;
import java.util.Objects;
import javax.annotation.Nullable;
import net.coglings.Specialty;
import net.coglings.Talent;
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
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * The yardmaster: its marks are berths, for cars, boats, and ships on, above and under the water. It gives each vehicle that comes one of them, waves it in, and out again once
 * its cargo is done. Who has which berth is kept in {@link Yards}.
 */
final class YardJob extends WorkJob {
    private static final int HANDS = 12, WAY = 100;
    private static final double NEAR = 12;
    /** How near it has to be to somebody's key, what it winds in a tick, when it starts, and when they are wound. */
    private static final double KEY = 3, LONG = 10, LOW = 0.7, ENOUGH = 0.95;
    private static final int TURN = 60, HEARD = 24, TOLD = 64, RUSH = 400, MENDS = 40, MEND_COST = 40;
    private final java.util.Map<Yards.Berth, Yards.State> was = new java.util.HashMap<>();
    @Nullable private Yards.Berth berth;
    private int walked, hands;

    YardJob(Cogling c, WorkCard card) { super(c, card); }

    @Override
    public void observe() {
        super.observe();
        if (c.isPaused() || c.isCalledOff() || !(c.level() instanceof ServerLevel level)) return;
        List<WorkPoint> marks = work.stream().filter(p -> ticking(p.pos()) && c.inWorkRange(p.pos()) && p.isHere(level)).toList();
        Yards.report(level, c, marks);
        if (c.is(Specialty.STARTING_HANDLE)) looks(level);
    }

    /** Whoever has just come in, and whoever lies there. */
    private void looks(ServerLevel level) {
        List<Yards.Berth> all = Yards.berths(c);
        was.keySet().retainAll(all);
        for (int i = 0; i < all.size(); i++) {
            Yards.Berth b = all.get(i);
            Yards.State before = was.put(b, b.state());
            if (before != null && before != b.state()) {
                if (b.state() == Yards.State.COMING && c.knows(Talent.CALLS_OUT)) {
                    Component text = Component.translatable("create_coglings.yard.comes", b.who(), i + 1);
                    for (Player p : level.players()) if (p.position().distanceTo(Vec3.atCenterOf(b.at)) < TOLD) p.displayClientMessage(text, true);
                    AllSoundEvents.DESK_BELL_USE.playOnServer(level, c.blockPosition(), 0.7F, 1.2F);
                }
                if (b.state() == Yards.State.DOCKED && c.knows(Talent.RINGS_IN)) {
                    AllSoundEvents.DESK_BELL_USE.playOnServer(level, b.at, 1, 1);
                    for (Cogling o : level.getEntitiesOfClass(Cogling.class, new AABB(b.at).inflate(HEARD), o -> o != c && o.isAwake() && Objects.equals(o.getOwnerUUID(), c.getOwnerUUID()))) o.pace().spring(RUSH);
                }
                if (b.state() == Yards.State.LEAVING && c.knows(Talent.GREEN_FLAG) && b.pilot() != null) {
                    Yards.flag(level, b.pilot());
                    level.sendParticles(ParticleTypes.HAPPY_VILLAGER, b.at.getX() + 0.5, b.at.getY() + 1.2, b.at.getZ() + 0.5, 12, 1, 0.4, 1, 0);
                }
            }
            if (b.isIn() && c.tickCount % MENDS == 0 && c.knows(Talent.TUNE_UP) && pilot(level, b) instanceof Cogling o && o.getHealth() < o.getMaxHealth()) {
                o.patch(1);
                c.spend(MEND_COST);
                level.sendParticles(ParticleTypes.WAX_OFF, o.getX(), o.getY() + 0.6, o.getZ(), 4, 0.3, 0.3, 0.3, 0.5);
            }
        }
    }

    @Nullable private static Cogling pilot(ServerLevel level, Yards.Berth b) { return b.pilot() != null && level.getEntity(b.pilot()) instanceof Cogling o && o.isAlive() ? o : null; }

    @Nullable private Cogling key;
    /** Those it can't walk up to. */
    private final java.util.Set<java.util.UUID> high = new java.util.HashSet<>();

    /** With nobody to wave to it goes round with its Starting Handle. */
    @Nullable
    private CoglingStatus winds(ServerLevel level, List<Yards.Berth> all) {
        if (!c.is(Specialty.STARTING_HANDLE) || c.tension() <= Yards.LEAST * c.maxTension()) return null;
        for (Yards.Berth b : all) {
            if (!b.isIn() || !(pilot(level, b) instanceof Cogling o)) continue;
            double share = o.tension() / (double) o.maxTension();
            if (share >= (o == key ? ENOUGH : LOW)) continue;
            boolean up = high.contains(o.getUUID());
            if (up && c.travel().isAvoided(b.at) && c.distanceToSqr(o) > LONG * LONG) continue;
            key = o;
            b.winds(level.getGameTime());
            c.setAt(Component.translatable("create_coglings.goggles.winds_driver", o.getDisplayName()));
            if (!up && c.distanceToSqr(o) > KEY * KEY) switch (c.travel().near(o.blockPosition(), KEY)) {
                case MOVING -> { return CoglingStatus.WALKING; }
                case FAILED -> up = high.add(o.getUUID());
                case ARRIVED -> { }
            }
            if (up && c.distanceToSqr(o) > LONG * LONG) switch (c.travel().near(b.at, KEY)) { // aboard of a ship that lies too high: with a long shaft from the quay
                case MOVING -> { return CoglingStatus.WALKING; }
                case FAILED, ARRIVED -> { continue; }
            }
            c.travel().stop();
            c.faceTo(o.position());
            int n = Math.min(TURN, o.maxTension() - o.tension());
            c.pass(n);
            o.rewind(n);
            if (c.tickCount % 10 == 0) {
                o.showTurn();
                c.swing(o.blockPosition());
                c.service().add(Job.MAINTAIN, 1);
            }
            return CoglingStatus.WORKING;
        }
        key = null;
        if (c.tickCount % 200 == 0) high.clear();
        return null;
    }

    @Override
    public void interrupt() {
        super.interrupt();
        berth = null;
        walked = hands = 0;
    }

    @Override
    public CoglingStatus tick() {
        ServerLevel level = (ServerLevel) c.level();
        List<Yards.Berth> all = Yards.berths(c);
        if (work.isEmpty()) return CoglingStatus.NOTHING;
        if (all.isEmpty()) return unreachableOr(CoglingStatus.STANDBY); // somebody else looks after them
        if (berth == null || hands == 0 && c.tickCount % 20 == 0) {
            Yards.Berth next = Yards.next(c);
            if (next != berth) walked = hands = 0;
            berth = next;
        }
        if (berth == null || berth.state() == Yards.State.FREE) {
            berth = null;
            hands = 0;
            if (winds(level, all) instanceof CoglingStatus s) return s;
            long free = all.stream().filter(b -> b.state() == Yards.State.FREE).count();
            int waiting = Yards.waiting(c);
            c.setAt(waiting > 0 ? Component.translatable("create_coglings.goggles.berths_waiting", free, all.size(), waiting) : Component.translatable("create_coglings.goggles.berths", free, all.size()));
            return CoglingStatus.WATCHING;
        }
        c.setAt(Component.translatable("create_coglings.goggles." + (berth.state() != Yards.State.LEAVING ? "waves_in" : "waves_out"), berth.who()));
        // from further off it will do as well, if it can't get there
        if (hands == 0 && !c.travel().isAvoided(berth.at) && ++walked < WAY && c.travel().near(berth.at, NEAR) == Travel.Result.MOVING) return CoglingStatus.WALKING;
        c.travel().stop();
        c.face(berth.at);
        if (++hands < HANDS) return CoglingStatus.WORKING;
        c.act(berth.at);
        level.sendParticles(ParticleTypes.HAPPY_VILLAGER, c.getX(), c.getY() + c.getBbHeight() + 0.3, c.getZ(), 4, 0.25, 0.1, 0.25, 0);
        Yards.waved(berth);
        c.service().add(Job.MAINTAIN, 1);
        c.award("yardmaster");
        c.award("job/yardmaster");
        berth = null;
        walked = hands = 0;
        return CoglingStatus.WORKING;
    }
}
