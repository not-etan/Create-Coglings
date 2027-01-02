package net.coglings.entity.job;

import com.simibubi.create.content.logistics.filter.FilterItemStack;
import com.simibubi.create.foundation.utility.BlockHelper;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Predicate;
import javax.annotation.Nullable;
import net.coglings.Coglings;
import net.coglings.CoglingsConfig;
import net.coglings.Specialty;
import net.coglings.Talent;
import net.coglings.card.Job;
import net.coglings.card.PointMode;
import net.coglings.card.WorkCard;
import net.coglings.card.WorkPoint;
import net.coglings.entity.Cogling;
import net.coglings.entity.CoglingStatus;
import net.coglings.entity.ItemPort;
import net.coglings.route.Track;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.FluidTags;
import net.minecraft.tags.ItemTags;
import net.minecraft.tags.TagKey;
import net.minecraft.util.Mth;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.EmptyBlockGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.FallingBlock;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.neoforged.neoforge.common.util.BlockSnapshot;
import net.neoforged.neoforge.event.EventHooks;

/**
 * The paver: turns a way that was walked once into a road. It lays the blocks from its marked inventories in place of the top layer of natural ground, builds small bridges
 * over water and ditches, and puts up lamps at the side. Whatever somebody has built stays as it is. What it digs up goes into the inventory where it gets the next armful.
 * It works from one end to the other, a stretch at a time, and looks the whole road over again every now and then, so holes are mended as well.
 */
final class PaveJob extends WorkJob {
    /** Natural ground, the only thing that it takes away. */
    private static final TagKey<Block> GROUND = TagKey.create(Registries.BLOCK, Coglings.id("paver_ground"));
    private static final TagKey<Item> LAMPS = TagKey.create(Registries.ITEM, Coglings.id("paver_lamps"));
    private static final int STRETCH = 12, FLIGHT = 10, PAUSE = 4, HOP = 12, FAR = 20, AGAIN = 600, KINDS_EVERY = 200, SHUN = 1200, WAIT = 100, REFUSED = 3, NOT_OURS = 12_000;
    private static final double REACH = 4, PACE = 0.12;

    /** @param k how many blocks from the beginning the middle of the road is that it belongs to, @param off how far from there it is */
    private record Cell(int x, int z, double k, double off) {}
    /** The road at one place: how high it lies, whether something has to carry it there, and whether nothing does yet. */
    private record Bed(int y, boolean bridge, boolean gap, boolean closed) {}
    private enum Act { PAVE, FILL, BRIDGE, DIG, POST, LAMP, STAIR }
    private record Todo(Act act, BlockPos at) {}

    @Nullable private final Track track;
    private final double half;
    /** All of its inventories, and those it looks into just now: for an armful it makes up its mind and keeps to one. */
    private final List<WorkPoint> all, stores;
    @Nullable private WorkPoint store;
    private final Supply supply;
    private final FilterItemStack filter;
    private final Swing swing;
    private final Map<BlockPos, Long> shunned = new HashMap<>();
    /** Chunks where a land claim said no a few times, and until when it asks no more there. Or it would walk up and down in them for good, a minute after the first no. */
    private final Map<Long, Long> closed = new HashMap<>();
    private final Map<Long, Integer> refusals = new HashMap<>();
    private final Map<Integer, Bed> beds = new HashMap<>();
    /** What there is in the inventories: to pave with, for bridges, and for lamps. */
    private final List<Item> paving = new ArrayList<>(), planks = new ArrayList<>(), lamps = new ArrayList<>(), posts = new ArrayList<>();
    private final List<Item> stock = new ArrayList<>();
    private final Set<Item> armful = new java.util.HashSet<>();
    private int perKind;
    private long kindsUntil, idleUntil;
    private int stretch, flight, pause, wait, hopFails;
    private boolean any, wide, left, bridged;
    private List<Cell> cells;
    private int cellsOf = -1;
    @Nullable private Todo todo;
    private ItemStack laying = ItemStack.EMPTY;
    /** Where on the road it was last wound at a dock, or -1. */
    private double dock = -1;
    private boolean homeward;
    @Nullable private BlockPos hop;

    PaveJob(Cogling c, WorkCard card) {
        super(c, card);
        track = card.route().isEmpty() ? null : new Track(card.route());
        half = (card.roadWidth() - 1) / 2.0 + 0.45;
        all = card.points(PointMode.TAKE);
        stores = new ArrayList<>(all);
        supply = new Supply(c, this, stores);
        filter = CardFilter.of(card);
        swing = new Swing(c);
    }

