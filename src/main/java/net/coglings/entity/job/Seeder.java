package net.coglings.entity.job;

import it.unimi.dsi.fastutil.objects.Object2IntMap;
import it.unimi.dsi.fastutil.objects.Object2IntOpenHashMap;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import javax.annotation.Nullable;
import net.coglings.Coglings;
import net.coglings.Specialty;
import net.coglings.Talent;
import net.coglings.card.Job;
import net.coglings.card.Trade;
import net.coglings.entity.Claims;
import net.coglings.entity.Cogling;
import net.coglings.entity.CoglingStatus;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.AttachedStemBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CropBlock;
import net.minecraft.world.level.block.FarmBlock;
import net.minecraft.world.level.block.NetherWartBlock;
import net.minecraft.world.level.block.SeaPickleBlock;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.StemBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;

/**
 * The Seed Drill: bare places in its area are planted with what its chest holds. Farmland for a farmer, open ground for a forester, living coral blocks for a reefkeeper.
 * It never tills, and what it plants next to something is of the same kind, so a field stays one field.
 */
final class Seeder {
    static final TagKey<Item> NOT_SOWN = TagKey.create(Registries.ITEM, Coglings.id("not_sown")), IN_FOURS = TagKey.create(Registries.ITEM, Coglings.id("planted_in_fours")), BIG = TagKey.create(Registries.ITEM, Coglings.id("grows_big_in_fours"));
    private static final int MOST = 96, ARMFUL = 16, BAG = 64, PAUSE = 6, APART = 3, ASK_AGAIN = 200;
    private final HarvestJob job;
    private final Cogling c;
    private final Supply supply;
    /** Bare places that it has come past on its round. */
    private final Set<BlockPos> bare = new LinkedHashSet<>();
    private final List<BlockPos> todo = new ArrayList<>();
    @Nullable private Item kind;
    private int pause;
    private long again;

    Seeder(HarvestJob job) {
        this.job = job;
        c = job.who();
        supply = new Supply(c, job, job.stores());
    }

    void interrupt() {
        for (BlockPos p : todo) Claims.release(c.level(), p, c.getUUID());
        kind = null;
        todo.clear();
        supply.forget();
    }

    boolean isBusy() { return kind != null; }
    int loadLimit() { return isBusy() && c.knows(Talent.SEED_BAG) ? BAG : 0; }
    void newRound() { bare.clear(); }

    /** Asked of every block of its area. */
    void look(ServerLevel level, BlockPos pos, boolean aboard) {
        if (bare.size() >= MOST || !isBare(level, pos) || aboard && c.trade() == Trade.FORESTER || !job.mayUse(pos) || !level.mayInteract(c.hands(), pos)) return;
        bare.add(pos.immutable());
    }

    private boolean isBare(Level level, BlockPos pos) {
        BlockState s = level.getBlockState(pos), under = level.getBlockState(pos.below());
        return switch (c.trade()) {
            case FARMER -> {
                if (!s.isAir()) yield false;
                boolean soil = under.getBlock() instanceof FarmBlock, sand = under.is(Blocks.SOUL_SAND);
                if (!soil && !sand) yield false;
                boolean wart = false;
                for (Direction d : Direction.Plane.HORIZONTAL) {
                    Block b = level.getBlockState(pos.relative(d)).getBlock();
                    if (b instanceof StemBlock || b instanceof AttachedStemBlock) yield false; // a melon needs the place
                    wart |= b instanceof NetherWartBlock;
                }
                yield soil || wart;
            }
            case FORESTER -> under.is(BlockTags.DIRT) && s.canBeReplaced() && s.getFluidState().isEmpty() && hasRoom(level, pos);
            case REEFKEEPER -> under.is(BlockTags.CORAL_BLOCKS) && s.is(Blocks.WATER) && s.getFluidState().isSource() && Reef.around(level, pos) < 2;
            default -> false;
        };
    }

