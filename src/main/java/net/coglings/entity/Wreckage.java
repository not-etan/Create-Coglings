package net.coglings.entity;

import com.simibubi.create.content.schematics.requirement.ItemRequirement;
import com.simibubi.create.content.schematics.requirement.ItemRequirement.ItemUseType;
import com.simibubi.create.foundation.utility.BlockHelper;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.WeakHashMap;
import javax.annotation.Nullable;
import net.coglings.Coglings;
import net.coglings.CoglingsConfig;
import net.coglings.ships.Ships;
import com.simibubi.create.content.trains.track.TrackBlock;
import com.simibubi.create.content.trains.track.TrackBlockEntity;
import net.neoforged.neoforge.common.Tags;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Explosion;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BasePressurePlateBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.ButtonBlock;
import net.minecraft.world.level.block.DetectorRailBlock;
import net.minecraft.world.level.block.FlowerPotBlock;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BedPart;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.phys.AABB;
import net.neoforged.neoforge.event.entity.living.LivingDestroyBlockEvent;
import net.neoforged.neoforge.event.level.ExplosionEvent;

/**
 * What explosions, monsters and fire have taken away in places that a Cogling looks after, until somebody has put it back. Nothing is noted anywhere else, and nothing happens here on its own.
 * What each block needs and what of its contents may be kept is decided by the rules of Create's Schematicannon: signs keep their words, chests come back empty.
 */
public final class Wreckage extends SavedData {
    public record Lost(BlockPos pos, BlockState state, @Nullable CompoundTag data, List<ItemStack> cost, @Nullable UUID ship, long when, boolean ground) {
        /** Grass grows back by itself, and hardly anybody keeps it in a chest. Out of a hillside or a mine comes only rubble, and that will do to fill it. Null for everything else, a stone wall included. */
        @Nullable
        public Lost simpler() {
            Block b = state.is(Blocks.GRASS_BLOCK) || state.is(Blocks.MYCELIUM) || state.is(Blocks.PODZOL) ? Blocks.DIRT : !ground ? null : state.is(Blocks.STONE) ? Blocks.COBBLESTONE : state.is(Blocks.DEEPSLATE) ? Blocks.COBBLED_DEEPSLATE : null;
            return b == null ? null : new Lost(pos, b.defaultBlockState(), null, List.of(new ItemStack(b)), ship, when, ground);
        }
    }
    private record Watch(@Nullable UUID owner, List<AABB> places, long until) {}

    public static final TagKey<Block> LEFT_ALONE = TagKey.create(Registries.BLOCK, Coglings.id("not_rebuilt"));
    private static final int MOST = 4096, BIGGEST = 4096, FALLS = 20, HOLDS = 600, ROCK = 66;
    private static final long DAY = 24_000;
    private static final Map<Level, Map<UUID, Watch>> WATCHES = new WeakHashMap<>();
    private final Map<BlockPos, Lost> lost = new LinkedHashMap<>(); // the oldest first
    /** Doors that a zombie has only begun to hammer on, and until when they may still give way. */
    private final Map<BlockPos, Long> shaking = new HashMap<>();

    private static Wreckage of(ServerLevel level) {
        return level.getDataStorage().computeIfAbsent(new SavedData.Factory<>(Wreckage::new, Wreckage::load), "create_coglings_wreckage");
    }

    /** From now on, and for a few seconds, somebody is there who would repair these places. */
    public static void watch(ServerLevel level, UUID who, @Nullable UUID owner, List<AABB> places) {
        WATCHES.computeIfAbsent(level, l -> new HashMap<>()).put(who, new Watch(owner, places, level.getGameTime() + 200));
    }

    private static List<Watch> watches(Level level) {
        Map<UUID, Watch> all = WATCHES.get(level);
        if (all == null || all.isEmpty()) return List.of();
        long now = level.getGameTime();
        all.values().removeIf(w -> w.until < now);
        return List.copyOf(all.values());
    }

    private static boolean isWatched(List<Watch> watches, BlockPos p) {
        for (Watch w : watches) for (AABB a : w.places) if (a.contains(p.getX() + 0.5, p.getY() + 0.5, p.getZ() + 0.5)) return true;
        return false;
    }

    // ------------------------------------------------------------------------------------------------ what breaks things