    @Override public void save(CompoundTag t) {
        t.putInt("Stretch", stretch);
        t.putDouble("Dock", dock);
        t.putBoolean("Any", any);
    }

    @Override public void load(CompoundTag t) {
        if (!t.contains("Stretch")) return;
        stretch = t.getInt("Stretch");
        dock = t.getDouble("Dock");
        any = t.getBoolean("Any");
    }

    @Override public void interrupt() {
        super.interrupt();
        todo = null;
        hop = null;
        flight = pause = 0;
        supply.forget();
    }

    /** Its range goes with it along the road. */
    @Override protected boolean usable(BlockPos pos) { return !c.travel().isAvoided(pos) && ticking(pos) && c.isWhereMarked(pos); }

    /** The marks are spread along the road. */
    @Override @Nullable public WorkPoint trouble() {
        for (WorkPoint p : card.points()) if (!p.isHere(c.level())) return p;
        return null;
    }

    @Override public void observe() {
        super.observe();
        if (track != null && c.tickCount % 10 == 0 && c.isAtDock()) dock = track.nearest(c.position());
    }

    // ------------------------------------------------------------------------------------------------ the day's work

    @Override
    public CoglingStatus tick() {
        if (track == null || all.isEmpty()) return CoglingStatus.NOTHING;
        if (todo == null && !allowed()) return CoglingStatus.WATCHING;
        ServerLevel level = (ServerLevel) c.level();
        CoglingStatus home = flight > 0 ? null : homeward();
        if (home != null) return home;
        if (pause > 0) {
            pause--;
            return CoglingStatus.WORKING;
        }
        if (wait > 0) {
            wait--;
            return CoglingStatus.STUCK;
        }
        if (todo != null) return carryOut(level);
        if (level.getGameTime() < idleUntil) return CoglingStatus.NOTHING;
        kinds(level);
        if (paving.isEmpty()) {
            c.setAt(Component.translatable("create_coglings.goggles.needs_paving"));
            wait = WAIT;
            kindsUntil = 0;
            if (store != null) nearestFirst();
            CoglingStatus s = supply.giveBack(i -> true);
            return s != null ? s : CoglingStatus.STUCK;
        }
        return choose(level);
    }

    private int stretches() { return Math.max(1, (int) Math.ceil(track.length() / STRETCH)); }

    private CoglingStatus choose(ServerLevel level) {
        if (stretch >= stretches()) stretch = 0;
        shunned.values().removeIf(t -> t < level.getGameTime());
        closed.values().removeIf(t -> t < level.getGameTime());
        beds.clear();
        double from = stretch * STRETCH, to = Math.min(track.length(), from + STRETCH);
        if (!ticking(BlockPos.containing(track.at(from))) || !ticking(BlockPos.containing(track.at(to)))) { // nobody has been near there: it can go and see
            if (stretch == 0 && from == 0 && track.length() <= STRETCH) return CoglingStatus.STANDBY;
            return toward(level, from + STRETCH / 2.0);
        }
        for (Cell cell : cells()) {
            todo = look(level, cell);
            if (todo != null) break;
        }
        if (todo == null) todo = lamp(level, (from + to) / 2);
        if (todo != null) {
            any = true;
            c.setAt(Component.translatable("create_coglings.goggles.paves", (int) from, (int) Math.round(track.length())));
            return CoglingStatus.WORKING;
        }
        if (++stretch < stretches()) return CoglingStatus.WALKING;
        stretch = 0;
        c.setAt(Component.translatable(wide ? "create_coglings.goggles.paved_but_gap" : left ? "create_coglings.goggles.paved_mostly" : "create_coglings.goggles.paved", (int) Math.round(track.length())));
        if (any && !wide && !left) c.award("paver");
        wide = left = false;
        if (c.isCarrying()) {
            if (store != null) nearestFirst();
            CoglingStatus s = supply.giveBack(i -> true);
            if (s != null) return s;
        }
        if (!any) idleUntil = level.getGameTime() + AGAIN;
        any = false;
        return CoglingStatus.NOTHING;
    }

    // ------------------------------------------------------------------------------------------------ the shape of the road

