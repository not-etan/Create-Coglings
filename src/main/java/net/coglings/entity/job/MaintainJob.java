package net.coglings.entity.job;

import com.simibubi.create.AllItems;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import javax.annotation.Nullable;
import net.coglings.CoglingsConfig;
import net.coglings.ModRegistry;
import net.coglings.Specialty;
import net.coglings.Talent;
import net.coglings.card.PointMode;
import net.coglings.card.Trade;
import net.coglings.card.WorkCard;
import net.coglings.card.WorkPoint;
import net.coglings.entity.Claims;
import net.coglings.entity.Cogling;
import net.coglings.entity.CoglingStatus;
import net.coglings.entity.ItemPort;
import net.coglings.machine.DeepSeasDials;
import net.coglings.ships.Ships;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.neoforged.neoforge.common.util.BlockSnapshot;
import net.neoforged.neoforge.event.EventHooks;

/**
 * Looks after the other Coglings around its mark, or all over the ship that the mark is on: turns the key of those that ran down, tops up those at work from its Winding Pack, and repairs damaged ones with andesite alloy.
 * On a submarine it also hammers cracks out of the hull and puts lost hull blocks back. Material comes from the marked inventories.
 */
public class MaintainJob extends WorkJob {
    private enum Kind { FILL, WIND, TOP, MEND, REPAIR }
    /** What to do where. The need is what it takes along, if anything. */
    private record Task(Kind kind, BlockPos at, @Nullable Cogling mate, Item need) {}
    private record Hull(BlockState state, long seen) {}

    /** What a run down crewmate gets: enough for the walk to a dock. The mechanic's own spring pays for every bit of it. */
    private static final int TURNS = 50;
    private static final int BLOW = 40, BLOW_COST = 5, LOOK_EVERY = 10, REMEMBER = 6000, WITHOUT = 200;

    private final List<WorkPoint> supplies;
    /** What it does and nothing else, or null for all of it. */
    @Nullable private final Trade only;
    /** For the buildings around it. The crew comes first. */
    private final Rebuild rebuild;
    private final Lamps lamps;
    private final Sponges sponges;
    private final Breath breath;
    private final Care care;
    private final Ward ward;
    private final Smithy smithy;
    private final Garden garden;
    private final Polish polish;
    private final Hook hook;
    private final Rescue rescue;
    private final PumpHose hose;
    private final Rivets rivets;
    /** Hull blocks that were cracked when last seen, so that it knows what belongs into a hole. */
    private final Map<BlockPos, Hull> hull = new HashMap<>();
    /** Things that no marked inventory had, and until when it doesn't ask again. */
    private final Map<Item, Long> missing = new HashMap<>();
    @Nullable private Task task;
    @Nullable private WorkPoint store;
    private int look, swing, given;
    /** How long it has been after someone it wants to top up, and how long it has kept them waiting. Those it couldn't catch are left alone until then. */
    private int chase, hold;
    private final Map<UUID, Long> missed = new HashMap<>();
    private static final int CHASE = 400, HOLD = 100, NEAR = 4;
    /** Whoever whistled for it, and until when it listens. */
    @Nullable private Cogling caller;
    private long callUntil, stayUntil;
    private boolean homing;
    private static final int LISTEN = 1200;

    /** What a Precision Signal Whistle calls others for, the worst first. */
    public enum Help {
        HURT, FIRE, WRECK;

        /** A place in there where it is needed, or null. */
        @Nullable
        public BlockPos where(ServerLevel level, Cogling by, net.minecraft.world.phys.AABB around) {
            return switch (this) {
                case HURT -> Care.hurt(level, by.getBoundingBox().inflate(8, 5, 8));
                case FIRE -> net.coglings.CoglingsConfig.DOUSE.get() ? Rebuild.burning(level, around) : null;
                case WRECK -> net.coglings.entity.Wreckage.in(level, List.of(around)).stream().findFirst().map(net.coglings.entity.Wreckage.Lost::pos).orElse(null);
            };
        }
    }

    /** Where somebody has whistled for it, and until when that place is looked after as if it were on its card. */
    @Nullable private BlockPos errand;
    private long errandUntil;

