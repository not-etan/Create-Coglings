package net.coglings.entity.job;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.function.Function;
import javax.annotation.Nullable;
import net.coglings.Coglings;
import net.coglings.Specialty;
import net.coglings.Talent;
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
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundSetEntityLinkPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.animal.Animal;
import net.minecraft.world.entity.animal.MushroomCow;
import net.minecraft.world.entity.animal.Rabbit;
import net.minecraft.world.entity.animal.Sheep;

/**
 * The wrangler: remembers who lives in the pen around its mark, and leads whoever has got out back in, one at a time and at walking pace. With a Hand Bell a line of them comes along, and with a Lasso it catches wild ones for a pen that is empty or lonely.
 * Its rope is only drawn: the animal walks behind it on a way of its own, since a real Lead pulls in a straight line, and into the fence beside the gate. It never takes an animal that wasn't in the pen within the last day of the game, nor one that is somebody's business.
 */
final class Roundup {
    private static final int LOOK_EVERY = 40, AWAY = 24_000, PATIENCE = 1200, MISSED = 600, MOST = 128, TAUT = 12, SLACK = 5, KNOT = 20, STEP = 10, SETTLE = 100, LINE = 4;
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
    private final Bell bell;
    /** The one it is after, and those that it has on its rope already. */
    @Nullable private Animal stray;
    private final List<Animal> line = new ArrayList<>();
    private int look, age, inside;

    Roundup(Cogling c, WorkJob job, List<WorkCard.Area> areas, Function<ServerLevel, java.util.Collection<Animal>> herd, Bell bell) {
        this.bell = bell;
        this.c = c;
        this.job = job;
        this.areas = areas;
        this.herd = herd;
        approach = new Approach(c);
    }

    void interrupt() {
        drop();
        for (Animal a : List.copyOf(line)) letGo(a);
        age = 0;
        approach.stop();
    }

    /** It is not after that one any more. */
    private void drop() {
        if (stray != null) Claims.release(c.level(), HerdJob.key(stray), c.getUUID());
        stray = null;
    }

    private void letGo(Animal a) {
        if (!line.remove(a)) return;
        Claims.release(c.level(), HerdJob.key(a), c.getUUID());
        rope(a, null);
        a.getNavigation().stop();
    }

    /** Everyone near sees it, but for the animal there is none. */
    private static void rope(Animal a, @Nullable Cogling to) { if (a.level() instanceof ServerLevel l) l.getChunkSource().broadcast(a, new ClientboundSetEntityLinkPacket(a, to)); }

    /** The animal comes along, whatever else it has on its mind. In a line each walks behind the one in front of it: two abreast would get stuck in the gate. */
    private void follow(Animal a, @Nullable BlockPos in) {
        int i = line.indexOf(a);
        net.minecraft.world.entity.Entity before = i == 0 ? c : line.get(i - 1);
        double far = a.distanceTo(before), gap = i == 0 ? 1.7 : 1.3;
        if (i > 0) in = null;
        a.goalSelector.disableControlFlag(Goal.Flag.MOVE); // it gets it back by itself soon after
        if (in != null) {
            if (c.tickCount % STEP == 0) a.getNavigation().moveTo(in.getX() + 0.5, in.getY(), in.getZ() + 0.5, 1.15);
        } else if (far < gap) a.getNavigation().stop();
        else if (c.tickCount % STEP == 0 || a.getNavigation().isDone()) a.getNavigation().moveTo(before, far > SLACK ? 1.4 : 1.15);
        if (c.tickCount % KNOT == 0) rope(a, c); // also for those who have only just come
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
        bell.mind(level, areas, herd.apply(level));
        Animal best = nearest(level, now, Double.MAX_VALUE);
        if (best == null && c.is(Specialty.LASSO) && now >= wildAt) {
            wildAt = now + WILD_EVERY;
            best = wild(level, null, c.knows(Talent.LONG_ROPE) ? WILD_FAR : WILD);
        }
        take(level, best);
        age = inside = 0;
    }