    /** All columns of this stretch, those at its beginning and in the middle first. Each belongs to the nearest place on the line, which may be in the next stretch. */
    private List<Cell> cells() {
        if (cellsOf == stretch) return cells;
        cellsOf = stretch;
        double from = stretch * STRETCH, to = from + STRETCH;
        Map<Long, Cell> best = new HashMap<>();
        int r = (int) Math.ceil(half);
        double first = Math.max(0, from - 4), last = Math.min(track.length() - 1e-4, to + 4);
        for (int i = 0; first + 0.5 * i < last + 0.5; i++) {
            double s = Math.min(first + 0.5 * i, last); // the very end, too
            Vec3 at = track.at(s);
            int x0 = Mth.floor(at.x), z0 = Mth.floor(at.z);
            for (int x = x0 - r; x <= x0 + r; x++) for (int z = z0 - r; z <= z0 + r; z++) {
                double off = Math.hypot(x + 0.5 - at.x, z + 0.5 - at.z);
                if (off > half) continue;
                Cell old = best.get(net.minecraft.world.level.ChunkPos.asLong(x, z));
                if (old == null || off < old.off - 1e-6) best.put(net.minecraft.world.level.ChunkPos.asLong(x, z), new Cell(x, z, s, off));
            }
        }
        cells = new ArrayList<>(best.values().stream().filter(c -> c.k >= from && c.k < to).toList());
        cells.sort(Comparator.comparingDouble((Cell c) -> Math.floor(c.k)).thenComparingDouble(Cell::off).thenComparingInt(Cell::x).thenComparingInt(Cell::z));
        return cells;
    }

    private static boolean isSolid(ServerLevel level, BlockPos p) { return !level.getBlockState(p).getCollisionShape(level, p).isEmpty(); }

    /** What the line runs over at this many blocks from its beginning. */
    private Bed bed(ServerLevel level, int k) {
        Bed b = beds.get(k);
        if (b != null) return b;
        Vec3 at = track.at(Math.min(k, track.length() - 1e-4));
        int feet = Mth.floor(at.y + 0.01);
        b = new Bed(feet - 1, true, true, false); // nothing but air, unless there is
        for (int y = feet + 1; y >= feet - 4; y--) {
            BlockPos p = BlockPos.containing(at.x, y, at.z);
            BlockState s = level.getBlockState(p);
            VoxelShape shape = s.getCollisionShape(level, p);
            if (!shape.isEmpty()) {
                boolean closed = shape.max(Direction.Axis.Y) > 1 || s.getBlock() instanceof LeavesBlock || y == feet + 1 && (isSolid(level, p.above()) || isSolid(level, p.above(2)));
                b = new Bed(y, !isSolid(level, p.below()), false, closed);
                break;
            }
            if (!s.getFluidState().isEmpty()) {
                b = new Bed(y, true, true, !s.getFluidState().is(FluidTags.WATER));
                break;
            }
        }
        beds.put(k, b);
        return b;
    }

    /** With a crane three times as far. */
    private int longest() { return CoglingsConfig.LONGEST_BRIDGE.get() * (Crane.isOn(c) ? 3 : 1); }

    /** How long the gap is that this place is in, as far as it matters. */
    private int gap(ServerLevel level, int k) {
        int n = 1, most = longest() + 1;
        for (int d = -1; d < 2; d += 2) for (int i = k + d; i >= 0 && i <= track.length() && n < most && bed(level, i).gap; i += d) n++;
        return n;
    }

    private boolean isGround(BlockState s) { return s.is(GROUND) && !(hasFilter() && filter.test(c.level(), new ItemStack(s.getBlock()))); }
    private boolean hasFilter() { return !card.filter().isEmpty(); }