    /** Last of all listeners, so that what other mods take care of themselves is gone from the list or the world already. */
    public static void exploded(ExplosionEvent.Detonate e) {
        if (!(e.getLevel() instanceof ServerLevel level) || !CoglingsConfig.REBUILD.get()) return;
        List<Watch> watches = watches(level);
        if (watches.isEmpty()) return;
        Explosion.BlockInteraction how = e.getExplosion().getBlockInteraction();
        if (how != Explosion.BlockInteraction.DESTROY && how != Explosion.BlockInteraction.DESTROY_WITH_DECAY) return;
        if (e.getExplosion().getIndirectSourceEntity() instanceof Player p) watches = watches.stream().filter(w -> !p.getUUID().equals(w.owner)).toList(); // whoever blasts their own ground means it
        if (watches.isEmpty()) return;
        Set<BlockPos> hit = new HashSet<>();
        for (BlockPos p : e.getAffectedBlocks()) if (isWatched(watches, p) && !level.getBlockState(p).isAir()) hit.add(p.immutable());
        if (hit.isEmpty()) return;
        of(level).noteAll(level, hit);
    }

    /** Doors broken by zombies, walls by the Wither. The game asks before the first blow, long before a door gives way. */
    public static void broken(LivingDestroyBlockEvent e) {
        if (!(e.getEntity().level() instanceof ServerLevel level) || e.isCanceled()) return;
        gone(level, e.getPos(), HOLDS);
    }

    /** Fire is about to eat this block, a Ravager to trample it or an Enderman to walk off with it. */
    public static void burning(Level level, BlockPos pos) { if (level instanceof ServerLevel s) gone(s, pos, FALLS); }

    private static void gone(ServerLevel level, BlockPos pos, int holds) {
        List<Watch> watches = watches(level);
        if (watches.isEmpty() || !CoglingsConfig.REBUILD.get() || !isWatched(watches, pos)) return;
        Wreckage w = of(level);
        BlockPos noted = w.noteAll(level, Set.of(pos.immutable()));
        if (noted != null && holds > FALLS) w.shaking.put(noted, level.getGameTime() + holds);
    }

    /** Torches, doors and carpets fall off when the block that held them goes, so they are noted as well. Those that stay are struck off the list at the next look. */
    @Nullable
    private BlockPos noteAll(ServerLevel level, Set<BlockPos> hit) {
        BlockPos last = null;
        for (BlockPos p : hit) last = note(level, p);
        for (BlockPos p : hit) for (Direction d : Direction.values()) {
            BlockPos n = p.relative(d);
            if (!level.isLoaded(n)) continue;
            BlockState s = level.getBlockState(n);
            if (!s.isAir() && !hit.contains(n) && !s.isCollisionShapeFullBlock(level, n)) note(level, n);
        }
        return last;
    }

    /** The second half of a door, a bed or a tall plant, seen from the first; null for everything else. */
    @Nullable
    public static BlockPos otherHalf(BlockPos pos, BlockState s) {
        if (s.hasProperty(BlockStateProperties.DOUBLE_BLOCK_HALF)) return pos.above();
        return s.hasProperty(BlockStateProperties.BED_PART) && s.hasProperty(BlockStateProperties.HORIZONTAL_FACING) ? pos.relative(s.getValue(BlockStateProperties.HORIZONTAL_FACING)) : null;
    }

    /** What a player gets who places the block: without the book, the record and the bottles that were in it, and with no foot on it. */
    static BlockState plain(BlockState s) {
        s = BlockHelper.setZeroAge(s);
        for (BooleanProperty p : EMPTY) if (s.hasProperty(p)) s = s.setValue(p, false);
        for (IntegerProperty p : NONE) if (s.hasProperty(p)) s = s.setValue(p, 0);
        if (s.hasProperty(BlockStateProperties.POWERED) && (s.getBlock() instanceof ButtonBlock || s.getBlock() instanceof BasePressurePlateBlock || s.getBlock() instanceof DetectorRailBlock)) s = s.setValue(BlockStateProperties.POWERED, false);
        return s;
    }

    private static final List<BooleanProperty> EMPTY = List.of(BlockStateProperties.HAS_BOOK, BlockStateProperties.HAS_RECORD, BlockStateProperties.HAS_BOTTLE_0, BlockStateProperties.HAS_BOTTLE_1, BlockStateProperties.HAS_BOTTLE_2,
        BlockStateProperties.TRIGGERED, BlockStateProperties.OCCUPIED, BlockStateProperties.CHISELED_BOOKSHELF_SLOT_0_OCCUPIED, BlockStateProperties.CHISELED_BOOKSHELF_SLOT_1_OCCUPIED, BlockStateProperties.CHISELED_BOOKSHELF_SLOT_2_OCCUPIED,
        BlockStateProperties.CHISELED_BOOKSHELF_SLOT_3_OCCUPIED, BlockStateProperties.CHISELED_BOOKSHELF_SLOT_4_OCCUPIED, BlockStateProperties.CHISELED_BOOKSHELF_SLOT_5_OCCUPIED);
    private static final List<IntegerProperty> NONE = List.of(BlockStateProperties.RESPAWN_ANCHOR_CHARGES, BlockStateProperties.BITES, BlockStateProperties.DUSTED);