    /** Open sky, and no other tree near. */
    static boolean hasRoom(Level level, BlockPos pos) {
        if (!level.canSeeSky(pos)) return false;
        for (BlockPos p : BlockPos.betweenClosed(pos.offset(-APART, 0, -APART), pos.offset(APART, 1, APART))) {
            BlockState s = level.getBlockState(p);
            if (s.is(BlockTags.SAPLINGS) || s.is(BlockTags.LOGS)) return false;
        }
        return true;
    }

    private boolean isSeed(ItemStack s) {
        if (s.isEmpty() || s.is(NOT_SOWN)) return false;
        Block b = Block.byItem(s.getItem());
        return switch (c.trade()) {
            case FARMER -> b instanceof CropBlock || b instanceof NetherWartBlock;
            case FORESTER -> b.defaultBlockState().is(BlockTags.SAPLINGS);
            case REEFKEEPER -> b.defaultBlockState().is(BlockTags.CORALS) || b instanceof SeaPickleBlock;
            default -> false;
        };
    }

    private static BlockState plant(Level level, BlockPos pos, Item what) {
        BlockState s = Block.byItem(what).defaultBlockState();
        return s.hasProperty(BlockStateProperties.WATERLOGGED) ? s.setValue(BlockStateProperties.WATERLOGGED, level.getFluidState(pos).isSource()) : s;
    }

    private static boolean grows(Level level, BlockPos pos, Item what) { return plant(level, pos, what).canSurvive(level, pos); }

    /** What most of its neighbours are, as far as there is any of it. */
    @Nullable
    private static Item next(Level level, BlockPos pos, Object2IntMap<Item> there) {
        Object2IntMap<Item> n = new Object2IntOpenHashMap<>();
        for (BlockPos p : BlockPos.betweenClosed(pos.offset(-1, 0, -1), pos.offset(1, 0, 1))) {
            BlockState s = level.getBlockState(p);
            Item i = s.getBlock() instanceof CropBlock || s.getBlock() instanceof NetherWartBlock ? s.getBlock().getCloneItemStack(level, p, s).getItem() : null;
            if (i != null && there.containsKey(i)) n.mergeInt(i, 1, Integer::sum);
        }
        return most(n);
    }

    @Nullable
    private static Item most(Object2IntMap<Item> n) {
        Item best = null;
        for (Object2IntMap.Entry<Item> e : n.object2IntEntrySet()) if (best == null || e.getIntValue() > n.getInt(best)) best = e.getKey();
        return best;
    }

    /** At the end of a round, with empty arms: whether there is something to plant, and something to plant it with. */
    boolean begin(ServerLevel level) {
        if (!c.is(Specialty.SEED_DRILL) || bare.isEmpty() || level.getGameTime() < again) return false;
        Object2IntMap<Item> all = new Object2IntOpenHashMap<>();
        supply.count(all);
        all.object2IntEntrySet().removeIf(e -> !isSeed(e.getKey().getDefaultInstance()) || e.getIntValue() < (e.getKey().getDefaultInstance().is(IN_FOURS) ? 4 : 1));
        bare.removeIf(p -> !isBare(level, p));
        for (Item i : List.copyOf(all.keySet())) if (bare.stream().noneMatch(p -> grows(level, p, i))) all.removeInt(i);
        if (all.isEmpty() || bare.isEmpty()) {
            again = level.getGameTime() + ASK_AGAIN;
            return false;
        }
        boolean even = c.knows(Talent.STRAIGHT_ROWS);
        Item what = null;
        rows.clear();
        if (even && c.trade() == Trade.FARMER) what = plan(level, all);
        else if (even) for (Object2IntMap.Entry<Item> e : all.object2IntEntrySet()) if (what == null || e.getIntValue() < all.getInt(what)) what = e.getKey();
        if (!even) {
            Object2IntMap<Item> votes = new Object2IntOpenHashMap<>();
            for (BlockPos p : bare) if (next(level, p, all) instanceof Item i) votes.mergeInt(i, 1, Integer::sum);
            what = votes.isEmpty() ? most(all) : most(votes);
        }
        kind = what;
        todo.clear();
        for (BlockPos p : bare) if (grows(level, p, kind) && (rows.isEmpty() ? even || !(next(level, p, all) instanceof Item i) || i == kind : rows.get(p.getZ()) == kind)) todo.add(p);
        if (!todo.isEmpty()) return true;
        interrupt();
        return false;
    }