    /** One of its own that is out, and nobody else is after. */
    @Nullable
    private Animal nearest(ServerLevel level, long now, double least) {
        Animal best = null;
        for (Map.Entry<UUID, Long> e : ours.entrySet()) {
            if (e.getValue() == now || missed.containsKey(e.getKey()) || !(level.getEntity(e.getKey()) instanceof Animal a) || !a.isAlive() || line.contains(a) || HerdJob.isOnesOwn(a) || !a.canBeLeashed() || !isOut(a, 1)) continue;
            double d = c.distanceToSqr(a);
            if (d >= least || !Claims.isFree(level, HerdJob.key(a), c.getUUID()) || !job.usable(Ships.blockAt(a)) && !caught.contains(a.getUUID()) || !job.usable(home(a).pos()) || bell.isOn() && bell.letsRoam(level, outside(a))) continue;
            least = d;
            best = a;
        }
        return best;
    }

    private double outside(Animal a) { return areas.stream().mapToDouble(at -> Bell.outside(at, a)).min().orElse(0); }

    private void take(ServerLevel level, @Nullable Animal a) {
        if (a == null || !Claims.claim(level, HerdJob.key(a), c.getUUID())) return;
        if (!Touch.allowed(a, c.hands(), false)) { // on someone else's land
            missed.put(a.getUUID(), level.getGameTime() + 10 * MISSED);
            Claims.release(level, HerdJob.key(a), c.getUUID());
            return;
        }
        stray = a;
    }

    private CoglingStatus giveUp(ServerLevel level) {
        if (stray != null) missed.put(stray.getUUID(), level.getGameTime() + MISSED);
        for (Animal a : line) missed.put(a.getUUID(), level.getGameTime() + MISSED);
        for (UUID id : caught) if (missed.containsKey(id)) ours.remove(id); // it never lived here
        caught.removeIf(missed::containsKey);
        interrupt();
        return CoglingStatus.UNREACHABLE;
    }

    // ------------------------------------------------------------------------------------------------ with a Lasso

    /** Farm animals that live wild, if nothing speaks against it. */
    private static final TagKey<EntityType<?>> LASSOED = TagKey.create(Registries.ENTITY_TYPE, Coglings.id("lassoed"));
    private static final int WILD_EVERY = 200, WILD = 32, WILD_FAR = 48, FENCE = 8, LOOKS_AT = 4, KINDS = 4;
    private long wildAt;
    /** Those that it has brought, or is bringing, from outside. */
    private final Set<UUID> caught = new HashSet<>();

    /** Somebody's color or kind of fur, if there are several. */
    @Nullable
    private static Object coat(Animal a) { return a instanceof Sheep s ? s.getColor() : a instanceof Rabbit r ? r.getVariant() : a instanceof MushroomCow m ? m.getVariant() : null; }

