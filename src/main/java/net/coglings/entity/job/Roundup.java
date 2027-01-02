package net.coglings.entity.job;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Function;
import javax.annotation.Nullable;
import net.coglings.card.Job;
import net.coglings.card.WorkCard;
import net.coglings.card.WorkPoint;
import net.coglings.entity.Claims;
import net.coglings.entity.Cogling;
import net.coglings.entity.CoglingStatus;
import net.coglings.entity.Travel;
import net.coglings.machine.Touch;
import net.coglings.ships.Ships;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.game.ClientboundSetEntityLinkPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.animal.Animal;

/**
 * The wrangler: remembers who lives in the pen around its mark, and leads whoever has got out back in, one at a time and at walking pace.
 * Its rope is only drawn: the animal walks behind it on a way of its own, since a real Lead pulls in a straight line, and into the fence beside the gate. It never takes an animal that wasn't in the pen within the last day of the game, nor one that is somebody's business.
 */
final class Roundup {
    private static final int LOOK_EVERY = 40, AWAY = 24_000, PATIENCE = 1200, MISSED = 600, MOST = 128, TAUT = 12, SLACK = 5, KNOT = 20, STEP = 10, SETTLE = 100;
    private static final double REACH = 1, DEEP = 2.5;
    private final Cogling c;
    private final WorkJob job;
    private final List<WorkCard.Area> areas;
    /** Those in the area at this moment, whatever the animals. */
    private final Function<ServerLevel, java.util.Collection<Animal>> herd;
    /** Who lives here, and when it was last seen in the pen. */
    private final Map<UUID, Long> ours = new HashMap<>(), missed = new HashMap<>();
    /** The mark at whose pen each was seen. */
    private final Map<UUID, WorkPoint> homes = new HashMap<>();
    private final Approach approach;
    @Nullable private Animal stray;
    private boolean roped;
    private int look, age, inside;

    Roundup(Cogling c, WorkJob job, List<WorkCard.Area> areas, Function<ServerLevel, java.util.Collection<Animal>> herd) {
        this.c = c;
        this.job = job;
        this.areas = areas;
        this.herd = herd;
        approach = new Approach(c);
    }

    void interrupt() {
        if (stray != null) {
            Claims.release(c.level(), HerdJob.key(stray), c.getUUID());
            letGo();
        }
        stray = null;
        age = 0;
        approach.stop();
    }

    private void letGo() {
        if (!roped) return;
        roped = false;
        rope(stray, null);
        stray.getNavigation().stop();
    }

    /** Everyone near sees it, but for the animal there is none. */
    private static void rope(Animal a, @Nullable Cogling to) { if (a.level() instanceof ServerLevel l) l.getChunkSource().broadcast(a, new ClientboundSetEntityLinkPacket(a, to)); }

    /** The animal comes along, whatever else it has on its mind. */
    private void follow(double far, @Nullable BlockPos in) {
        stray.goalSelector.disableControlFlag(Goal.Flag.MOVE); // it gets it back by itself soon after
        if (in != null) {
            if (c.tickCount % STEP == 0) stray.getNavigation().moveTo(in.getX() + 0.5, in.getY(), in.getZ() + 0.5, 1.15);
        } else if (far < 1.7) stray.getNavigation().stop();
        else if (c.tickCount % STEP == 0 || stray.getNavigation().isDone()) stray.getNavigation().moveTo(c, far > SLACK ? 1.4 : 1.15);
        if (c.tickCount % KNOT == 0) rope(stray, c); // also for those who have only just come
    }

    void save(CompoundTag t) {
        CompoundTag l = new CompoundTag();
        ours.entrySet().stream().limit(MOST).forEach(e -> l.putLong(e.getKey().toString(), e.getValue()));
        t.put("Pen", l);
    }

    void load(CompoundTag t) {
        CompoundTag l = t.getCompound("Pen");
        for (String k : l.getAllKeys()) ours.put(UUID.fromString(k), l.getLong(k));
    }

    /** Leaning over the fence is not out yet, nor is it in. */
    private boolean isOut(Animal a, double by) {
        for (WorkCard.Area at : areas) if (at.box(3, 3).inflate(by, 0, by).contains(Ships.toLocal(a.level(), at.at().pos(), a.position()))) return false;
        return true;
    }

    private WorkPoint home(Animal a) { return homes.getOrDefault(a.getUUID(), areas.get(0).at()); }