    @Nullable
    private Todo look(ServerLevel level, Cell cell) {
        int k = (int) Math.round(cell.k);
        Bed bed = bed(level, k);
        BlockPos at = new BlockPos(cell.x, bed.y, cell.z), over = at.above();
        if (shunned.containsKey(at) || shunned.containsKey(over) || isClosed(at)) {
            left = true;
            return null;
        }
        if (bed.closed) return null;
        if (bed.gap && gap(level, k) > longest()) {
            wide = true;
            return null;
        }
        BlockState here = level.getBlockState(at), above = level.getBlockState(over);
        if (isSolid(level, over)) return above.is(GROUND) && !isSolid(level, over.above()) && cell.off > 0.8 ? new Todo(Act.DIG, over) : null; // a bump at the side. Anything else there has its reasons
        if (isGround(here)) return new Todo(Act.PAVE, at);
        if (!here.canBeReplaced()) {
            if (!above.canBeReplaced() || !above.getFluidState().isEmpty()) return null;
            if (c.is(Specialty.MASON_CHISEL) && rises(level, k, bed) != null && !(here.getBlock() instanceof StairBlock)) return new Todo(Act.STAIR, over);
            return Crane.isOn(c) && bed.bridge && half > 1.2 && cell.off > half - 0.95 && !posts.isEmpty() && isOverNothing(level, at) ? new Todo(Act.POST, over) : null; // a railing
        }
        if (bed.bridge) return new Todo(Act.BRIDGE, at);
        return isSolid(level, at.below()) && here.getFluidState().isEmpty() ? new Todo(Act.FILL, at) : null;
    }

    private static boolean isOverNothing(ServerLevel level, BlockPos at) {
        for (int d = 1; d <= 2; d++) if (isSolid(level, at.below(d))) return false;
        return true;
    }

    /** Which way the road goes up by one from here, if it does. */
    @Nullable
    private Direction rises(ServerLevel level, int k, Bed bed) {
        for (int d = -1; d < 2; d += 2) {
            if (k + d < 0 || k + d > track.length()) continue;
            Bed next = bed(level, k + d);
            if (next.y != bed.y + 1 || next.gap || next.closed) continue;
            Vec3 a = track.at(Math.min(k, track.length() - 1e-4)), b = track.at(Math.min(k + d, track.length() - 1e-4));
            if (level.getBlockState(BlockPos.containing(b.x, next.y, b.z)).getBlock() instanceof StairBlock) continue;
            return Direction.getNearest(b.x - a.x, 0, b.z - a.z);
        }
        return null;
    }

    /** A lamp beside the middle of this stretch, on a post if there are fences. Null if there is light already, or no lamp. */
    @Nullable
    private Todo lamp(ServerLevel level, double middle) {
        int every = CoglingsConfig.LAMP_EVERY.get();
        if (every == 0 || lamps.isEmpty()) return null;
        for (double s = Math.ceil(stretch * STRETCH / (double) every) * every + 0.0; s < Math.min((stretch + 1) * STRETCH, track.length()); s += every) {
            double at = s == 0 ? Math.min(2, track.length() / 2) : s; // not in the doorway
            BlockPos spot = beside(level, at);
            if (spot == null) continue;
            if (level.getBlockState(spot).is(BlockTags.FENCES)) return new Todo(Act.LAMP, spot.above());
            return new Todo(posts.isEmpty() ? Act.LAMP : Act.POST, spot);
        }
        return null;
    }

    @Nullable
    private BlockPos beside(ServerLevel level, double s) {
        BlockPos best = null;
        for (int d : new int[] {0, 1, -1, 2, -2, 3, -3}) {
            double at = s + d;
            if (at < 0 || at >= track.length()) continue;
            Vec3 line = track.at(at);
            double yaw = Math.toRadians(track.yaw(at, 1));
            for (int side = -1; side < 2; side += 2) {
                int sign = (stretch & 1) == 0 ? side : -side;
                int x = Mth.floor(line.x + Math.cos(yaw) * sign * (half + 0.7)), z = Mth.floor(line.z + Math.sin(yaw) * sign * (half + 0.7));
                if (isRoad(x, z, at)) continue;
                for (int dy = 1; dy >= -2; dy--) {
                    BlockPos p = new BlockPos(x, bed(level, (int) Math.round(at)).y + 1 + dy, z);
                    if (isLit(level, p)) return null;
                    if (!level.getBlockState(p.below()).isFaceSturdy(level, p.below(), Direction.UP)) continue;
                    boolean post = level.getBlockState(p).is(BlockTags.FENCES) && level.getBlockState(p.above()).canBeReplaced();
                    if (!post && (!level.getBlockState(p).canBeReplaced() || !level.getBlockState(p).getFluidState().isEmpty() || !level.getBlockState(p.above()).isAir()) || shunned.containsKey(p) || shunned.containsKey(p.above()) || isClosed(p)) break;
                    if (post) return p;
                    if (best == null) best = p;
                    break;
                }
            }
        }
        return best;
    }