    public boolean helps(Help h) {
        return !work.isEmpty() && switch (h) { case HURT -> only == Trade.MEDIC; case FIRE -> does(Trade.FIREFIGHTER); case WRECK -> only == null && card.rebuilds(); };
    }

    public void send(BlockPos where) {
        errand = where.immutable();
        errandUntil = c.level().getGameTime() + LISTEN / 2;
        look = 0;
    }

    /** What counts as that place. */
    private static net.minecraft.world.phys.AABB around(BlockPos p) { return new net.minecraft.world.phys.AABB(p).inflate(8, 5, 8); }

    /** Somebody has whistled for this already, and it sees to it. */
    public boolean isSentTo(BlockPos p) { return errand() != null && around(errand).contains(p.getCenter()); }

    @Nullable
    BlockPos errand() {
        if (errand != null && c.level().getGameTime() > errandUntil) errand = null;
        return errand;
    }

    public void call(Cogling mate) {
        caller = mate;
        callUntil = c.level().getGameTime() + LISTEN;
        look = 0;
    }

    public MaintainJob(Cogling c, WorkCard card) {
        super(c, card);
        supplies = card.points(PointMode.TAKE);
        only = card.trade() != null && card.trade().isSpecialist() ? card.trade() : null;
        rebuild = new Rebuild(c, this, card);
        lamps = new Lamps(c, this, card);
        sponges = new Sponges(c, this, card);
        breath = new Breath(c, this, work, card.radius());
        care = new Care(c, this, card);
        ward = new Ward(c);
        smithy = new Smithy(c, this, card);
        garden = new Garden(c, this, card);
        polish = new Polish(c, this, card);
        hook = new Hook(c);
        rescue = new Rescue(c, this, card, hook);
        hose = rebuild.hose = new PumpHose(c, this, card);
        rivets = new Rivets(c, this, card);
        rebuild.keeps = s -> lamps.needs(s) || sponges.needs(s);
    }

    @Override
    public void interrupt() {
        super.interrupt();
        drop();
        rebuild.interrupt();
        lamps.interrupt();
        sponges.interrupt();
        breath.interrupt();
        care.interrupt();
        ward.interrupt();
        smithy.interrupt();
        garden.interrupt();
        polish.interrupt();
        rescue.interrupt();
        hose.interrupt();
        rivets.interrupt();
    }

    /** A player holds something worn out to a quartermaster. */
    public void accept(net.minecraft.world.entity.player.Player p, ItemStack held) { smithy.accept(p, held); }

    /** What some of them do on the road as well, for the player they came along with. Null when it only has to follow. */
    @Nullable
    public CoglingStatus along(net.minecraft.world.entity.player.Player p, boolean calm) {
        if (only == Trade.TIDE_WATCHER) breath.along((ServerLevel) c.level());
        return only == Trade.MEDIC && c.is(Specialty.DOCTORS_BAG) ? care.along(p, calm) : null;
    }

    /** Looks after its mates, and not after one thing only. */
    public boolean isMechanic() { return only == null; }

    private boolean does(Trade t) { return only == null || only == t; }

    private static final int LISTEN_EVERY = 4;
    private int listen;

    /** Somebody is hurt or short of air, something burns, or a mate has whistled for it. Everything else can wait for its next look. */
    @Override
    public boolean calls() {
        if (super.calls()) return true;
        if (work.isEmpty()) return false;
        ServerLevel level = (ServerLevel) c.level();
        if (does(Trade.TIDE_WATCHER) && breath.calls(level)) return true;
        if (listen-- > 0) return false; // asked every five ticks
        listen = LISTEN_EVERY - 1;
        return only == Trade.MEDIC && care.calls(level) || does(Trade.FIREFIGHTER) && rebuild.burns(level) || errand() != null && helps(Help.WRECK) && Help.WRECK.where(level, c, around(errand)) != null || only == null && caller != null && caller.isAlive() && level.getGameTime() < callUntil;
    }

    private void drop() {
        if (task != null) {
            Claims.release(c.level(), key(task), c.getUUID());
            if (given > 0 && task.mate != null && task.mate.isAlive()) task.mate.rewind(given); // what went into it stays in it
        }
        task = null;
        store = null;
        swing = given = chase = hold = 0;
        rope = 0;
        second = null;
    }