    /** What its pen still lacks: the mate of somebody who is alone in there, or if it is empty, whoever is nearest. */
    @Nullable
    private Animal wild(ServerLevel level, @Nullable EntityType<?> only, int far) {
        for (WorkCard.Area at : areas) {
            if (at.at().ship().isPresent() || !job.usable(at.at().pos())) continue;
            Map<EntityType<?>, Integer> there = new HashMap<>();
            Map<EntityType<?>, Set<Object>> coats = new HashMap<>();
            for (Animal a : level.getEntitiesOfClass(Animal.class, at.box(3, 3), a -> a.isAlive() && a.getType().is(LASSOED))) {
                if (!a.isBaby()) there.merge(a.getType(), 1, Integer::sum);
                coats.computeIfAbsent(a.getType(), k -> new HashSet<>()).add(String.valueOf(coat(a)));
            }
            for (Animal a : line) {
                there.merge(a.getType(), 1, Integer::sum);
                coats.computeIfAbsent(a.getType(), k -> new HashSet<>()).add(String.valueOf(coat(a)));
            }
            boolean lonely = there.values().stream().anyMatch(n -> n == 1), paints = c.knows(Talent.ONE_OF_EACH), pairs = c.knows(Talent.TWO_BY_TWO) && there.size() < KINDS;
            if (!there.isEmpty() && !lonely && !paints && !pairs) continue;
            List<Animal> l = level.getEntitiesOfClass(Animal.class, at.box(12, 12).inflate(far, 0, far), a -> a.isAlive() && !a.isBaby() && a.getType().is(LASSOED) && (only == null || a.getType() == only) && !missed.containsKey(a.getUUID()) && !line.contains(a)
                && (there.isEmpty() || (lonely ? there.getOrDefault(a.getType(), 0) == 1 : paints && coat(a) != null && there.containsKey(a.getType()) && !coats.get(a.getType()).contains(String.valueOf(coat(a))) || pairs && !there.containsKey(a.getType())))
                && !HerdJob.isOnesOwn(a) && a.canBeLeashed() && isOut(a, 1) && Claims.isFree(level, HerdJob.key(a), c.getUUID()) && !c.travel().isAvoided(a.blockPosition()));
            l.sort(Comparator.comparingDouble(c::distanceToSqr));
            int looked = 0;
            for (Animal a : l) {
                if (++looked > LOOKS_AT) break;
                if (isSomebodys(level, a)) {
                    missed.put(a.getUUID(), level.getGameTime() + 10 * MISSED);
                    continue;
                }
                ours.put(a.getUUID(), level.getGameTime() - 1);
                homes.put(a.getUUID(), at.at());
                caught.add(a.getUUID());
                return a;
            }
            if (only == null) c.setAt(Component.translatable("create_coglings.goggles.no_wild"));
        }
        return null;
    }

    /** With a fence near, or in the care of another Cogling, it is not wild. Better to leave a wild cow beside a fence than to steal one. */
    private boolean isSomebodys(ServerLevel level, Animal a) {
        BlockPos at = a.blockPosition();
        for (BlockPos p : BlockPos.betweenClosed(at.offset(-FENCE, -1, -FENCE), at.offset(FENCE, 1, FENCE))) {
            var s = level.getBlockState(p);
            if (s.is(BlockTags.FENCES) || s.is(BlockTags.FENCE_GATES) || s.is(BlockTags.WALLS)) return true;
        }
        for (Cogling o : level.getEntitiesOfClass(Cogling.class, a.getBoundingBox().inflate(48), o -> o != c && o.shownJob() == Job.HERD))
            for (WorkCard.Area area : o.workCard().areas()) if (area.at().ship().isEmpty() && area.box(3, 3).contains(a.position())) return true;
        return false;
    }

    // ------------------------------------------------------------------------------------------------ at work

    /** How many it leads at once. */
    private int most() { return bell.isOn() ? LINE : c.is(Specialty.LASSO) && c.knows(Talent.DOUBLE_LOOP) ? 2 : 1; }

    private void tie(ServerLevel level, Animal a) {
        line.add(a);
        rope(a, c);
    }

    /** The first is on its rope: who else comes along? */
    private void others(ServerLevel level) {
        long now = level.getGameTime();
        if (bell.isOn()) {
            double far = 12;
            while (line.size() < most() && nearest(level, now, far * far) instanceof Animal a) {
                take(level, a);
                if (stray != a) continue; // it is not to be had
                stray = null;
                tie(level, a);
            }
            line.sort(Comparator.comparingDouble(c::distanceToSqr));
            bell.ring(level, line);
        } else if (line.size() < most() && caught.contains(line.get(0).getUUID())) {
            if (wild(level, line.get(0).getType(), 24) instanceof Animal a) {
                take(level, a);
                approach.stop();
            }
        }
    }

    /** The newcomer and the one that was waiting for it get on at once, and that without any feed. */
    private void sweetTalk(ServerLevel level, Animal a) {
        for (Animal b : herd.apply(level)) if (b != a && b.getType() == a.getType() && !b.isBaby() && b.getAge() == 0 && a.getAge() == 0 && b.canFallInLove() && a.canFallInLove() && !line.contains(b)) {
            a.setInLove(c.hands());
            b.setInLove(c.hands());
            return;
        }
    }

