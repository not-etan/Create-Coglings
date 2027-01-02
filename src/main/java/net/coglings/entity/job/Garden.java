package net.coglings.entity.job;

import com.simibubi.create.foundation.utility.BlockHelper;
import it.unimi.dsi.fastutil.objects.Object2IntMap;
import it.unimi.dsi.fastutil.objects.Object2IntOpenHashMap;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.function.Predicate;
import javax.annotation.Nullable;
import net.coglings.Coglings;
import net.coglings.Specialty;
import net.coglings.Talent;
import net.coglings.card.Job;
import net.coglings.card.WorkCard;
import net.coglings.entity.Claims;
import net.coglings.entity.Cogling;
import net.coglings.entity.CoglingStatus;
import net.coglings.machine.Touch;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.FluidTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.ComposterBlock;
import net.minecraft.world.level.block.CropBlock;
import net.minecraft.world.level.block.DoublePlantBlock;
import net.minecraft.world.level.block.FarmBlock;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;

/**
 * The gardener keeps a place tidy: sweeps snow off floors that somebody has laid, tills farmland that was trampled, puts back flowers that were picked or washed away, and feeds a composter.
 * A specialist sets flowers where there were none, mows, or picks some for dye.
 * It remembers where there was a field and where there were flowers, so it never digs up a lawn or plants where nobody has planted before.
 */
final class Garden extends Rounds {
    /** Ground on which snow may lie. */
    private static final TagKey<Block> SNOWY = TagKey.create(Registries.BLOCK, Coglings.id("gardener_leaves_snow")), FLOWERS = TagKey.create(Registries.BLOCK, Coglings.id("gardener_flowers")), MOWN = TagKey.create(Registries.BLOCK, Coglings.id("mown"));
    private static final TagKey<Item> COMPOST = TagKey.create(Registries.ITEM, Coglings.id("gardener_compost"));
    private static final int MOST = 1024, KEEP = 16, ARMFUL = 16, LOOK_AGAIN = 200, PAUSE = 6, NO_FLOWERS = 600, APART = 2, AT_ONCE = 3, BAG = 64;
    private static final Predicate<ItemStack> MEAL = s -> s.is(Items.BONE_MEAL);

    private enum Act {
        SWEEP(14), TILL(16), PLANT(12), FEED(8), EMPTY(10), MOW(10), PICK(8);
        final int ticks;
        Act(int ticks) { this.ticks = ticks; }
    }
    private record Chore(Act act, BlockPos at, @Nullable Item with) {}

    /** What grew where, as an item to plant. Bare fields have air. */
    private final Map<BlockPos, Item> fields = new HashMap<>(), beds = new HashMap<>();
    private final Set<BlockPos> composters = new HashSet<>();
    /** What none of the chests had, and until when it doesn't ask again. */
    private final Map<Item, Long> missing = new HashMap<>();
    @Nullable private Chore chore;
    private int hands, pause;
    private long lookAt;
    private boolean leftovers;
    private final Drum drum;
    private final Basket basket;
    /** What a Meadow Maker sets next, and until when it doesn't ask the chest again. */
    @Nullable private Item flower;
    private long ask;

    Garden(Cogling c, WorkJob job, WorkCard card) {
        super(c, job, card, 3, 5);
        drum = new Drum(c, job, supply);
        basket = new Basket(c);
    }

    int loadLimit() { return c.knows(Talent.SEED_BAG) ? BAG : 0; }

    void interrupt() {
        if (chore != null) Claims.release(c.level(), chore.at, c.getUUID());
        chore = null;
        hands = 0;
        supply.forget();
        drum.interrupt();
    }

    // ------------------------------------------------------------------------------------------------ what there is to do