    /** With a Rescue Hook: from how far it tries to get a line to a mate that it can't walk to, or 0. */
    private double rope;
    /** With both keys: the other one that is wound. */
    @Nullable private Cogling second;
    /** Mates far away that have run down, and when it asks again. */
    private List<Cogling> calls = List.of();
    private long callsAt;
    private static final double ANSWERS = 48, STAYS = 8, KEY = 5, BESIDE = 3;

    private static int gift() { return CoglingsConfig.gift(); }

    /** A new load when there is nothing else to do; before mending buildings only when the pack is nearly empty. */
    @Override
    public boolean wantsPack() {
        int all = c.packs().chargeLimit();
        return only == null && all > 0 && task == null && c.packs().charge() < all * (c.status() == CoglingStatus.NOTHING ? 0.9 : 0.25);
    }

    @Nullable private UUID ship() { return work.isEmpty() ? null : Ships.of(c.level(), work.get(0).pos()); }

    /** A hull block goes from cracked to gone in between two looks, so cracks are noted all the time. */
    @Override
    public void observe() {
        rebuild.observe();
        lamps.observe((ServerLevel) c.level());
        sponges.observe((ServerLevel) c.level());
        polish.observe();
        UUID ship = c.tickCount % 10 == 0 ? ship() : null;
        if (ship == null) return;
        long now = c.level().getGameTime();
        for (BlockPos p : DeepSeasDials.cracks(ship).keySet()) {
            BlockState s = c.level().getBlockState(p);
            if (!s.canBeReplaced() && !s.hasBlockEntity()) hull.put(p.immutable(), new Hull(s, now));
        }
        hull.entrySet().removeIf(e -> now - e.getValue().seen > REMEMBER || now - e.getValue().seen > 40 && c.level().getBlockState(e.getKey()) == e.getValue().state);
    }

    @Override @Nullable public net.minecraft.world.item.ItemStack checklist() { return rebuild.checklist((ServerLevel) c.level()); }
    @Override public int loadLimit() { return only == Trade.GARDENER ? garden.loadLimit() : 0; }
    @Override public void spill() {
        rebuild.spill();
        if (only == Trade.GARDENER) garden.spill();
    }

    @Override public void save(net.minecraft.nbt.CompoundTag t) {
        rebuild.save(t);
        smithy.save(t);
        if (only == Trade.GARDENER) garden.save(t);
        if (breath.air > 0) t.putInt("Air", breath.air);
    }
    @Override public void load(net.minecraft.nbt.CompoundTag t) {
        rebuild.load(t);
        smithy.load(t);
        garden.load(t);
        breath.air = t.getInt("Air");
    }

