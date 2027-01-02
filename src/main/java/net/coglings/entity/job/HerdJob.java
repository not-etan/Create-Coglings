package net.coglings.entity.job;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Predicate;
import javax.annotation.Nullable;
import net.coglings.Coglings;
import net.coglings.CoglingsConfig;
import net.coglings.Upgrade;
import net.coglings.card.PointMode;
import net.coglings.card.WorkCard;
import net.coglings.card.WorkPoint;
import net.coglings.entity.Claims;
import net.coglings.entity.Cogling;
import net.coglings.entity.CoglingStatus;
import net.coglings.machine.Touch;
import net.coglings.ships.Ships;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.TagKey;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.OwnableEntity;
import net.minecraft.world.entity.Saddleable;
import net.minecraft.world.entity.TamableAnimal;
import net.minecraft.world.entity.ai.memory.MemoryModuleType;
import net.minecraft.world.entity.animal.Animal;
import net.minecraft.world.entity.animal.Cow;
import net.minecraft.world.entity.animal.Turtle;
import net.minecraft.world.entity.animal.frog.Frog;
import net.minecraft.world.entity.animal.frog.Tadpole;
import net.minecraft.world.entity.animal.goat.Goat;
import net.minecraft.world.entity.animal.horse.AbstractHorse;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.MobBucketItem;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.TurtleEggBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.entity.EntityTypeTest;
import net.minecraft.world.phys.AABB;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.common.IShearable;
import net.neoforged.neoforge.common.Tags;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.FluidType;
import net.neoforged.neoforge.fluids.capability.IFluidHandler.FluidAction;

/**
 * Looks after the animals around the marked blocks: feeds them so that they breed up to the number on the card, shears and milks them, and picks up what they leave behind.
 * It asks each animal the same questions the game does, so it needs to know nothing about the mods they come from. Feed and shears come from the marked inventories.
 */
public class HerdJob extends WorkJob {
    /** Animals it has nothing to do with; those that are shorn of more than their wool; tamable ones that breed without an owner; and further ones that give milk. */
    public static final TagKey<EntityType<?>> SPARED = tag("herd_never"), NOT_SHORN = tag("herd_not_shorn"), UNTAMED = tag("herd_untamed"), MILKED = tag("herd_milked");
    private static TagKey<EntityType<?>> tag(String name) { return TagKey.create(Registries.ENTITY_TYPE, Coglings.id(name)); }

    private enum Kind { FEED, SHEAR, MILK, CULL }
    private record Task(Kind kind, Animal animal, @Nullable Animal mate) {}

    private static final int LOOK_EVERY = 60, UP = 3, HAND = 12, SWING = 20, PATIENCE = 600, IN_LOVE = 600, GROWN_APART = 5000, IN_VAIN = 12_000, HUNGRY = 200, AWAY = 24_000, CLUTCH = 3;
    private static final double REACH = 0.8;
    private final Supply supply;
    private Hives hives;
    private Squids squids;
    /** Instead of everything else. */
    @Nullable private final Roundup roundup;
    private final Approach approach;
    private final GatherJob gather;
    private final Pouring milk;
    private final Map<UUID, Long> milked = new HashMap<>(), missed = new HashMap<>(), fed = new HashMap<>();
    /** When it last saw each of them in its area. Those that have gone for a walk since still count, or a big pasture would fill up. */
    private final Map<UUID, Long> ours = new HashMap<>();
    private boolean asked;
    /** Kinds of animals for which there was no feed, and until when it doesn't ask again: looking through all inventories takes a while. */
    private final Map<EntityType<?>, Long> hungry = new HashMap<>();
    @Nullable private Task task;
    private ItemStack feed = ItemStack.EMPTY;
    private int look, pause, age;
    private String wants = "";

    public HerdJob(Cogling c, WorkCard card) {
        super(c, card);
        supply = new Supply(c, this, card.points(PointMode.TAKE));
        approach = new Approach(c);
        gather = new GatherJob(c, card);
        hives = new Hives(c, this, areas, supply);
        squids = new Squids(c, this, areas);
        milk = new Pouring(this, c, List.of(), deposits, CardFilter.of(card));
        look = c.getId() % LOOK_EVERY;
        roundup = card.trade() == net.coglings.card.Trade.WRANGLER ? new Roundup(c, this, areas, this::herd) : null;
    }