    private boolean isRoad(int x, int z, double s) {
        for (double at = Math.max(0, s - 6); at <= Math.min(track.length() - 1e-4, s + 6); at += 0.5) {
            Vec3 p = track.at(at);
            if (Math.hypot(x + 0.5 - p.x, z + 0.5 - p.z) <= half) return true;
        }
        return false;
    }

    private static boolean isLit(ServerLevel level, BlockPos at) {
        for (BlockPos p : BlockPos.betweenClosed(at.offset(-2, -1, -2), at.offset(2, 3, 2))) if (level.getBlockState(p).getLightEmission(level, p) >= 10) return true;
        return false;
    }

    // ------------------------------------------------------------------------------------------------ material

    /** Whole blocks without a life of their own. Dug up earth is only laid again if the card asks for it. */
    private boolean isPaving(ItemStack s) {
        if (!(s.getItem() instanceof BlockItem b) || b.getBlock() instanceof EntityBlock || b.getBlock() instanceof LeavesBlock) return false;
        if (hasFilter() ? !filter.test(c.level(), s) : b.getBlock().defaultBlockState().is(GROUND)) return false;
        return Block.isShapeFullBlock(b.getBlock().defaultBlockState().getCollisionShape(EmptyBlockGetter.INSTANCE, BlockPos.ZERO));
    }

    private void kinds(ServerLevel level) {
        if (level.getGameTime() < kindsUntil) return;
        kindsUntil = level.getGameTime() + KINDS_EVERY;
        Set<Item> road = new LinkedHashSet<>(), wood = new LinkedHashSet<>(), light = new LinkedHashSet<>(), fence = new LinkedHashSet<>();
        nearestFirst();
        Predicate<ItemStack> sort = s -> {
            if (s.is(LAMPS)) light.add(s.getItem());
            else if (s.is(ItemTags.FENCES)) fence.add(s.getItem());
            else if (isPaving(s)) road.add(s.getItem());
            if (s.is(ItemTags.PLANKS)) wood.add(s.getItem());
            return false;
        };
        for (ItemStack s : c.load().getItems()) if (!s.isEmpty()) sort.test(s);
        supply.with(sort);
        fill(planks, wood);
        fill(lamps, light);
        fill(posts, fence);
        if (!hasFilter() && !wood.containsAll(road)) road.removeAll(wood); // those are for the bridges
        fill(paving, road);
    }

    private static void fill(List<Item> l, Set<Item> with) {
        l.clear();
        l.addAll(with);
    }

    private void nearestFirst() {
        supply.forget();
        store = null;
        stores.clear();
        stores.addAll(all);
        stores.sort(Comparator.comparingDouble(p -> p.pos().distToCenterSqr(c.position())));
        stores.removeIf(p -> shunned.containsKey(p.pos()));
    }

    /** The one that it goes to for this. Null if there is none, or none that it gets to. */
    @Nullable
    private WorkPoint store(Predicate<ItemStack> what) {
        if (store != null && supply.with(what) != null) return store;
        nearestFirst();
        store = supply.with(what);
        if (store != null) stores.removeIf(p -> p != store);
        return store;
    }

    /** On the far side of something that has no bridge yet: another one, then. */
    private CoglingStatus notThere(ServerLevel level) {
        shunned.put(store.pos(), level.getGameTime() + SHUN);
        store = null;
        wait = 0;
        return CoglingStatus.WORKING;
    }

    /** Which of the kinds goes here: always the same for one place, so that a mixed road looks mixed. */
    private Item pick(List<Item> of, BlockPos at) { return of.get(Math.floorMod((int) (Mth.getSeed(at) >> 16), of.size())); }

    @Nullable
    private Item material(ServerLevel level, Todo t) {
        List<Item> l = switch (t.act) {
            case DIG -> null;
            case POST -> posts;
            case STAIR -> paving.stream().filter(i -> Cuts.stairs(c, level, i) != null).toList();
            case LAMP -> lamps;
            case BRIDGE -> planks.isEmpty() ? paving.stream().filter(i -> !(Block.byItem(i) instanceof FallingBlock)).toList() : planks;
            default -> paving;
        };
        return l == null || l.isEmpty() ? null : pick(l, t.act == Act.BRIDGE || t.act == Act.STAIR || t.act == Act.POST || t.act == Act.LAMP ? BlockPos.ZERO : t.at);
    }