    @Override
    public CoglingStatus tick() {
        if (work.isEmpty()) return CoglingStatus.NOTHING;
        ServerLevel level = (ServerLevel) c.level();
        if (only == Trade.MEDIC || only == Trade.QUARTERMASTER || only == Trade.GARDENER || only == Trade.POLISHER) {
            if (c.is(Specialty.HOT_WATER_BOTTLE)) return goHome(level) ? CoglingStatus.WALKING : ward.tick(level) ? CoglingStatus.WORKING : CoglingStatus.NOTHING;
            CoglingStatus s = only == Trade.MEDIC ? care.tick(level) : only == Trade.QUARTERMASTER ? smithy.tick(level) : only == Trade.GARDENER ? garden.tick(level) : polish.tick(level);
            return s != null ? s : goHome(level) ? CoglingStatus.WALKING : unreachableOr(CoglingStatus.NOTHING);
        }
        if (does(Trade.TIDE_WATCHER) && breath.calls(level)) { // a diver can't wait
            if (task != null) drop();
            return breath.hurry(level);
        }
        if (only == Trade.FIREFIGHTER) {
            CoglingStatus s = rescue.tick(level); // people first
            if (s != null) return s;
        } else if (hook.isBusy()) {
            CoglingStatus s = hook.tick(level);
            if (s != null) return s;
        }
        if (task != null && !isStillNeeded(level, task)) drop();
        if (task == null) {
            if (look-- <= 0) {
                look = LOOK_EVERY;
                if (only == null) choose(level);
                if (task != null) rebuild.interrupt();
            }
            if (task == null) {
                CoglingStatus s = only == null ? rivets.tick(level) : null;
                if (s != null) return s;
                s = rebuild.tick();
                if (s != null) return s;
                s = c.is(Specialty.PUMP_HOSE) ? hose.idle(level) : null;
                if (s != null) return s;
                if (Ring.fish(c)) return CoglingStatus.WORKING;
                s = does(Trade.TIDE_WATCHER) ? breath.prepare(level) : null;
                if (s != null) return s;
                s = does(Trade.MOPPER) ? sponges.tick(level) : null;
                if (s != null) return s;
                s = does(Trade.LAMPLIGHTER) ? lamps.tick(level) : null; // last of all: a dark corner can wait
                if (s != null) return s;
                return goHome(level) ? CoglingStatus.WALKING : unreachableOr(CoglingStatus.NOTHING);
            }
        }
        if (!Claims.claim(level, key(task), c.getUUID())) {
            drop();
            return CoglingStatus.WALKING;
        }
        if (task.need != Items.AIR && !holds(task.need)) return fetch();
        BlockPos at = task.mate != null ? Ships.blockAt(task.mate) : task.at;
        boolean keys = task.kind == Kind.TOP && c.knows(Talent.LONG_KEY), afar = task.kind == Kind.REPAIR && rivets.hits(task.mate) || keys && c.distanceTo(task.mate) < KEY && c.hasLineOfSight(task.mate);
        if (rope > 0) return pull(level, at);
        if (task.kind == Kind.TOP && !keys && hold < HOLD && c.distanceToSqr(task.mate) < NEAR * NEAR) {
            hold++;
            task.mate.holdStill();
        }
        if (!afar && (task.mate == null || task.mate != c && c.distanceToSqr(task.mate) > 1.7 * 1.7)) switch (c.travel().upTo(at)) {
            case MOVING -> {
                if (task.kind == Kind.TOP && ++chase > CHASE) {
                    missed.put(task.mate.getUUID(), level.getGameTime() + CHASE);
                    drop();
                }
                return CoglingStatus.WALKING;
            }
            case FAILED -> {
                if (c.is(Specialty.RESCUE_HOOK) && (task.kind == Kind.WIND || task.kind == Kind.TOP)) {
                    c.travel().forgive(at);
                    rope = hook.reach();
                    return CoglingStatus.WALKING;
                }
                if (task.kind == Kind.TOP) missed.put(task.mate.getUUID(), level.getGameTime() + CHASE);
                drop();
                return CoglingStatus.UNREACHABLE;
            }
            case ARRIVED -> { }
        }
        c.travel().stop();
        if (task.mate != c) c.face(at);
        swing++;
        if (swing % 10 == 5) c.swing(at);
        switch (task.kind) {
            case WIND -> {
                int turn = gift() / TURNS * twists();
                c.pass(turn); // music saves none of a gift, or two mechanics could wind each other for ever
                given += turn;
                task.mate.turnKey();
                if (swing >= TURNS / twists()) finished();
            }
            case TOP -> { // from half to full in the same time as above
                int turn = Math.min(Math.min(c.packs().spare(), task.mate.maxTension() - task.mate.tension()), Math.max(1, twists() * task.mate.maxTension() / (2 * TURNS)));
                c.packs().setCharge(c.packs().charge() - turn);
                task.mate.rewind(turn);
                task.mate.turnKey();
                if (c.knows(Talent.TWO_KEYS)) both(level);
                if (task.mate.tension() >= task.mate.maxTension() || c.packs().spare() <= 0) finished();
            }
            case REPAIR -> {
                if (swing < BLOW) break;
                use(task.need);
                if (c.is(Specialty.RIVET_GUN)) rivets.patch(task.mate, CoglingsConfig.REPAIR.get().floatValue(), new ItemStack(task.need), mates(level, ship()));
                else task.mate.patch(CoglingsConfig.REPAIR.get().floatValue());
                finished();
            }
            case MEND -> {
                if (swing < BLOW) break;
                swing = 0;
                UUID ship = ship();
                if (ship == null || !DeepSeasDials.mend(level, ship, task.at)) { finish(); break; }
                c.spend(CoglingsConfig.ACTION_COST.get() * BLOW_COST);
                level.playSound(null, at, SoundEvents.ANVIL_USE, SoundSource.NEUTRAL, 0.25F, 1.5F);
            }
            case FILL -> {
                if (swing < 2 * BLOW) break;
                Hull was = hull.remove(task.at);
                if (was != null && place(level, task.at, was.state)) {
                    use(task.need);
                    c.spend(CoglingsConfig.ACTION_COST.get() * BLOW_COST);
                    finished();
                } else finish();
            }
        }
        return CoglingStatus.WORKING;
    }