    @Override
    public void observe() {
        super.observe();
        gather.observe();
    }

    @Override
    public void interrupt() {
        if (roundup != null) roundup.interrupt();
        if (hives != null) hives.interrupt();
        if (squids != null) squids.interrupt();
        super.interrupt();
        gather.interrupt();
        milk.interrupt();
        drop();
    }

    /** Who follows it on a rope just now. */
    @Nullable public Animal led() { return roundup == null ? null : roundup.led(); }
    @Override public void save(net.minecraft.nbt.CompoundTag t) { if (roundup != null) roundup.save(t); }
    @Override public void load(net.minecraft.nbt.CompoundTag t) { if (roundup != null) roundup.load(t); }

    private void drop() {
        if (task != null) {
            Claims.release(c.level(), key(task.animal), c.getUUID());
            if (task.mate != null) Claims.release(c.level(), key(task.mate), c.getUUID());
        }
        task = null;
        asked = false;
        pause = age = 0;
        approach.stop();
        supply.forget();
    }

    /** What only one herder at a time looks after; no block is that deep down. */
    static BlockPos key(Animal a) { return new BlockPos(a.getId(), -100000, 0); }

    /** Eggs, wool and whatever else the animals leave behind. */
    @Override boolean draws(net.minecraft.world.entity.Entity e) { return roundup == null && !holdsFeed() && !Magnet.isThrown(e) && gather.draws(e); }

    @Override
    public CoglingStatus tick() {
        if (work.isEmpty()) return CoglingStatus.NOTHING;
        if (roundup != null) return allowed() || roundup.led() != null ? roundup.tick((ServerLevel) c.level()) : unreachableOr(CoglingStatus.WATCHING);
        if (task != null) return doIt();
        if (milk.isBusy()) return milk.tick();
        if (!moreMilk && c.tickCount % 20 == 0) {
            full = !milk.begin(false) && milk.isStuck();
            if (milk.isBusy()) return milk.tick();
        }
        if (!allowed()) return deposits.isEmpty() ? unreachableOr(CoglingStatus.WATCHING) : gather.tick();
        if (hives.isBusy() || squids.isBusy() || !c.isFull()) { // honey, when a hive is full of it
            CoglingStatus s = hives.tick((ServerLevel) c.level());
            if (s != null) return s;
            if (!deposits.isEmpty()) s = squids.tick((ServerLevel) c.level());
            if (s != null) return s;
        }
        boolean goods = c.isCarrying() && !holdsFeed();
        if (goods && deposits.isEmpty()) { // feed from before the world was loaded again: with no other place for it, it would hold on to it for good
            CoglingStatus s = homeless > c.tickCount ? null : supply.giveBack(i -> true);
            if (s != null) return s;
            if (c.isCarrying() && homeless <= c.tickCount) homeless = c.tickCount + HUNGRY;
            goods = false;
        }
        if (look-- <= 0 && !goods) {
            look = LOOK_EVERY;
            survey((ServerLevel) c.level());
            if (task != null) return doIt();
            if (holdsFeed()) backWithIt = true; // nobody wants it for now
        }
        if (backWithIt && holdsFeed()) {
            CoglingStatus s = supply.giveBack(this::isFeed);
            if (s != null) return s;
        }
        if (backWithIt) feed = ItemStack.EMPTY; // if it is still there, it goes where everything else goes
        backWithIt = false;
        if (holdsFeed()) return CoglingStatus.WORKING;
        if (deposits.isEmpty()) return unreachableOr(wants.isEmpty() ? CoglingStatus.NOTHING : CoglingStatus.STUCK);
        CoglingStatus s = gather.tick();
        return s == CoglingStatus.NOTHING ? !wants.isEmpty() ? CoglingStatus.STUCK : full && !moreMilk ? CoglingStatus.BLOCKED : s : s;
    }

    /** Its tank holds milk that none of the marked blocks has room for. */
    private boolean full;
    private boolean backWithIt;
    private int homeless;