    /** STRAIGHT_ROWS: what belongs into each row of the field. Crops with another kind on either side grow up to twice as fast: that is a rule of the game. */
    private final Map<Integer, Item> rows = new TreeMap<>();

    /** Each row keeps what already grows there. Others get what the rows beside them don't have, and of that what there is least of. Returns what most places need. */
    @Nullable
    private Item plan(ServerLevel level, Object2IntMap<Item> all) {
        Map<Integer, Item> there = new HashMap<>();
        Set<Integer> wanted = new java.util.TreeSet<>();
        for (BlockPos p : bare) {
            wanted.add(p.getZ());
            for (int dz = -1; dz <= 1; dz++) for (int dx = -4; dx <= 4 && !there.containsKey(p.getZ() + dz); dx++) {
                BlockPos q = p.offset(dx, 0, dz);
                BlockState s = level.getBlockState(q);
                if (s.getBlock() instanceof CropBlock || s.getBlock() instanceof NetherWartBlock) there.put(q.getZ(), s.getBlock().getCloneItemStack(level, q, s).getItem());
            }
        }
        List<Item> kinds = new ArrayList<>(all.keySet());
        kinds.sort(java.util.Comparator.comparingInt((Item i) -> all.getInt(i)).thenComparing(Item::toString));
        Object2IntMap<Item> need = new Object2IntOpenHashMap<>();
        for (int z : wanted) {
            Item before = rows.getOrDefault(z - 1, there.get(z - 1)), after = there.get(z + 1), own = there.get(z);
            if (own == null || !all.containsKey(own)) {
                own = null;
                for (Item i : kinds) if (own == null && i != before && i != after) own = i;
                for (Item i : kinds) if (own == null && i != before) own = i;
                if (own == null) own = kinds.get(0);
            }
            rows.put(z, own);
            Item of = own;
            need.mergeInt(own, (int) bare.stream().filter(p -> p.getZ() == z && grows(level, p, of)).count(), Integer::sum);
        }
        return most(need);
    }

    private CoglingStatus done() {
        interrupt();
        bare.clear(); // the next round looks again
        return CoglingStatus.WORKING;
    }