    private int twists() { return c.knows(Talent.QUICK_KEY) ? 3 : 1; }

    /** Whoever stands beside the one it winds gets the other key. */
    private void both(ServerLevel level) {
        if (second != null && (!second.isAlive() || second.tension() >= second.maxTension() || second.distanceTo(task.mate) > BESIDE)) second = null;
        if (second == null && swing % 5 == 1) for (Cogling m : level.getEntitiesOfClass(Cogling.class, task.mate.getBoundingBox().inflate(BESIDE), m -> m != c && m != task.mate && isOurs(m) && (m.needsKey() || m.wantsTopUp(0.9)))) if (second == null || m.tension() < second.tension()) second = m;
        if (second == null) return;
        int turn = Math.min(Math.min(c.packs().spare(), second.maxTension() - second.tension()), Math.max(1, twists() * second.maxTension() / (2 * TURNS)));
        c.packs().setCharge(c.packs().charge() - turn);
        second.rewind(turn);
        second.turnKey();
        if (!c.knows(Talent.LONG_KEY)) second.holdStill();
        if (c.knows(Talent.GOOD_START)) second.pace().spurt(GOOD);
    }
    private static final int GOOD = 400;

    /** To a mate in a pit or on a ledge there is no way. It goes as near as it can, and throws a line. */
    private CoglingStatus pull(ServerLevel level, BlockPos at) {
        Cogling m = task.mate;
        if (hook.throwTo(m)) {
            rope = 0;
            swing = 0;
            return CoglingStatus.WORKING;
        }
        switch (c.travel().near(at, rope)) {
            case MOVING -> { return CoglingStatus.WALKING; }
            case FAILED -> rope = 0;
            case ARRIVED -> {
                rope -= 2;
                if (rope >= 2) return CoglingStatus.WALKING; // closer, it may see better from there
            }
        }
        missed.put(m.getUUID(), level.getGameTime() + WITHOUT);
        drop();
        return CoglingStatus.UNREACHABLE;
    }

    /** After a call from afar it goes back to where its own mates are. One with a seat of its own goes there instead. */
    private boolean goHome(ServerLevel level) {
        if (c.isPassenger() || ship() != null || !card.points(net.coglings.card.PointMode.POST).isEmpty() || level.getGameTime() < stayUntil) return false;
        int r = card.radius();
        // sideways only: a mark high up on a wall is still the middle of its area, and it can't stand in the air beside it
        if (!homing && work.stream().anyMatch(p -> Math.pow(p.pos().getX() + 0.5 - c.getX(), 2) + Math.pow(p.pos().getZ() + 0.5 - c.getZ(), 2) <= r * r)) return false;
        homing = true;
        switch (c.travel().upTo(work.get(0).pos())) {
            case MOVING -> { return true; }
            case FAILED -> stayUntil = level.getGameTime() + 200;
            case ARRIVED -> c.travel().stop();
        }
        homing = false;
        return false;
    }

    private void finish() {
        drop();
        look = 0;
    }

    // ------------------------------------------------------------------------------------------------ what needs doing