    /** Feed that was left over because an animal had eaten elsewhere. It keeps for the next pair, or goes back to where it came from. */
    private boolean holdsFeed() { return !feed.isEmpty() && supply.held(this::isFeed) > 0; }
    private boolean isFeed(ItemStack s) { return !feed.isEmpty() && ItemStack.isSameItem(s, feed); }

    // ------------------------------------------------------------------------------------------------ what needs doing

    private boolean moreMilk;

    private Set<Animal> herd(ServerLevel level) {
        Set<Animal> l = new LinkedHashSet<>();
        for (WorkCard.Area at : areas) {
            WorkPoint p = at.at();
            if (!ticking(p.pos()) || !p.isHere(level)) continue;
            AABB pen = at.box(UP, UP);
            double reach = 3 * Math.max(pen.getYsize(), Math.max(pen.getXsize(), pen.getZsize()));
            AABB search = p.ship().isPresent() ? AABB.ofSize(Ships.centre(level, at.middle()), reach, reach, reach) : pen;
            for (Animal a : level.getEntities(EntityTypeTest.forClass(Animal.class), search, a -> a.isAlive() && !a.getType().is(SPARED) && pen.contains(Ships.toLocal(level, p.pos(), a.position().add(0, 0.1, 0))))) l.add(a);
        }
        return l;
    }

    private void survey(ServerLevel level) {
        long now = level.getGameTime();
        missed.values().removeIf(t -> t < now);
        milked.values().removeIf(t -> t < now);
        fed.values().removeIf(t -> now - t > GROWN_APART);
        hungry.values().removeIf(t -> t < now);
        wants = "";
        c.setAt(Component.empty());
        pours = c.has(Upgrade.TANK) && milk.hasPlace();
        Map<EntityType<?>, List<Animal>> kinds = new HashMap<>();
        Set<Animal> herd = herd(level);
        for (Animal a : herd) {
            kinds.computeIfAbsent(a.getType(), k -> new ArrayList<>()).add(a);
            ours.put(a.getUUID(), now);
        }
        Map<EntityType<?>, Integer> strays = new HashMap<>();
        for (Iterator<Map.Entry<UUID, Long>> i = ours.entrySet().iterator(); i.hasNext(); ) {
            Map.Entry<UUID, Long> e = i.next();
            if (e.getValue() == now) continue;
            if (now - e.getValue() > AWAY) i.remove();
            else if (level.getEntity(e.getKey()) instanceof Animal a && a.isAlive() && a.distanceToSqr(c) < 64 * 64) strays.merge(a.getType(), 1, Integer::sum);
        }
        ItemStack held = c.tool();
        boolean shears = isShears(held);
        Boolean stored = null;
        moreMilk = false;
        Task best = null;
        double least = Double.MAX_VALUE;
        for (Map.Entry<EntityType<?>, List<Animal>> e : kinds.entrySet()) {
            List<Animal> l = e.getValue();
            // whoever is in love, or is just being seen to by another herder, counts as young ones on their way, or there would soon be too many
            int coming = 0, taken = 0;
            for (Animal a : l) {
                boolean others = !Claims.isFree(level, key(a), c.getUUID());
                if (others) taken++;
                if (others || a.isInLove()) coming++;
                if (a.getAge() > 0) fed.remove(a.getUUID()); // it has had young, however soon it may again
            }
            // young ones have to come after those that are slaughtered, so there may be more of a herd that is culled, as long as they are small
            int most = card.herd() + (card.culls() ? card.herd() / 2 : 0);
            int soon = l.size() + strays.getOrDefault(e.getKey(), 0) + (coming + 1) / 2;
            Task t = soon < most && soon + eggs(level, l) < most ? pair(level, l) : null;
            int grown = (int) l.stream().filter(a -> !a.isBaby()).count() - taken;
            for (Animal a : l) {
                if (t != null || !isFree(a)) continue;
                if (canShear(level, a, held)) {
                    if (!shears && stored == null) stored = supply.with(HerdJob::isShears) != null;
                    if (shears || stored) t = new Task(Kind.SHEAR, a, null);
                    else if (wants.isEmpty()) lacks(Items.SHEARS.getDescription());
                } else if (givesMilk(a)) {
                    moreMilk = true;
                    t = new Task(Kind.MILK, a, null);
                } else if (card.culls() && grown > card.herd() && mayCull(a)) t = new Task(Kind.CULL, a, null);
            }
            if (t == null) continue;
            double d = c.distanceToSqr(t.animal) + 1000 * t.kind.ordinal();
            if (d < least) { best = t; least = d; }
        }
        if (best == null) return;
        if (!Claims.claim(level, key(best.animal), c.getUUID()) || best.mate != null && !Claims.claim(level, key(best.mate), c.getUUID())) return;
        task = best;
        if (task.kind != Kind.FEED) feed = ItemStack.EMPTY;
    }