    /** An armful with some of each kind. Null when it has what it needs. */
    @Nullable
    private CoglingStatus fetch(ServerLevel level, Item need) {
        if (stock.isEmpty()) {
            if (supply.held(s -> s.is(need)) > 0) return null;
            stock.add(need);
            boolean light = lamps.contains(need) || posts.contains(need);
            if (light) for (Item i : List.of(pick(lamps, BlockPos.ZERO), posts.isEmpty() ? need : pick(posts, BlockPos.ZERO))) if (!stock.contains(i)) stock.add(i);
            if (!light && paving.contains(need)) for (Item i : paving) if (i != need && stock.size() < 4) stock.add(i);
            perKind = light ? 2 : Math.max(1, (c.loadLimit() - 2) / stock.size()); // what it digs up needs room, too
            armful.clear();
            armful.addAll(stock); // anything else goes back first
        }
        Item now = stock.get(0);
        Predicate<ItemStack> is = s -> s.is(now);
        if (supply.held(is) >= Math.min(perKind, new ItemStack(now).getMaxStackSize())) {
            stock.remove(0);
            return CoglingStatus.WORKING;
        }
        WorkPoint p = store(is);
        if (p != null && p.pos().distToCenterSqr(c.position()) > FAR * FAR) {
            CoglingStatus s = toward(level, track.nearest(p.pos().getCenter()));
            return s == CoglingStatus.STUCK ? notThere(level) : s;
        }
        CoglingStatus s = p == null && !net.coglings.entity.Toolbox.has(c, is) ? CoglingStatus.STUCK : supply.fetch(is, i -> armful.contains(i.getItem()), perKind, perKind);
        if (s == CoglingStatus.WALKING) return s;
        if (s == CoglingStatus.UNREACHABLE) return notThere(level);
        stock.remove(0); // got it, or as much as there was
        if (supply.held(is) > 0) return CoglingStatus.WORKING;
        kindsUntil = 0;
        if (now != need) return CoglingStatus.WORKING;
        stock.clear();
        todo = null; // another look at what there is
        return CoglingStatus.WORKING;
    }

    // ------------------------------------------------------------------------------------------------ laying

    private CoglingStatus carryOut(ServerLevel level) {
        Todo t = todo;
        Item item = laying.isEmpty() ? material(level, t) : laying.getItem();
        if (item == null && t.act != Act.DIG) return give(t, level);
        if (flight > 0) {
            if (--flight > 0) return CoglingStatus.WORKING;
            put(level, t);
            more(level, t);
            laying = ItemStack.EMPTY;
            todo = null;
            swing.blow();
            pause = swing.time(PAUSE);
            return CoglingStatus.WORKING;
        }
        if (t.act != Act.DIG) {
            CoglingStatus s = fetch(level, item);
            if (s != null) return s;
        }
        if (t.at.distToCenterSqr(c.position()) > FAR * FAR) {
            CoglingStatus s = toward(level, track.nearest(t.at.getCenter()));
            return s == CoglingStatus.STUCK ? give(t, level) : s;
        }
        hop = null;
        switch (c.travel().near(t.at, Crane.isOn(c) ? Crane.reach(c) : REACH)) {
            case MOVING -> { return CoglingStatus.WALKING; }
            case FAILED -> { return give(t, level); }
            case ARRIVED -> { }
        }
        if (!level.mayInteract(c.hands(), t.at)) return refused(t, level);
        if (t.act == Act.DIG) c.act(t.at);
        else {
            laying = new ItemStack(item);
            c.toss(t.at, t.act == Act.STAIR ? new ItemStack(Cuts.stairs(c, level, item)) : laying, false);
        }
        flight = t.act == Act.DIG ? 5 : swing.time(Crane.isSwing(c, t.at) ? 2 * FLIGHT : FLIGHT);
        if (Crane.isSwing(c, t.at)) c.spend(CoglingsConfig.ACTION_COST.get());
        return CoglingStatus.WORKING;
    }