    private void choose(ServerLevel level) {
        UUID ship = ship();
        Task best = null;
        double least = Double.MAX_VALUE;
        if (ship != null) {
            for (Map.Entry<BlockPos, Hull> e : hull.entrySet()) if (level.getBlockState(e.getKey()).canBeReplaced()) {
                Task t = new Task(Kind.FILL, e.getKey(), null, e.getValue().state.getBlock().asItem());
                double cost = cost(t, 0);
                if (t.need != Items.AIR && cost < least && possible(t)) { best = t; least = cost; }
            }
            for (Map.Entry<BlockPos, Integer> e : DeepSeasDials.cracks(ship).entrySet()) {
                Task t = new Task(Kind.MEND, e.getKey().immutable(), null, Items.AIR);
                double cost = cost(t, 1000 * (5 - e.getValue()));
                if (cost < least && possible(t)) { best = t; least = cost; }
            }
        }
        if (caller != null && (!caller.isAlive() || level.getGameTime() > callUntil)) caller = null;
        java.util.Set<Cogling> mates = new java.util.LinkedHashSet<>(mates(level, ship));
        if (caller != null && isOurs(caller) && java.util.Objects.equals(Ships.under(caller), ship)) mates.add(caller);
        missed.values().removeIf(t -> t <= level.getGameTime());
        boolean pack = c.packs().spare() >= Math.min(gift(), c.packs().chargeLimit() / 8) && c.packs().spare() > 0;
        for (Cogling mate : mates) {
            boolean key = mate != c && mate.needsKey();
            if (pack && mate != c && (key || mate.wantsTopUp(c.is(Specialty.FIELD_WINDER) ? 0.75 : 0)) && !missed.containsKey(mate.getUUID())) {
                Task t = new Task(Kind.TOP, Ships.blockAt(mate).immutable(), mate, Items.AIR);
                double cost = cost(t, key || net.coglings.route.Yards.isExpected(mate) ? 2500 : 3000 + 1000.0 * mate.tension() / mate.maxTension()); // whoever has least left comes first
                if (cost < least && possible(t)) { best = t; least = cost; }
                continue;
            }
            boolean down = key && c.tension() > gift() + c.maxTension() / 4 && !missed.containsKey(mate.getUUID());
            if (!down && mate.getHealth() > mate.getMaxHealth() - Math.min(CoglingsConfig.REPAIR.get(), mate.getMaxHealth() / 2)) continue;
            Task t = new Task(down ? Kind.WIND : Kind.REPAIR, Ships.blockAt(mate).immutable(), mate, down ? Items.AIR : AllItems.ANDESITE_ALLOY.get());
            double cost = cost(t, down ? 2500 : 6000);
            if (cost < least && possible(t)) { best = t; least = cost; }
        }
        if (best == null || !Claims.claim(level, key(best), c.getUUID())) return;
        task = best;
        homing = false;
        swing = given = chase = hold = 0;
    }

    /** What only one mechanic at a time looks after. A crewmate isn't the block it is in: that may be the seat it has claimed itself. No block is that deep down. */
    private static BlockPos key(Task t) { return t.mate == null ? t.at : new BlockPos(t.mate.getId(), -100000, 0); }

    private double cost(Task t, double rank) { return rank + Math.sqrt(t.at.distToCenterSqr(c.travel().seenFrom(t.at))); }

    /** The most urgent first, so the order of these questions matters less than that the cheap ones come first. */
    private boolean possible(Task t) {
        return usable(t.at) && Claims.isFree(c.level(), key(t), c.getUUID()) && (t.need == Items.AIR || holds(t.need) || missing.getOrDefault(t.need, 0L) <= c.level().getGameTime() && (storeWith(t.need) != null || net.coglings.entity.Toolbox.has(c, s -> s.is(t.need))));
    }

    private List<Cogling> mates(ServerLevel level, @Nullable UUID ship) {
        if (ship != null) return List.copyOf(level.getEntities(ModRegistry.COGLING.get(), m -> isOurs(m) && ship.equals(Ships.under(m))));
        java.util.Set<Cogling> l = new java.util.LinkedHashSet<>();
        for (WorkPoint p : work) l.addAll(level.getEntitiesOfClass(Cogling.class, new AABB(p.pos()).inflate(card.radius(), c.is(Specialty.RESCUE_HOOK) ? 12 : 3, card.radius()), this::isOurs));
        if (c.knows(Talent.ON_CALL)) {
            if (level.getGameTime() >= callsAt) {
                callsAt = level.getGameTime() + 100;
                calls = level.getEntitiesOfClass(Cogling.class, c.getBoundingBox().inflate(ANSWERS, 24, ANSWERS), m -> isOurs(m) && m != c && m.needsKey());
            }
            for (Cogling m : calls) if (isOurs(m) && (m.needsKey() || c.distanceToSqr(m) < STAYS * STAYS)) l.add(m); // once there it does the rest too
        }
        return List.copyOf(l);
    }

    private void finished() {
        if (c.knows(Talent.GOOD_START) && task.mate != null && (task.kind == Kind.WIND || task.kind == Kind.TOP)) task.mate.pace().spurt(GOOD);
        c.service().add(net.coglings.card.Job.MAINTAIN, 1);
        finish();
    }