    /** Frogs and turtles lay first, and it takes long until that is an animal. */
    private int eggs(ServerLevel level, List<Animal> l) {
        boolean frogs = l.get(0) instanceof Frog;
        if (!frogs && !(l.get(0) instanceof Turtle)) return 0;
        int n = 0;
        for (Animal a : l) if (a instanceof Turtle t ? t.hasEgg() : a.getBrain().hasMemoryValue(MemoryModuleType.IS_PREGNANT)) n += CLUTCH;
        for (WorkCard.Area at : areas) {
            WorkPoint p = at.at();
            if (!ticking(p.pos()) || !p.isHere(level)) continue;
            for (BlockPos q : BlockPos.betweenClosed(at.min().below(UP), at.max().above(UP))) {
                BlockState s = level.getBlockState(q);
                if (frogs ? s.is(Blocks.FROGSPAWN) : s.is(Blocks.TURTLE_EGG)) n += frogs ? CLUTCH : s.getValue(TurtleEggBlock.EGGS);
            }
            if (frogs) n += level.getEntitiesOfClass(Tadpole.class, AABB.ofSize(Ships.centre(level, at.middle()), at.wide() + 16, 17, at.deep() + 16)).size();
        }
        return n;
    }

    private void lacks(Component what) {
        wants = what.getString();
        c.setAt(Component.translatable("create_coglings.goggles.needs", what));
    }

    private boolean isFree(Animal a) { return !missed.containsKey(a.getUUID()) && Claims.isFree(c.level(), key(a), c.getUUID()) && usable(Ships.blockAt(a)); }

    /** Two grown animals of a kind that would have young if someone fed them, and feed for both. */
    @Nullable
    private Task pair(ServerLevel level, List<Animal> l) {
        Animal first = null;
        for (Animal a : l) {
            if (!mayBreed(a) || !isFree(a) || !breeds(level, a) || wasInVain(level, a)) continue;
            if (first == null) { first = a; continue; }
            Animal one = first;
            if (holdsFeed() && one.isFood(feed) && supply.held(this::isFeed) >= 2) return new Task(Kind.FEED, one, a);
            ItemStack found = hungry.containsKey(one.getType()) ? ItemStack.EMPTY : supply.pair(s -> one.isFood(s) && a.isFood(s));
            if (found.isEmpty()) {
                hungry.putIfAbsent(one.getType(), level.getGameTime() + HUNGRY);
                if (wants.isEmpty()) lacks(Component.translatable("create_coglings.goggles.feed", one.getType().getDescription()));
                return null;
            }
            feed = found;
            return new Task(Kind.FEED, one, a);
        }
        return null;
    }

    /** It was fed, and is neither in love any more nor has it had young: its mate can't get to it, or it needs something that isn't here. */
    private boolean wasInVain(ServerLevel level, Animal a) {
        Long when = fed.get(a.getUUID());
        if (when == null || level.getGameTime() - when < IN_LOVE) return false;
        fed.remove(a.getUUID());
        missed.put(a.getUUID(), level.getGameTime() + IN_VAIN);
        return true;
    }

    /** Pets, and whoever has a name or a rider, are somebody's business. Most tamable animals only breed when they are tame. */
    static boolean isOnesOwn(Animal a) {
        return a instanceof OwnableEntity o && o.getOwnerUUID() != null || a instanceof AbstractHorse h && h.isTamed() || a instanceof Saddleable s && s.isSaddled() || a.hasCustomName() || a.isLeashed() || a.isVehicle() || a.isPassenger();
    }