    CoglingStatus tick(ServerLevel level) {
        bell.tick(level);
        if (stray != null && (!stray.isAlive() || stray.level() != level || !Claims.claim(level, HerdJob.key(stray), c.getUUID()) || stray.isLeashed() || stray.isPassenger())) drop(); // someone else was quicker
        for (Animal a : List.copyOf(line)) if (!a.isAlive() || a.level() != level || !Claims.claim(level, HerdJob.key(a), c.getUUID()) || a.isLeashed() || a.isPassenger()) letGo(a);
        if (stray == null && line.isEmpty()) {
            if (look-- <= 0) {
                look = LOOK_EVERY;
                survey(level);
            }
            if (stray == null) return job.unreachableOr(CoglingStatus.NOTHING);
        }
        if (++age > PATIENCE) return giveUp(level);
        if (stray != null) {
            for (Animal a : line) follow(a, null);
            switch (approach.to(stray, REACH)) {
                case MOVING -> { return CoglingStatus.WALKING; }
                case FAILED -> {
                    if (line.isEmpty()) return giveUp(level);
                    missed.put(stray.getUUID(), level.getGameTime() + MISSED);
                    drop();
                    return CoglingStatus.WORKING;
                }
                case ARRIVED -> { }
            }
            Animal a = stray;
            if (!isOut(a, 0)) { // it has found its way by itself
                drop();
                return CoglingStatus.WORKING;
            }
            stray = null;
            tie(level, a);
            c.act(Ships.blockAt(a));
            age = inside = 0;
            if (line.size() == 1) others(level);
            return CoglingStatus.WORKING;
        }
        double far = 0;
        for (Animal a : List.copyOf(line)) {
            double d = c.distanceTo(a);
            if (d > (bell.isOn() ? 2 * TAUT : TAUT)) letGo(a); // it has to go back for it
            else far = Math.max(far, d);
        }
        if (line.isEmpty()) return CoglingStatus.WALKING;
        WorkPoint home = home(line.get(0));
        Travel.Result r = c.travel().near(home.pos(), 2.2); // right up to it, and out of the gate's way
        if (r == Travel.Result.FAILED && c.travel().inReach(home.pos())) r = Travel.Result.ARRIVED;
        switch (r) {
            case MOVING -> {
                for (Animal a : line) follow(a, null);
                if (far > SLACK + 1.5 * (line.size() - 1)) c.getNavigation().stop(); // it waits for those that dawdle
                return CoglingStatus.WALKING;
            }
            case FAILED -> { return giveUp(level); }
            case ARRIVED -> {
                c.travel().stop();
                for (Animal a : line) follow(a, BlockPos.containing(Ships.centre(level, home.pos()))); // past it, and in
            }
        }
        inside++;
        for (Animal a : List.copyOf(line)) {
            // right up to the middle as well: one left beside the gate would be out again with the next to open it
            if (isOut(a, -0.3) || a.position().distanceToSqr(Ships.centre(level, home.pos())) > DEEP * DEEP && inside < SETTLE * line.size()) continue;
            ours.put(a.getUUID(), level.getGameTime());
            bell.settle(a);
            if (caught.remove(a.getUUID())) {
                c.award("step/lasso");
                if (c.knows(Talent.SWEET_TALK)) sweetTalk(level, a);
            }
            c.act(Ships.blockAt(a));
            c.service().add(Job.HERD, 1);
            c.award("job/wrangler");
            letGo(a);
            inside = 0;
        }
        if (!line.isEmpty()) return CoglingStatus.WALKING;
        interrupt();
        look = 10;
        return CoglingStatus.WORKING;
    }

    /** The one on its rope that is farthest behind. Gates stay open until it is through. */
    @Nullable Animal led() { return line.stream().max(Comparator.comparingDouble(c::distanceToSqr)).orElse(null); }
}