    /** TWO_HANDS and THREE_HOOKS: the next places that take the same go along. */
    private void more(ServerLevel level, Todo t) {
        int n = c.knows(Talent.THREE_HOOKS) ? 2 : c.knows(Talent.TWO_HANDS) ? 1 : 0;
        if (n == 0 || t.act != Act.PAVE && t.act != Act.FILL && t.act != Act.BRIDGE || level.getBlockState(t.at).canBeReplaced()) return;
        beds.clear();
        for (Cell cell : cells()) {
            if (n == 0) return;
            if (Math.abs(cell.x - t.at.getX()) > 2 || Math.abs(cell.z - t.at.getZ()) > 2 || !(look(level, cell) instanceof Todo m) || m.act != t.act || material(level, m) != laying.getItem() || supply.held(s -> s.is(laying.getItem())) == 0 || !level.mayInteract(c.hands(), m.at)) continue;
            n--;
            c.toss(m.at, laying, false);
            put(level, m);
            c.spend(CoglingsConfig.ACTION_COST.get());
        }
    }

    private boolean isClosed(BlockPos p) { return closed.containsKey(net.minecraft.world.level.ChunkPos.asLong(p)); }

    /** Someone else's land. Claims go by chunks, so after a few times it leaves the whole chunk alone. */
    private CoglingStatus refused(Todo t, ServerLevel level) {
        long chunk = net.minecraft.world.level.ChunkPos.asLong(t.at);
        if (refusals.merge(chunk, 1, Integer::sum) >= REFUSED) {
            refusals.remove(chunk);
            closed.put(chunk, level.getGameTime() + NOT_OURS);
        }
        return give(t, level);
    }

    /** Not this one, for the time being. */
    private CoglingStatus give(Todo t, ServerLevel level) {
        shunned.put(t.at, level.getGameTime() + SHUN);
        todo = null;
        laying = ItemStack.EMPTY;
        return CoglingStatus.WORKING;
    }

    /** As if its owner had done it, so land claims have their say. */
    private void put(ServerLevel level, Todo t) {
        BlockPos p = t.at;
        BlockState was = level.getBlockState(p);
        boolean takes = t.act == Act.DIG || t.act == Act.PAVE;
        if (takes ? !isGroundOr(was, t.act) : !was.canBeReplaced()) return; // somebody was faster
        Item item = laying.getItem();
        if (t.act != Act.DIG && supply.held(s -> s.is(item)) == 0) return;
        if (t.act != Act.DIG && t.act != Act.LAMP && t.act != Act.POST && t.act != Act.STAIR && !clear(level, p.above())) {
            give(t, level);
            return;
        }
        if (takes) {
            List<ItemStack> drops = new ArrayList<>();
            BlockHelper.destroyBlockAs(level, p, c.hands(), new ItemStack(Items.IRON_PICKAXE), 1, drops::add);
            if (level.getBlockState(p) == was) { // a protection mod said no
                refused(t, level);
                return;
            }
            if (t.act != Act.DIG) supply.use(s -> s.is(item), 1);
            for (ItemStack d : drops) {
                ItemStack over = c.pickUp(d);
                if (!over.isEmpty()) c.spawnAtLocation(over);
            }
            if (t.act == Act.DIG) {
                c.service().add(Job.ROUTE, 1);
                c.award("job/paver");
                return;
            }
        }
        BlockState whole = Weathering.of(c, p, Block.byItem(item).defaultBlockState());
        if (t.act == Act.STAIR) {
            Direction up = null;
            for (Cell cell : cells()) if (cell.x == p.getX() && cell.z == p.getZ()) up = rises(level, (int) Math.round(cell.k), bed(level, (int) Math.round(cell.k)));
            if (up == null || !(Cuts.stairs(c, level, item) instanceof net.minecraft.world.item.BlockItem stair)) return;
            whole = Weathering.of(c, p, stair.getBlock().defaultBlockState().setValue(StairBlock.FACING, up));
            c.award("step/chisel");
        } else if (Crane.isOn(c) && t.act == Act.BRIDGE) c.award("step/crane");
        BlockState state = Block.updateFromNeighbourShapes(whole, level, p);
        BlockSnapshot before = BlockSnapshot.create(level.dimension(), level, p);
        if (!state.canSurvive(level, p) || !level.setBlock(p, state, Block.UPDATE_ALL)) {
            give(t, level);
            return;
        }
        if (EventHooks.onBlockPlace(c.hands(), before, Direction.UP)) {
            level.restoringBlockSnapshots = true;
            before.restore(Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE | Block.UPDATE_SUPPRESS_DROPS);
            level.restoringBlockSnapshots = false;
            if (takes) c.pickUp(new ItemStack(item));
            refused(t, level);
            return;
        }
        if (!takes) supply.use(s -> s.is(item), 1);
        if (bridged && t.act != Act.BRIDGE) for (WorkPoint w : all) shunned.remove(w.pos()); // what was out of reach over there may not be any more
        bridged = t.act == Act.BRIDGE;
        SoundType sound = state.getSoundType(level, p, c);
        level.playSound(null, p, sound.getPlaceSound(), SoundSource.BLOCKS, (sound.getVolume() + 1F) / 2F, sound.getPitch() * 0.8F);
        c.service().add(Job.ROUTE, 1);
        c.award("job/paver");
    }