    private static boolean mayBreed(Animal a) {
        if (a instanceof OwnableEntity o && o.getOwnerUUID() != null || a.isVehicle()) return false;
        if (a instanceof TamableAnimal t && !t.isTame() && !a.getType().is(UNTAMED) || a instanceof AbstractHorse h && !h.isTamed()) return false;
        return !a.isBaby() && a.getAge() == 0 && a.canFallInLove() && !a.isInLove();
    }

    private static boolean mayCull(Animal a) { return !a.isBaby() && !isOnesOwn(a) && !a.isInLove(); }

    private static final Map<EntityType<?>, Boolean> BREEDS = new ConcurrentHashMap<>();

    /** Some animals eat out of the hand and never have young. That would only be a waste of feed, so each kind is asked once. */
    private static boolean breeds(ServerLevel level, Animal a) {
        return BREEDS.computeIfAbsent(a.getType(), t -> {
            try {
                return a.getBreedOffspring(level, a) != null;
            } catch (RuntimeException | LinkageError e) {
                return true;
            }
        });
    }

    private static boolean isShears(ItemStack s) { return s.is(Tags.Items.TOOLS_SHEAR); }

    private boolean canShear(ServerLevel level, Animal a, ItemStack with) {
        if (!(a instanceof IShearable s) || a.getType().is(NOT_SHORN) || a.isVehicle() || a instanceof OwnableEntity o && o.getOwnerUUID() != null && !o.getOwnerUUID().equals(c.getOwnerUUID())) return false;
        return s.isShearable(null, isShears(with) ? with : SHEARS, level, a.blockPosition());
    }

    private static final ItemStack SHEARS = new ItemStack(Items.SHEARS);

    private boolean pours;

    private boolean givesMilk(Animal a) {
        return pours && !a.isBaby() && (a instanceof Cow || a instanceof Goat || a.getType().is(MILKED)) && !milked.containsKey(a.getUUID()) && c.packs().tank().getSpace() >= FluidType.BUCKET_VOLUME;
    }

    // ------------------------------------------------------------------------------------------------ doing it

    private CoglingStatus doIt() {
        ServerLevel level = (ServerLevel) c.level();
        Animal a = task.animal;
        if (++age > PATIENCE || !a.isAlive() || !Claims.claim(level, key(a), c.getUUID()) || !isStillNeeded(level)) {
            drop();
            look = 0;
            return CoglingStatus.WORKING;
        }
        if (task.mate != null) Claims.claim(level, key(task.mate), c.getUUID());
        CoglingStatus s = switch (task.kind) {
            case FEED -> supply.fetch(this::isFeed, task.mate == null ? 1 : 2);
            case SHEAR -> isShears(c.tool()) ? null : takeShears();
            default -> null;
        };
        if (s != null) {
            if (s == CoglingStatus.STUCK || s == CoglingStatus.UNREACHABLE) giveUp(level);
            return s;
        }
        switch (approach.to(a, REACH)) {
            case MOVING -> { return CoglingStatus.WALKING; }
            case FAILED -> { giveUp(level); return CoglingStatus.UNREACHABLE; }
            case ARRIVED -> { }
        }
        c.lookAt(a, 90, 60);
        if (!asked && !Touch.allowed(a, c.hands(), task.kind == Kind.CULL)) { // on someone else's land
            missed.put(a.getUUID(), level.getGameTime() + IN_VAIN);
            drop();
            return CoglingStatus.WORKING;
        }
        asked = true;
        if (pause-- > 0) return CoglingStatus.WORKING;
        pause = HAND;
        switch (task.kind) {
            case FEED -> feed(level, a);
            case SHEAR -> shear(level, a);
            case MILK -> milk(level, a);
            case CULL -> {
                pause = SWING;
                c.strike(a);
                c.spend(CoglingsConfig.BLOW_COST.get());
            }
        }
        return CoglingStatus.WORKING;
    }