    @Override
    protected boolean see(ServerLevel level, BlockPos at, BlockState s) {
        found = null;
        if (s.is(Blocks.FARMLAND)) {
            if (fields.size() < MOST || fields.containsKey(at)) fields.put(at.immutable(), level.getBlockState(at.above()).getBlock() instanceof CropBlock crop ? crop.asItem() : fields.getOrDefault(at, Items.AIR));
        } else if (fields.containsKey(at)) {
            if (!s.is(Blocks.DIRT) && !s.is(Blocks.GRASS_BLOCK)) fields.remove(at); // grass soon creeps over what was trampled
            else if (level.getBlockState(at.above()).canBeReplaced() && isWatered(level, at)) found = new Chore(Act.TILL, at.immutable(), null);
        }
        if (s.is(FLOWERS)) {
            boolean top = s.hasProperty(DoublePlantBlock.HALF) && s.getValue(DoublePlantBlock.HALF) == DoubleBlockHalf.UPPER;
            if (!top && (beds.size() < MOST || beds.containsKey(at)) && s.getBlock().asItem() instanceof BlockItem i) beds.put(at.immutable(), i);
        } else if (beds.get(at) instanceof BlockItem i) {
            if (!s.canBeReplaced() && !s.is(Blocks.SNOW) || !i.getBlock().defaultBlockState().canSurvive(level, at)) beds.remove(at); // something else stands there now
            else if (s.canBeReplaced() && s.getFluidState().isEmpty() && (!(i.getBlock() instanceof DoublePlantBlock) || level.getBlockState(at.above()).isAir()) && isThere(level, i)) found = new Chore(Act.PLANT, at.immutable(), i);
        }
        if (s.is(Blocks.SNOW) && found == null) {
            BlockPos under = at.below();
            BlockState floor = level.getBlockState(under);
            if (!floor.is(SNOWY) && !floor.getCollisionShape(level, under).isEmpty() && level.getBlockState(at.above()).getCollisionShape(level, at.above()).isEmpty()) found = new Chore(Act.SWEEP, at.immutable(), null);
        }
        if (s.is(Blocks.COMPOSTER)) composters.add(at.immutable());
        if (found == null) found = special(level, at, s);
        return found != null && Claims.isFree(level, at, c.getUUID());
    }

    /** What see() has just seen. */
    @Nullable private Chore found;

    /** What only a specialist sees to. */
    @Nullable
    private Chore special(ServerLevel level, BlockPos at, BlockState s) {
        if (s.isAir()) return c.is(Specialty.SEED_DRILL) && level.getBlockState(at.below()).is(Blocks.GRASS_BLOCK) && !isCrowded(level, at) && flower(level, at) instanceof Item i ? new Chore(Act.PLANT, at.immutable(), i) : null;
        if (c.is(Specialty.COMPOST_DRUM)) return s.is(MOWN) ? new Chore(Act.MOW, at.immutable(), null) : null;
        return s.is(FLOWERS) && beds.containsKey(at) && basket.isOn() && Basket.isPlenty(level, at, s) && c.roomFor(s.getBlock().asItem().getDefaultInstance()) > 0 ? new Chore(Act.PICK, at.immutable(), null) : null;
    }

    private static boolean isCrowded(ServerLevel level, BlockPos at) {
        for (BlockPos p : BlockPos.betweenClosed(at.offset(-APART, -1, -APART), at.offset(APART, 1, APART))) if (level.getBlockState(p).is(FLOWERS)) return true;
        return false;
    }

    private boolean isFlower(Item i) { return i instanceof BlockItem b && b.getBlock().defaultBlockState().is(FLOWERS) && !i.getDefaultInstance().is(Seeder.NOT_SOWN); }

    /** A new flower for that place: what there is most of, or least of for those who want them mixed. */
    @Nullable
    private Item flower(ServerLevel level, BlockPos at) {
        if (level.getGameTime() >= ask) {
            ask = level.getGameTime() + LOOK_AGAIN;
            flower = null;
            Object2IntMap<Item> all = new Object2IntOpenHashMap<>();
            supply.count(all);
            boolean even = c.knows(Talent.STRAIGHT_ROWS);
            for (Object2IntMap.Entry<Item> e : all.object2IntEntrySet()) if (isFlower(e.getKey()) && (flower == null || even == e.getIntValue() < all.getInt(flower))) flower = e.getKey();
        }
        return flower instanceof BlockItem i && i.getBlock().defaultBlockState().canSurvive(level, at) && (!(i.getBlock() instanceof DoublePlantBlock) || level.getBlockState(at.above()).isAir()) ? flower : null;
    }