    private void survey(ServerLevel level) {
        long now = level.getGameTime();
        missed.values().removeIf(t -> t < now);
        for (Animal a : herd.apply(level)) {
            ours.put(a.getUUID(), now);
            for (WorkCard.Area at : areas) if (at.box(3, 3).contains(Ships.toLocal(level, at.at().pos(), a.position()))) homes.put(a.getUUID(), at.at());
        }
        ours.entrySet().removeIf(e -> now - e.getValue() > AWAY);
        homes.keySet().retainAll(ours.keySet());
        double least = Double.MAX_VALUE;
        Animal best = null;
        for (Map.Entry<UUID, Long> e : ours.entrySet()) {
            if (e.getValue() == now || missed.containsKey(e.getKey()) || !(level.getEntity(e.getKey()) instanceof Animal a) || !a.isAlive() || HerdJob.isOnesOwn(a) || !a.canBeLeashed() || !isOut(a, 1)) continue;
            double d = c.distanceToSqr(a);
            if (d >= least || !Claims.isFree(level, HerdJob.key(a), c.getUUID()) || !job.usable(Ships.blockAt(a)) || !job.usable(home(a).pos())) continue;
            least = d;
            best = a;
        }
        if (best == null || !Claims.claim(level, HerdJob.key(best), c.getUUID())) return;
        if (!Touch.allowed(best, c.hands(), false)) { // on someone else's land
            missed.put(best.getUUID(), now + 10 * MISSED);
            return;
        }
        stray = best;
        age = inside = 0;
    }

    private CoglingStatus giveUp(ServerLevel level) {
        missed.put(stray.getUUID(), level.getGameTime() + MISSED);
        interrupt();
        return CoglingStatus.UNREACHABLE;
    }

    CoglingStatus tick(ServerLevel level) {
        if (stray != null && (!stray.isAlive() || stray.level() != level || !Claims.claim(level, HerdJob.key(stray), c.getUUID()))) interrupt();
        if (stray == null) {
            if (look-- <= 0) {
                look = LOOK_EVERY;
                survey(level);
            }
            if (stray == null) return job.unreachableOr(CoglingStatus.NOTHING);
        }
        if (++age > PATIENCE) return giveUp(level);
        if (stray.isLeashed() || stray.isPassenger()) { // someone else was quicker
            interrupt();
            return CoglingStatus.WORKING;
        }
        if (!roped) {
            switch (approach.to(stray, REACH)) {
                case MOVING -> { return CoglingStatus.WALKING; }
                case FAILED -> { return giveUp(level); }
                case ARRIVED -> { }
            }
            if (!isOut(stray, 0)) { // it has found its way by itself
                interrupt();
                return CoglingStatus.WORKING;
            }
            roped = true;
            rope(stray, c);
            c.act(Ships.blockAt(stray));
            return CoglingStatus.WORKING;
        }
        double far = c.distanceTo(stray);
        if (far > TAUT) { // it has to go back for it
            letGo();
            return CoglingStatus.WALKING;
        }
        WorkPoint home = home(stray);
        Travel.Result r = c.travel().near(home.pos(), 2.2); // right up to it, and out of the gate's way
        if (r == Travel.Result.FAILED && c.travel().inReach(home.pos())) r = Travel.Result.ARRIVED;
        switch (r) {
            case MOVING -> {
                follow(far, null);
                if (far > SLACK) c.getNavigation().stop(); // it waits for those that dawdle
                return CoglingStatus.WALKING;
            }
            case FAILED -> { return giveUp(level); }
            case ARRIVED -> {
                c.travel().stop();
                follow(far, BlockPos.containing(Ships.centre(level, home.pos()))); // past it, and in
            }
        }
        // right up to the middle as well: one left beside the gate would be out again with the next to open it
        if (isOut(stray, -0.3) || stray.position().distanceToSqr(Ships.centre(level, home.pos())) > DEEP * DEEP && ++inside < SETTLE) return CoglingStatus.WALKING;
        ours.put(stray.getUUID(), level.getGameTime());
        c.act(Ships.blockAt(stray));
        c.service().add(Job.HERD, 1);
        c.award("job/wrangler");
        interrupt();
        look = 10;
        return CoglingStatus.WORKING;
    }

    /** The one on its rope. Gates stay open until it is through. */
    @Nullable Animal led() { return roped ? stray : null; }
}