    private void giveUp(ServerLevel level) {
        missed.put(task.animal.getUUID(), level.getGameTime() + 400);
        drop();
    }

    private boolean isStillNeeded(ServerLevel level) {
        Animal a = task.animal;
        return switch (task.kind) {
            case FEED -> mayBreed(a) && a.isFood(feed);
            case SHEAR -> canShear(level, a, c.tool());
            case MILK -> givesMilk(a);
            case CULL -> mayCull(a);
        };
    }

    @Nullable
    private CoglingStatus takeShears() {
        CoglingStatus s = supply.fetch(HerdJob::isShears, 1);
        if (s != null) return s;
        for (int i = 0; i < c.load().getContainerSize(); i++) if (isShears(c.load().getItem(i))) {
            ItemStack old = c.tool();
            c.setTool(c.load().removeItemNoUpdate(i));
            if (!old.isEmpty()) c.spawnAtLocation(c.pickUp(old));
            c.loadChanged();
            break;
        }
        return null;
    }

    private void feed(ServerLevel level, Animal a) {
        ItemStack bit = ItemStack.EMPTY;
        for (ItemStack s : c.load().getItems()) if (bit.isEmpty() && isFeed(s)) bit = s;
        ItemStack left = bit.getItem() instanceof MobBucketItem ? new ItemStack(Items.WATER_BUCKET) : bit.getCraftingRemainingItem(); // for a fish in its bucket the game itself names none
        supply.use(this::isFeed, 1);
        if (!left.isEmpty()) c.spawnAtLocation(c.pickUp(left));
        a.setPersistenceRequired(); // other mods let herds in the wild come and go
        a.setInLove(c.hands());
        fed.put(a.getUUID(), level.getGameTime());
        level.playSound(null, a.blockPosition(), SoundEvents.GENERIC_EAT, SoundSource.NEUTRAL, 0.5F, 1.1F);
        c.act(Ships.blockAt(a));
        c.service().add(net.coglings.card.Job.HERD, 1);
        Animal mate = task.mate;
        Claims.release(level, key(a), c.getUUID());
        if (mate == null || !mate.isAlive() || !mayBreed(mate)) { drop(); return; }
        task = new Task(Kind.FEED, mate, null);
        approach.stop();
        asked = false;
        age = 0;
        if (herdAward++ == 0) c.herded();
    }

    private int herdAward;

    private void shear(ServerLevel level, Animal a) {
        BlockPos at = a.blockPosition();
        IShearable s = (IShearable) a;
        for (ItemStack drop : s.onSheared(c.hands(), c.tool(), level, at)) s.spawnShearedDrop(level, at, drop);
        c.tool().hurtAndBreak(1, c, net.minecraft.world.entity.EquipmentSlot.MAINHAND);
        c.act(Ships.blockAt(a));
        c.service().add(net.coglings.card.Job.HERD, 1);
        drop();
        look = 10;
    }

    /** Milks as a player with a bucket does, and pours that bucket into the tank. Whatever comes out of an animal that way is fine, as long as it is a fluid. */
    private void milk(ServerLevel level, Animal a) {
        milked.put(a.getUUID(), level.getGameTime() + CoglingsConfig.MILK_EVERY.get() * 20L);
        var hands = c.hands();
        ItemStack got;
        try {
            hands.getInventory().clearContent();
            hands.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.BUCKET));
            a.interact(hands, InteractionHand.MAIN_HAND);
            got = hands.getItemInHand(InteractionHand.MAIN_HAND);
        } finally {
            hands.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
            hands.getInventory().clearContent();
            Touch.letGo(hands);
        }
        var bucket = got.getCapability(Capabilities.FluidHandler.ITEM);
        FluidStack f = bucket == null ? FluidStack.EMPTY : bucket.drain(FluidType.BUCKET_VOLUME, FluidAction.EXECUTE);
        if (!f.isEmpty() && c.packs().tank().fill(f, FluidAction.SIMULATE) == f.getAmount()) c.packs().tank().fill(f, FluidAction.EXECUTE);
        c.act(Ships.blockAt(a));
        c.service().add(net.coglings.card.Job.HERD, 1);
        drop();
        look = 10;
    }
}