    private boolean isThere(ServerLevel level, Item i) {
        if (supply.held(s -> s.is(i)) > 0) return true;
        if (missing.getOrDefault(i, 0L) > level.getGameTime()) return false;
        if (supply.with(s -> s.is(i)) != null) return true;
        missing.put(i, level.getGameTime() + NO_FLOWERS);
        return false;
    }

    /** Dry land would only turn into dirt again. */
    private static boolean isWatered(ServerLevel level, BlockPos at) {
        for (BlockPos p : BlockPos.betweenClosed(at.offset(-4, 0, -4), at.offset(4, 1, 4))) if (level.getFluidState(p).is(FluidTags.WATER)) return true;
        return false;
    }

    /** Composters come last: nobody trips over those. */
    @Nullable
    private Chore compost(ServerLevel level) {
        if (level.getGameTime() < lookAt) return null;
        lookAt = level.getGameTime() + LOOK_AGAIN;
        composters.removeIf(p -> level.isLoaded(p) && !level.getBlockState(p).is(Blocks.COMPOSTER));
        Object2IntMap<Item> all = null;
        for (BlockPos p : composters) {
            if (!job.usable(p) || !Claims.isFree(level, p, c.getUUID()) || !level.mayInteract(c.hands(), p)) continue;
            int full = level.getBlockState(p).getValue(ComposterBlock.LEVEL);
            if (full == ComposterBlock.READY) return new Chore(Act.EMPTY, p, null);
            if (full == ComposterBlock.MAX_LEVEL) continue;
            if (all == null) supply.count(all = new Object2IntOpenHashMap<>());
            for (Object2IntMap.Entry<Item> e : all.object2IntEntrySet()) if (e.getIntValue() > KEEP && is(e.getKey())) {
                spare = e.getIntValue() - KEEP;
                return new Chore(Act.FEED, p, e.getKey());
            }
        }
        return null;
    }

    private int spare;
    private static boolean is(Item i) { return i.getDefaultInstance().is(COMPOST) && ComposterBlock.getValue(i.getDefaultInstance()) > 0; }

    // ------------------------------------------------------------------------------------------------ doing it

    /** Null with nothing to do. */
    @Nullable
    CoglingStatus tick(ServerLevel level) {
        if (pause > 0) {
            pause--;
            return CoglingStatus.WORKING;
        }
        drum.warm(level);
        if (chore == null) {
            CoglingStatus fed = drum.feed(level);
            if (fed != null) return fed;
            if (search(level) != null) chore = found;
            else if (swept) chore = compost(level);
            if (chore != null && !Claims.claim(level, chore.at, c.getUUID())) chore = null;
            hands = 0;
            if (chore == null) {
                if (swept && (leftovers || c.isCarrying())) {
                    CoglingStatus s = supply.giveBack(x -> true);
                    if (s != null) return s;
                    leftovers = false;
                }
                return swept && !c.isCarrying() || drum.isBusy() ? drum.leftovers(level) : null;
            }
        }
        Chore now = chore;
        if (!Claims.claim(level, now.at, c.getUUID()) || !isStillSo(level, now)) return done();
        if (now.with != null) {
            CoglingStatus s = supply.fetch(x -> x.is(now.with), x -> x.is(now.with), 1, now.act == Act.FEED ? Math.min(spare, ARMFUL) : c.knows(Talent.SEED_BAG) ? BAG : c.is(Specialty.SEED_DRILL) ? ARMFUL : 4);
            leftovers = true;
            if (s == CoglingStatus.STUCK || s == CoglingStatus.UNREACHABLE) {
                missing.put(now.with, level.getGameTime() + NO_FLOWERS);
                return done();
            }
            if (s != null) return s;
        }
        switch (now.act == Act.FEED || now.act == Act.EMPTY ? c.travel().to(now.at) : c.travel().near(now.at, 3)) {
            case MOVING -> { return CoglingStatus.WALKING; }
            case FAILED -> { done(); return CoglingStatus.UNREACHABLE; }
            case ARRIVED -> { }
        }
        c.travel().stop();
        c.face(now.at);
        if (hands++ % 8 == 0) c.swing(now.at);
        if (hands < now.act.ticks) return CoglingStatus.WORKING;
        hands = 0;
        more = 0;
        boolean did = act(level, now);
        if (did) {
            c.act(now.at);
            c.service().add(Job.MAINTAIN, 1);
            c.award("job/gardener");
        } else c.travel().avoid(now.at); // a protection mod said no
        if (did && now.act == Act.FEED && supply.held(x -> x.is(now.with)) > 0 && --spare > 0) return CoglingStatus.WORKING; // the rest of the armful
        if (now.act == Act.FEED) lookAt = 0;
        pause = PAUSE;
        return done();
    }