    /** Create's list for its Schematicannon, and more where that is less than what falls out of the block again: several candles or petals in one spot, a flower in its pot. Null when a player couldn't place it. */
    @Nullable
    public static List<ItemStack> cost(ServerLevel level, BlockPos pos, BlockState s, @Nullable BlockEntity be) {
        if (s.getBlock() instanceof FlowerPotBlock pot && pot.getPotted() != Blocks.AIR) {
            ItemStack empty = new ItemStack(pot.getEmptyPot()), plant = new ItemStack(pot.getPotted());
            return empty.isEmpty() || plant.isEmpty() ? null : List.of(empty, plant);
        }
        ItemRequirement needs = ItemRequirement.of(s, be);
        if (needs.isInvalid() || needs.isEmpty()) return null;
        List<ItemStack> cost = new ArrayList<>();
        for (ItemRequirement.StackRequirement r : needs.getRequiredItems()) {
            if (r.usage != ItemUseType.CONSUME || r.stack.isEmpty()) return null;
            cost.stream().filter(c -> ItemStack.isSameItemSameComponents(c, r.stack)).findFirst().ifPresentOrElse(c -> c.grow(r.stack.getCount()), () -> cost.add(r.stack.copy()));
        }
        if (cost.size() == 1) {
            int falls = 0;
            for (ItemStack d : Block.getDrops(s, level, pos, be)) if (d.is(cost.get(0).getItem())) falls += d.getCount();
            if (falls > cost.get(0).getCount()) cost.get(0).setCount(falls);
        }
        return List.copyOf(cost);
    }

    /** Where it was noted, which for the second half of something is the place of the first. */
    @Nullable
    private BlockPos note(ServerLevel level, BlockPos pos) {
        BlockState s = level.getBlockState(pos);
        BlockPos first = s.hasProperty(BlockStateProperties.DOUBLE_BLOCK_HALF) && s.getValue(BlockStateProperties.DOUBLE_BLOCK_HALF) == DoubleBlockHalf.UPPER ? pos.below()
            : s.hasProperty(BlockStateProperties.BED_PART) && s.hasProperty(BlockStateProperties.HORIZONTAL_FACING) && s.getValue(BlockStateProperties.BED_PART) == BedPart.HEAD ? pos.relative(s.getValue(BlockStateProperties.HORIZONTAL_FACING).getOpposite()) : pos;
        if (first != pos) {
            if (!level.getBlockState(first).is(s.getBlock())) return null;
            s = level.getBlockState(first);
        }
        if (s.isAir() || s.is(LEFT_ALONE) || s.is(BlockTags.FIRE) || s.liquid() || s.canBeReplaced() || isTree(level, first, s)) return null; // what grows by itself is nobody's building
        BlockEntity be = level.getBlockEntity(first);
        if (be instanceof TrackBlockEntity) { // without the curve that began here: all its tracks have fallen out, and it is up to a player to lay it again
            s = s.setValue(TrackBlock.HAS_BE, false);
            be = null;
        }
        try {
            BlockState plain = plain(s);
            List<ItemStack> cost = cost(level, first, plain, be);
            if (cost == null) return null;
            CompoundTag data = be == null ? null : BlockHelper.prepareBlockEntityData(level, s, be);
            if (data != null && data.sizeInBytes() > BIGGEST) data = null;
            Lost l = new Lost(first.immutable(), plain, data, cost, Ships.of(level, first), level.getGameTime(), isGround(level, first, s));
            if (lost.size() >= MOST && !lost.containsKey(l.pos)) lost.remove(lost.keySet().iterator().next());
            lost.put(l.pos, l);
            setDirty();
            return l.pos;
        } catch (RuntimeException | LinkageError e) {
            Coglings.LOG.debug("{} can't be rebuilt", s, e);
            return null;
        }
    }

    /** Rock with more rock around it than there would be in a house, even at the foot of a wall that stands on rock. */
    private static boolean isGround(ServerLevel level, BlockPos pos, BlockState s) {
        if (!s.is(Blocks.STONE) && !s.is(Blocks.DEEPSLATE)) return false;
        int n = 0;
        for (BlockPos p : BlockPos.betweenClosed(pos.offset(-2, -2, -2), pos.offset(2, 2, 2))) {
            BlockState b = level.isLoaded(p) ? level.getBlockState(p) : Blocks.AIR.defaultBlockState();
            if ((b.is(BlockTags.BASE_STONE_OVERWORLD) || b.is(Tags.Blocks.ORES) || b.is(Tags.Blocks.GRAVELS)) && ++n >= ROCK) return true;
        }
        return false;
    }