    private boolean isGroundOr(BlockState s, Act act) { return act == Act.DIG ? s.is(GROUND) : isGround(s); }

    /** Grass, flowers and snow make way. */
    private boolean clear(ServerLevel level, BlockPos p) {
        BlockState s = level.getBlockState(p);
        if (s.isAir() || !s.getFluidState().isEmpty() || isSolid(level, p)) return true;
        if (!s.canBeReplaced() && !s.is(BlockTags.FLOWERS) && !s.is(BlockTags.SAPLINGS) && !(s.getBlock() instanceof net.minecraft.world.level.block.MushroomBlock)) return true; // rails, carpets and torches stay
        BlockHelper.destroyBlockAs(level, p, c.hands(), ItemStack.EMPTY, 1, d -> {
            ItemStack over = c.pickUp(d);
            if (!over.isEmpty()) c.spawnAtLocation(over);
        });
        return level.getBlockState(p).isAir();
    }

    // ------------------------------------------------------------------------------------------------ long ways

    /** Along the road, a few steps at a time: that way is known, however long it is. */
    private CoglingStatus toward(ServerLevel level, double goal) {
        double here = track.nearest(c.position()), d = goal - here;
        if (track.isRound() && Math.abs(d) > track.length() / 2) d -= Math.signum(d) * track.length();
        if (hop == null || hop.distToCenterSqr(c.position()) < 3 * 3) {
            if (Math.abs(d) < 1.5 && hop == null && track.at(here).distanceTo(c.position()) < 4) { // as near as the road gets
                hopFails = 0;
                wait = WAIT;
                c.setAt(Component.translatable("create_coglings.goggles.world_ends"));
                return CoglingStatus.STANDBY;
            }
            hop = spot(track.at(track.wrap(here + Math.signum(d) * Math.min(HOP + 4 * hopFails, Math.abs(d)))));
        }
        if (!ticking(hop)) { // the world ends here for now
            c.travel().stop();
            hop = null;
            wait = WAIT;
            c.setAt(Component.translatable("create_coglings.goggles.world_ends"));
            return CoglingStatus.STANDBY;
        }
        switch (c.travel().near(hop, 2)) {
            case ARRIVED -> {
                hop = null;
                hopFails = 0;
            }
            case FAILED -> {
                hop = null;
                if (++hopFails > 4) {
                    hopFails = 0;
                    wait = WAIT;
                    c.setAt(Component.translatable("create_coglings.goggles.way_blocked"));
                    return CoglingStatus.STUCK;
                }
            }
            case MOVING -> { }
        }
        return CoglingStatus.WALKING;
    }

    private BlockPos spot(Vec3 at) {
        BlockPos p = BlockPos.containing(at.x, at.y + 0.2, at.z);
        for (int dy : new int[] {0, 1, -1, 2, -2}) if (c.canBeIn(p.above(dy))) return p.above(dy);
        return p;
    }

    /** Back to where it was last wound, while it still has the spring for that. Near a dock it finds its way there by itself. */
    @Nullable
    private CoglingStatus homeward() {
        if (dock < 0) {
            if (c.tension() < c.maxTension() / 8 && c.tickCount % 20 == 0) c.setAt(Component.translatable("create_coglings.goggles.needs_dock"));
            return null;
        }
        double d = Math.abs(dock - track.nearest(c.position()));
        if (track.isRound()) d = Math.min(d, track.length() - d);
        if (homeward && (d < FAR || c.tension() > 0.8 * c.maxTension())) homeward = false;
        if (!homeward && d >= FAR && c.tickCount % 20 == 0) homeward = c.tension() < 1.3 * d / PACE * CoglingsConfig.WALK_COST.get() + 0.05 * c.maxTension();
        if (!homeward) return null;
        if (todo != null) todo = null;
        c.setAt(Component.translatable("create_coglings.goggles.to_dock"));
        return toward((ServerLevel) c.level(), dock);
    }
}