    private boolean isOurs(Cogling m) { return m.isAlive() && java.util.Objects.equals(m.getOwnerUUID(), c.getOwnerUUID()); }

    private boolean isStillNeeded(ServerLevel level, Task t) {
        return switch (t.kind) {
            case WIND -> t.mate.isAlive() && t.mate.needsKey();
            case TOP -> t.mate.isAlive() && !t.mate.isAtDock() && t.mate.tension() < t.mate.maxTension() && c.packs().spare() > 0;
            case REPAIR -> t.mate.isAlive() && t.mate.getHealth() < t.mate.getMaxHealth();
            case MEND -> ship() instanceof UUID ship && DeepSeasDials.cracks(ship).containsKey(t.at);
            case FILL -> hull.containsKey(t.at) && level.getBlockState(t.at).canBeReplaced();
        };
    }

    // ------------------------------------------------------------------------------------------------ material

    private boolean holds(Item i) { return c.load().countItem(i) > 0; }

    private void use(Item i) {
        if (i == Items.AIR) return;
        c.load().removeItemType(i, 1);
        c.loadChanged();
    }

    @Nullable
    private WorkPoint storeWith(Item i) {
        for (WorkPoint p : supplies) if (usable(p.pos()) && c.port(p) instanceof ItemPort port) for (int k = 0; k < port.slots(); k++) if (port.peek(k, 1).is(i)) return p;
        return null;
    }

    private CoglingStatus fetch() {
        if (net.coglings.entity.Toolbox.give(c, s -> s.is(task.need), 4) > 0) return CoglingStatus.WORKING;
        if (store == null) store = storeWith(task.need);
        if (store == null || !makeRoom()) {
            missing.put(task.need, c.level().getGameTime() + WITHOUT);
            Wishes.tell(c, task.need, 8);
            drop();
            return CoglingStatus.STUCK;
        }
        switch (c.travel().to(store.pos())) {
            case MOVING -> { return CoglingStatus.WALKING; }
            case FAILED -> { drop(); return CoglingStatus.UNREACHABLE; }
            case ARRIVED -> { }
        }
        ItemPort port = c.port(store);
        int want = 4;
        if (port != null) for (int k = 0; k < port.slots() && want > 0; k++) if (port.peek(k, 1).is(task.need)) {
            ItemStack got = port.take(k, Math.min(want, c.roomFor(port.peek(k, 1))));
            want -= got.getCount();
            ItemStack over = c.pickUp(got);
            if (!over.isEmpty()) c.spawnAtLocation(over);
        }
        c.act(store.pos());
        store = null;
        if (!holds(task.need)) drop();
        return CoglingStatus.WORKING;
    }

    /** Something left over from another job goes back where the material comes from, or on the floor. */
    private boolean makeRoom() {
        if (c.roomFor(new ItemStack(task.need)) > 0) return true;
        ItemPort port = c.port(store);
        for (int i = 0; i < c.load().getContainerSize(); i++) {
            ItemStack s = c.load().removeItemNoUpdate(i);
            if (s.isEmpty()) continue;
            ItemStack rest = port == null ? s : port.insert(s, false);
            if (!rest.isEmpty()) c.spawnAtLocation(rest);
        }
        c.loadChanged();
        return true;
    }

    /** As if a player had placed it, so land claims have their say. */
    private boolean place(ServerLevel level, BlockPos pos, BlockState state) {
        var hands = c.hands();
        if (!level.mayInteract(hands, pos) || !state.canSurvive(level, pos)) return false;
        BlockSnapshot before = BlockSnapshot.create(level.dimension(), level, pos);
        if (!level.setBlockAndUpdate(pos, state)) return false;
        if (EventHooks.onBlockPlace(hands, before, Direction.UP)) {
            level.restoringBlockSnapshots = true;
            before.restore(before.getFlags() | 2);
            level.restoringBlockSnapshots = false;
            return false;
        }
        SoundType sound = state.getSoundType(level, pos, c);
        level.playSound(null, pos, sound.getPlaceSound(), SoundSource.BLOCKS, (sound.getVolume() + 1F) / 2F, sound.getPitch() * 0.8F);
        return true;
    }
}