    private CoglingStatus done() {
        interrupt();
        return CoglingStatus.WORKING;
    }

    /** How many it has set beside the one it came for. */
    private int more, saved, watered;
    /** This one costs nothing. */
    private boolean gift;

    private boolean isStillSo(ServerLevel level, Chore now) {
        BlockState s = level.getBlockState(now.at);
        return switch (now.act) {
            case SWEEP -> s.is(Blocks.SNOW);
            case TILL -> (s.is(Blocks.DIRT) || s.is(Blocks.GRASS_BLOCK)) && level.getBlockState(now.at.above()).canBeReplaced();
            case PLANT -> s.canBeReplaced() && !s.is(FLOWERS);
            case MOW -> s.is(MOWN);
            case PICK -> s.is(FLOWERS) && Basket.isPlenty(level, now.at, s);
            case FEED -> s.is(Blocks.COMPOSTER) && s.getValue(ComposterBlock.LEVEL) < ComposterBlock.MAX_LEVEL;
            case EMPTY -> s.is(Blocks.COMPOSTER) && s.getValue(ComposterBlock.LEVEL) == ComposterBlock.READY;
        };
    }

    private boolean act(ServerLevel level, Chore now) {
        BlockPos p = now.at;
        BlockState s = level.getBlockState(p);
        switch (now.act) {
            case SWEEP -> {
                BlockHelper.destroyBlockAs(level, p, c.hands(), ItemStack.EMPTY, 1F, drop -> { }); // swept aside
                return level.getBlockState(p) != s;
            }
            case TILL -> {
                if (!put(c, level, p, Blocks.FARMLAND.defaultBlockState().setValue(FarmBlock.MOISTURE, FarmBlock.MAX_MOISTURE))) return false;
                level.playSound(null, p, SoundEvents.HOE_TILL, SoundSource.BLOCKS, 0.8F, 1);
                // what grew there, if there is any of it: the farmer takes it from here
                if (fields.get(p) instanceof BlockItem seed) beds.put(p.above(), seed);
                return true;
            }
            case PLANT -> {
                BlockState plant = ((BlockItem) now.with).getBlock().defaultBlockState(), up = c.knows(Talent.SPROUTED) ? Tended.sprouted(plant) : plant;
                if (!plant.canSurvive(level, p) || !put(c, level, p, up)) return false;
                if (plant.getBlock() instanceof DoublePlantBlock) level.setBlock(p.above(), plant.setValue(DoublePlantBlock.HALF, DoubleBlockHalf.UPPER), Block.UPDATE_ALL);
                if (!gift && (!c.knows(Talent.SPROUTED) || up != plant || ++saved % 2 == 1)) supply.use(x -> x.is(now.with), 1);
                if (!gift && c.knows(Talent.WELL_WATERED)) Tended.water(level, p);
                SoundType sound = plant.getSoundType(level, p, c);
                level.playSound(null, p, sound.getPlaceSound(), SoundSource.BLOCKS, (sound.getVolume() + 1F) / 2F, sound.getPitch() * 0.8F);
                if (beds.containsKey(p)) return true;
                beds.put(p, now.with); // one of its own
                c.award("step/sower");
                boolean offshoot = !gift && c.knows(Talent.WELL_WATERED) && ++watered % 3 == 0;
                if (more == 0 && (offshoot || c.knows(Talent.WIDE_DRILL))) for (BlockPos q : BlockPos.betweenClosed(p.offset(-3, -1, -3), p.offset(3, 1, 3))) {
                    if (more >= (c.knows(Talent.WIDE_DRILL) ? AT_ONCE - 1 : 1)) break;
                    if ((offshoot || supply.held(x -> x.is(now.with)) > 0) && level.getBlockState(q).isAir() && level.getBlockState(q.below()).is(Blocks.GRASS_BLOCK) && !isCrowded(level, q) && job.usable(q) && level.mayInteract(c.hands(), q)) {
                        more++;
                        gift = offshoot;
                        offshoot = false;
                        act(level, new Chore(Act.PLANT, q.immutable(), now.with));
                        gift = false;
                    }
                }
                return true;
            }
            case MOW -> {
                BlockHelper.destroyBlockAs(level, p, c.hands(), ItemStack.EMPTY, 1F, drop -> { });
                if (level.getBlockState(p) == s) return false;
                drum.grind(new ItemStack(s.getBlock())); // with a full drum it is only mown
                c.award("step/grower");
                return true;
            }
            case PICK -> {
                BlockHelper.destroyBlockAs(level, p, c.hands(), ItemStack.EMPTY, 1F, drop -> {
                    ItemStack over = c.pickUp(drop.copyWithCount(Math.min(drop.getMaxStackSize(), drop.getCount() * basket.times())));
                    if (!over.isEmpty()) c.spawnAtLocation(over);
                });
                if (level.getBlockState(p) == s) return false;
                beds.remove(p);
                basket.picked(level, p, s);
                leftovers = true;
                c.award("step/forager");
                return true;
            }
            case FEED -> {
                if (!Touch.allowed(level, p, Direction.UP, c.hands())) return false;
                ItemStack one = new ItemStack(now.with);
                BlockState fuller = ComposterBlock.insertItem(c, s, level, one, p);
                if (!one.isEmpty()) return false;
                supply.use(x -> x.is(now.with), 1);
                level.levelEvent(1500, p, fuller != s ? 1 : 0);
                return true;
            }
            default -> {
                if (!Touch.allowed(level, p, Direction.UP, c.hands())) return false;
                level.setBlock(p, s.setValue(ComposterBlock.LEVEL, 0), Block.UPDATE_ALL);
                level.playSound(null, p, SoundEvents.COMPOSTER_EMPTY, SoundSource.BLOCKS, 1, 1);
                ItemStack over = c.pickUp(new ItemStack(Items.BONE_MEAL));
                if (!over.isEmpty()) c.spawnAtLocation(over);
                leftovers = true;
                lookAt = 0;
                return true;
            }
        }
    }

    // ------------------------------------------------------------------------------------------------ what it remembers

    void spill() { drum.spill(); }

    void save(CompoundTag t) {
        t.put("Fields", write(fields));
        t.put("Beds", write(beds));
        drum.save(t);
    }

    void load(CompoundTag t) {
        read(t.getCompound("Fields"), fields);
        read(t.getCompound("Beds"), beds);
        drum.load(t);
    }

    private static CompoundTag write(Map<BlockPos, Item> all) {
        Map<Item, java.util.List<Long>> by = new HashMap<>();
        all.forEach((p, i) -> by.computeIfAbsent(i, k -> new java.util.ArrayList<>()).add(p.asLong()));
        CompoundTag t = new CompoundTag();
        by.forEach((i, l) -> t.putLongArray(BuiltInRegistries.ITEM.getKey(i).toString(), l));
        return t;
    }

    private static void read(CompoundTag t, Map<BlockPos, Item> into) {
        for (String id : t.getAllKeys()) if (ResourceLocation.tryParse(id) instanceof ResourceLocation r) for (long l : t.getLongArray(id)) into.put(BlockPos.of(l), BuiltInRegistries.ITEM.get(r));
    }
}