    private static boolean isWildLeaf(BlockState s) { return s.getBlock() instanceof LeavesBlock && !s.getValue(LeavesBlock.PERSISTENT); }

    /** Its leaves, or a log with such leaves around or above it. */
    private static boolean isTree(ServerLevel level, BlockPos pos, BlockState s) {
        if (isWildLeaf(s)) return true;
        if (!s.is(BlockTags.LOGS)) return false;
        for (BlockPos p : BlockPos.betweenClosed(pos.offset(-1, 0, -1), pos.offset(1, 8, 1))) if (level.isLoaded(p) && isWildLeaf(level.getBlockState(p))) return true;
        return false;
    }

    // ------------------------------------------------------------------------------------------------ for those who repair

    /** What is missing in these places. Whatever stands again, or has something else in its place, is struck off. */
    public static List<Lost> in(ServerLevel level, List<AABB> places) {
        Wreckage w = of(level);
        if (w.lost.isEmpty()) return List.of();
        if (!CoglingsConfig.REBUILD.get()) {
            w.lost.clear();
            w.setDirty();
            return List.of();
        }
        long now = level.getGameTime();
        w.shaking.values().removeIf(t -> t < now);
        List<Lost> l = new ArrayList<>();
        for (Iterator<Lost> i = w.lost.values().iterator(); i.hasNext(); ) {
            Lost e = i.next();
            boolean over = now - e.when > CoglingsConfig.REBUILD_DAYS.get() * DAY;
            if (!over) {
                if (places.stream().noneMatch(a -> a.contains(e.pos.getX() + 0.5, e.pos.getY() + 0.5, e.pos.getZ() + 0.5)) || !level.isPositionEntityTicking(e.pos)) continue;
                BlockState there = level.getBlockState(e.pos);
                if (there.is(e.state.getBlock()) && now < w.shaking.getOrDefault(e.pos, e.when + FALLS)) continue; // it hasn't fallen yet
                over = !there.canBeReplaced() || there.is(e.state.getBlock()) || !java.util.Objects.equals(e.ship, Ships.of(level, e.pos));
            }
            if (over) {
                i.remove();
                w.setDirty();
            } else l.add(e);
        }
        return l;
    }

    public static void done(ServerLevel level, BlockPos pos) {
        Wreckage w = of(level);
        if (w.lost.remove(pos) != null) w.setDirty();
    }

    public static int count(ServerLevel level) { return of(level).lost.size(); }

    // ------------------------------------------------------------------------------------------------ saving

    private static Wreckage load(CompoundTag t, HolderLookup.Provider reg) {
        Wreckage w = new Wreckage();
        var blocks = reg.lookupOrThrow(Registries.BLOCK);
        List<BlockState> states = new ArrayList<>();
        for (Tag s : t.getList("States", Tag.TAG_COMPOUND)) states.add(NbtUtils.readBlockState(blocks, (CompoundTag) s));
        for (Tag x : t.getList("Lost", Tag.TAG_COMPOUND)) {
            CompoundTag e = (CompoundTag) x;
            int n = e.getInt("State");
            if (n < 0 || n >= states.size() || states.get(n).isAir()) continue; // its mod is gone
            List<ItemStack> cost = new ArrayList<>();
            for (Tag i : e.getList("Cost", Tag.TAG_COMPOUND)) ItemStack.parse(reg, i).ifPresent(cost::add);
            if (cost.isEmpty()) continue;
            BlockPos pos = BlockPos.of(e.getLong("Pos"));
            w.lost.put(pos, new Lost(pos, states.get(n), e.contains("Data") ? e.getCompound("Data") : null, cost, e.hasUUID("Ship") ? e.getUUID("Ship") : null, e.getLong("When"), e.getBoolean("Ground")));
        }
        return w;
    }

    @Override
    public CompoundTag save(CompoundTag t, HolderLookup.Provider reg) {
        Map<BlockState, Integer> states = new LinkedHashMap<>();
        ListTag all = new ListTag(), known = new ListTag();
        Collection<Lost> l = lost.values();
        for (Lost e : l) {
            CompoundTag c = new CompoundTag();
            c.putLong("Pos", e.pos.asLong());
            c.putInt("State", states.computeIfAbsent(e.state, s -> states.size()));
            if (e.data != null) c.put("Data", e.data);
            ListTag cost = new ListTag();
            for (ItemStack s : e.cost) cost.add(s.save(reg));
            c.put("Cost", cost);
            if (e.ship != null) c.putUUID("Ship", e.ship);
            c.putLong("When", e.when);
            if (e.ground) c.putBoolean("Ground", true);
            all.add(c);
        }
        for (BlockState s : states.keySet()) known.add(NbtUtils.writeBlockState(s));
        t.put("States", known);
        t.put("Lost", all);
        return t;
    }
}