    CoglingStatus tick(ServerLevel level) {
        if (pause > 0) {
            pause--;
            return CoglingStatus.WORKING;
        }
        if (!c.is(Specialty.SEED_DRILL)) return done();
        ItemStack one = kind.getDefaultInstance();
        boolean fours = one.is(IN_FOURS);
        int least = fours ? 4 : 1;
        if (supply.held(s -> s.is(kind)) < least) {
            if (sown) { // the armful is used up: what has grown ripe meanwhile comes first
                sown = false;
                return done();
            }
            CoglingStatus s = supply.fetch(x -> x.is(kind), x -> x.is(kind), least, c.knows(Talent.SEED_BAG) ? BAG : ARMFUL);
            if (s == CoglingStatus.STUCK || s == CoglingStatus.UNREACHABLE) {
                again = level.getGameTime() + ASK_AGAIN;
                done();
                return s;
            }
            if (s != null) return s;
        }
        BlockPos at = null;
        todo.removeIf(p -> !isBare(level, p) || !Claims.isFree(level, p, c.getUUID()));
        for (BlockPos p : todo) if (at == null || p.distToCenterSqr(c.position()) < at.distToCenterSqr(c.position())) at = p;
        if (at == null) {
            sown = false;
            return done();
        }
        Claims.claim(level, at, c.getUUID());
        switch (c.travel().near(at, 2.3)) {
            case MOVING -> { return CoglingStatus.WALKING; }
            case FAILED -> { todo.remove(at); return CoglingStatus.UNREACHABLE; }
            case ARRIVED -> { }
        }
        c.travel().stop();
        todo.remove(at);
        boolean master = c.knows(Talent.WIDE_DRILL);
        int set = 0;
        if (c.trade() == Trade.FORESTER) {
            if (fours || master && one.is(BIG) && supply.held(s -> s.is(kind)) >= 4) set = four(level, at);
            if (set == 0 && !fours && sow(level, at)) set = 1;
        } else {
            if (sow(level, at)) set = 1;
            if (set > 0 && master) for (BlockPos p : List.copyOf(todo)) if (Math.abs(p.getX() - at.getX()) <= 1 && Math.abs(p.getZ() - at.getZ()) <= 1 && p.getY() == at.getY() && supply.held(s -> s.is(kind)) > 0 && isBare(level, p) && Claims.isFree(level, p, c.getUUID())) {
                todo.remove(p);
                if (sow(level, p)) set++;
            }
        }
        if (set == 0) {
            c.travel().avoid(at); // a protection mod said no, or there is no room for four
            return CoglingStatus.WORKING;
        }
        sown = true;
        if (c.knows(Talent.WELL_WATERED)) {
            Tended.water(level, at);
            if (c.trade() == Trade.REEFKEEPER && ++watered % OFFSHOOT == 0) for (BlockPos p : List.copyOf(todo)) if (isBare(level, p) && p.closerThan(at, 6) && Claims.isFree(level, p, c.getUUID()) && Rounds.put(c, level, p, plant(level, p, kind))) { // what can't grow any faster comes with an offshoot
                todo.remove(p);
                break;
            }
        }
        c.toss(at, one, false);
        c.spend(net.coglings.CoglingsConfig.ACTION_COST.get() * (set - 1));
        c.service().add(Job.HARVEST, set);
        c.award("step/sower");
        pause = PAUSE;
        return CoglingStatus.WORKING;
    }

    private static final int OFFSHOOT = 3;
    private int watered, saved;

    /** Whether any of this armful is in the ground already. */
    private boolean sown;

    private boolean sow(ServerLevel level, BlockPos p) {
        BlockState s = plant(level, p, kind);
        boolean free = false;
        if (c.knows(Talent.SPROUTED)) {
            BlockState up = Tended.sprouted(s);
            free = up == s && ++saved % 2 == 0; // what doesn't sprout is made to last
            s = up;
        }
        if (!s.canSurvive(level, p) || !Rounds.put(c, level, p, s)) return false;
        if (!free) supply.use(x -> x.is(kind), 1);
        SoundType sound = s.getSoundType(level, p, c);
        level.playSound(null, p, sound.getPlaceSound(), SoundSource.BLOCKS, (sound.getVolume() + 1F) / 2F, sound.getPitch() * 0.8F);
        return true;
    }

    /** One of the squares of four that this place belongs to, if there is room for a whole one. */
    private int four(ServerLevel level, BlockPos at) {
        for (int dx = -1; dx <= 0; dx++) for (int dz = -1; dz <= 0; dz++) {
            List<BlockPos> square = List.of(at.offset(dx, 0, dz), at.offset(dx + 1, 0, dz), at.offset(dx, 0, dz + 1), at.offset(dx + 1, 0, dz + 1));
            if (!square.stream().allMatch(p -> level.getBlockState(p).canBeReplaced() && level.getFluidState(p).isEmpty() && grows(level, p, kind) && hasRoom(level, p) && job.mayUse(p) && level.mayInteract(c.hands(), p))) continue;
            int n = 0;
            for (BlockPos p : square) if (sow(level, p)) n++;
            return n;
        }
        return 0;
    }
}
