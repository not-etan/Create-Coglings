package net.coglings.entity.job;

import com.simibubi.create.content.kinetics.saw.TreeCutter;
import com.simibubi.create.foundation.utility.BlockHelper;
import java.util.ArrayList;
import java.util.List;
import javax.annotation.Nullable;
import net.coglings.CoglingsConfig;
import net.coglings.Specialty;
import net.coglings.Talent;
import net.coglings.card.Job;
import net.coglings.card.WorkPoint;
import net.coglings.entity.Cogling;
import net.coglings.entity.CoglingStatus;
import net.coglings.entity.ItemPort;
import net.coglings.mixin.optional.TreeAccess;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;

/**
 * The part of the Harvest job that is about trees. It needs an axe, which wears with every log.
 * A tree is what Create's Mechanical Saw takes for one, and only one that grew by itself: it stands on soil, and it has leaves that would wither without it. Nobody's log cabin is felled.
 * Where a tree stood, a sapling of its kind goes back: one of those that fell out of it, or one from where the wood is brought. What doesn't fit into its arms lies at the foot of the tree until it is back.
 */
final class Forester {
    private static final int MOST_STUMPS = 32, FIRST = 30, PER_LOG = 3, LONGEST = 140, BLOW_EVERY = 9, TOWED = 256;
    private final HarvestJob job;
    private final Cogling c;

    /** Where a sapling is still missing, and which. */
    private record Stump(BlockPos pos, Item sapling) {}
    private final List<Stump> bare = new ArrayList<>();
    @Nullable private Stump planting;
    /** Where the rest of a tree lies. */
    @Nullable private BlockPos pile;
    private int blows, looked, felling, axeLook;
    /** Its axe broke at work: it looks for another where the wood goes. One that never had an axe is left to its crops. */
    private boolean broke, asked;

    Forester(HarvestJob job) {
        this.job = job;
        c = job.who();
    }

    /** Behind it on a chain: all that fell from a tree, and for that it walks slowly. */
    private boolean drags;
    boolean drags() { return drags; }
    int loadLimit() { return drags ? TOWED : 0; }

    private void drag(boolean b) {
        if (drags == b) return;
        drags = b;
        c.refit();
    }

    /** Whether there is still something behind it. */
    void letGo() { if (drags && !c.isCarrying()) drag(false); }

    void interrupt() {
        planting = null;
        blows = 0;
    }

    void save(CompoundTag t) {
        if (broke) t.putBoolean("Broke", true);
        if (drags) t.putBoolean("Drags", true);
        if (pile != null) t.putLong("Pile", pile.asLong());
        if (bare.isEmpty()) return;
        ListTag l = new ListTag();
        for (Stump s : bare) {
            CompoundTag x = new CompoundTag();
            x.putLong("Pos", s.pos.asLong());
            x.putString("Sapling", BuiltInRegistries.ITEM.getKey(s.sapling).toString());
            l.add(x);
        }
        t.put("Bare", l);
    }

    void load(CompoundTag t) {
        broke = t.getBoolean("Broke");
        drags = t.getBoolean("Drags");
        pile = t.contains("Pile") ? BlockPos.of(t.getLong("Pile")) : null;
        bare.clear();
        for (Tag x : t.getList("Bare", Tag.TAG_COMPOUND)) if (x instanceof CompoundTag s && bare.size() < MOST_STUMPS) {
            Item sapling = ResourceLocation.tryParse(s.getString("Sapling")) instanceof ResourceLocation id ? BuiltInRegistries.ITEM.get(id) : Items.AIR;
            if (sapling != Items.AIR) bare.add(new Stump(BlockPos.of(s.getLong("Pos")), sapling));
        }
    }

    private boolean hasAxe() {
        boolean has = c.tool().is(ItemTags.AXES);
        if (has && (asked || broke)) {
            if (asked) c.setAt(Component.empty()); // it has one now: no more asking
            asked = broke = false;
        }
        return has;
    }

    boolean wantsAxe() { return broke && !hasAxe(); }

    /** Like an angler and its rod: a new axe or pickaxe out of its own arms, or from where the harvest goes. Null when there is none, and then the crops are all it does. */
    @Nullable
    CoglingStatus fetch(net.minecraft.tags.TagKey<Item> kind) {
        for (int i = 0; i < c.load().getContainerSize(); i++) if (c.load().getItem(i).is(kind)) {
            c.setTool(c.load().removeItemNoUpdate(i));
            c.loadChanged();
            return CoglingStatus.WORKING;
        }
        if (c.tickCount - axeLook < 40 && axeAt == null) return null;
        axeLook = c.tickCount;
        axeAt = null;
        for (WorkPoint p : job.stores()) if (job.mayUse(p.pos()) && c.port(p) instanceof ItemPort port) for (int i = 0; i < port.slots(); i++) if (port.peek(i, 1).is(kind)) {
            axeAt = p;
            switch (job.goTo(p)) {
                case MOVING -> { return CoglingStatus.WALKING; }
                case FAILED -> { axeAt = null; return CoglingStatus.UNREACHABLE; }
                case ARRIVED -> { }
            }
            ItemStack got = port.take(i, 1);
            if (got.isEmpty()) continue;
            c.setTool(got);
            job.took(p, got);
            axeAt = null;
            return CoglingStatus.WORKING;
        }
        return null;
    }

    @Nullable private WorkPoint axeAt;

    /** A log that stands on soil, with no log below it. Cheap enough to ask of every block. */
    private static boolean standsOnSoil(Level level, BlockPos pos, BlockState state) {
        if (!TreeCutter.isLog(state)) return false;
        BlockState below = level.getBlockState(pos.below());
        return !TreeCutter.isLog(below) && (below.is(BlockTags.DIRT) || below.is(BlockTags.NYLIUM));
    }

    /** How many logs stand on this one, or -1 when it is no tree that grew by itself: a trunk is at most two logs thick, and where it ends there are leaves that would wither without it. */
    private static int logsAbove(Level level, BlockPos pos, BlockState state) {
        int west = 0, east = 0, north = 0, south = 0;
        for (BlockPos p : BlockPos.betweenClosed(pos.offset(-1, 0, -1), pos.offset(1, 0, 1))) if (TreeCutter.isLog(level.getBlockState(p))) {
            west = Math.min(west, p.getX() - pos.getX());
            east = Math.max(east, p.getX() - pos.getX());
            north = Math.min(north, p.getZ() - pos.getZ());
            south = Math.max(south, p.getZ() - pos.getZ());
        }
        if (east - west > 1 || south - north > 1) return -1; // a wall
        if (!((Object) TreeCutter.findTree(level, pos, state) instanceof TreeAccess tree)) return -1;
        List<BlockPos> logs = tree.coglings$logs();
        int top = pos.getY();
        for (BlockPos p : logs) top = Math.max(top, p.getY());
        for (BlockPos p : logs) if (p.getY() == top && hasLeaves(level, p)) return logs.size();
        if (!logs.isEmpty() || east == west && south == north) return -1;
        // one foot of a thick trunk: for Create the tree stands until the last of them is cut, and so only this log goes
        BlockPos end = pos;
        while (end.getY() - pos.getY() < 48 && TreeCutter.isLog(level.getBlockState(end.above()))) end = end.above();
        return hasLeaves(level, end) || !end.equals(pos) && hasLeaves(level, end.below()) ? 0 : -1;
    }

    private static final Direction[] AROUND = {Direction.UP, Direction.NORTH, Direction.EAST, Direction.SOUTH, Direction.WEST};

    private static boolean hasLeaves(Level level, BlockPos log) {
        for (Direction d : AROUND) {
            BlockState leaf = level.getBlockState(log.relative(d));
            if (leaf.getBlock() instanceof LeavesBlock ? !leaf.getValue(LeavesBlock.PERSISTENT) : leaf.is(BlockTags.WART_BLOCKS) || leaf.is(Blocks.SHROOMLIGHT)) return true;
        }
        return false;
    }

    /** Whether this is the foot of a tree that it would fell now. Asked of what has been chosen, not of every block. */
    boolean isFoot(Level level, BlockPos pos, BlockState state) {
        return hasAxe() && standsOnSoil(level, pos, state) && logsAbove(level, pos, state) >= 0;
    }

    /** The same while looking around. Without an axe it says so, as long as there would be something to fell. */
    boolean fells(Level level, BlockPos pos, BlockState state) {
        if (!standsOnSoil(level, pos, state)) return false;
        if (hasAxe()) return logsAbove(level, pos, state) >= 0;
        if (c.tickCount - looked > 100 && logsAbove(level, pos, state) >= 0) {
            looked = c.tickCount;
            asked = true;
            c.setAt(Component.translatable("create_coglings.goggles.needs_axe"));
        }
        return false;
    }

    /** Another foot of the trunk that it has just cut. */
    @Nullable
    BlockPos nextFoot(ServerLevel level, BlockPos pos) {
        for (BlockPos p : BlockPos.betweenClosed(pos.offset(-1, 0, -1), pos.offset(1, 0, 1))) if (isFoot(level, p, level.getBlockState(p)) && job.mayUse(p) && level.mayInteract(c.hands(), p)) return p.immutable();
        if (!c.knows(Talent.WHOLE_GROVE) || !drags || c.carried() > TOWED / 2) return null;
        for (BlockPos p : BlockPos.withinManhattan(pos, GROVE, 2, GROVE)) if (standsOnSoil(level, p, level.getBlockState(p)) && isIn(p) && isFoot(level, p, level.getBlockState(p)) && job.mayUse(p) && level.mayInteract(c.hands(), p) && !c.travel().isAvoided(p)) return p.immutable();
        return null;
    }

    private static final int GROVE = 8;

    /** One tick at the foot of the tree. True when that is the end of it. */
    boolean chop(ServerLevel level, BlockPos pos) {
        BlockState state = level.getBlockState(pos);
        if (blows == 0) felling = Math.max(0, logsAbove(level, pos, state)); // counted once for the tree, not with every tick
        int logs = felling;
        if (blows % BLOW_EVERY == 0) {
            c.face(pos);
            c.swing(pos);
            level.levelEvent(2001, pos, Block.getId(state)); // chips fly
        }
        int takes = isTimber(level, pos) ? LONGEST : Math.min(LONGEST, FIRST + PER_LOG * logs);
        if (c.knows(Talent.SHAKE_DOWN) && blows % BLOW_EVERY == 0) level.sendParticles(new net.minecraft.core.particles.BlockParticleOption(ParticleTypes.BLOCK, leaf(level, pos)), pos.getX() + 0.5, pos.getY() + 3, pos.getZ() + 0.5, 12, 1.2, 0.6, 1.2, 0);
        if (++blows < takes) return false;
        blows = 0;
        if (isFoot(level, pos, state)) fell(level, pos, state, logs); // somebody else may have been faster
        return true;
    }

    /** One who can take a trunk of four in one go stands in front of such a one. */
    private boolean isTimber(ServerLevel level, BlockPos pos) { return c.knows(Talent.TIMBER) && !feet(level, pos).isEmpty(); }

    /** The other feet of the same trunk. */
    private static List<BlockPos> feet(ServerLevel level, BlockPos pos) {
        List<BlockPos> l = new ArrayList<>();
        for (BlockPos p : BlockPos.betweenClosed(pos.offset(-1, 0, -1), pos.offset(1, 0, 1))) if (!p.equals(pos) && level.getBlockState(p).is(level.getBlockState(pos).getBlock()) && standsOnSoil(level, p, level.getBlockState(p))) l.add(p.immutable());
        return l;
    }

    private void fell(ServerLevel level, BlockPos pos, BlockState state, int logs) {
        ItemStack axe = c.tool(), swung = axe.copy(); // Create wears a tool on the leaves as well. Here only the wood counts
        List<ItemStack> fallen = new ArrayList<>();
        List<BlockPos> feet = isTimber(level, pos) ? feet(level, pos) : List.of();
        BlockHelper.destroyBlockAs(level, pos, c.hands(), swung, 1F, fallen::add);
        if (level.getBlockState(pos) == state) { // a protection mod said no
            c.travel().avoid(pos);
            return;
        }
        for (BlockPos p : feet) BlockHelper.destroyBlockAs(level, p, c.hands(), swung, 1F, fallen::add);
        TreeCutter.findTree(level, pos, state).destroyBlocks(level, swung, c.hands(), (p, drop) -> fallen.add(drop));
        if (!feet.isEmpty()) logs = Math.max(0, fallen.stream().filter(s -> s.is(ItemTags.LOGS)).mapToInt(ItemStack::getCount).sum() - 1); // counted from one foot there are none
        axe.hurtAndBreak(logs + 1, c, EquipmentSlot.MAINHAND);
        broke = c.tool().isEmpty();
        c.act(pos);
        c.spend(CoglingsConfig.ACTION_COST.get() * logs / 4.0);
        c.service().add(Job.HARVEST, 1);
        c.award("forester");
        if (c.knows(Talent.SHAKE_DOWN)) for (ItemStack s : List.copyOf(fallen)) if (!s.isEmpty() && (!(s.getItem() instanceof net.minecraft.world.item.BlockItem) || isSapling(s))) fallen.add(s.copy()); // it has shaken the tree before
        sapling(level, pos, state, fallen);
        for (BlockPos p : feet) if (level.getBlockState(p).isAir()) sapling(level, p, state, fallen);
        if (c.knows(Talent.NURSERY)) nursery(level, pos, state, fallen);
        fallen.sort(java.util.Comparator.comparing(s -> !s.is(ItemTags.LOGS))); // its arms hold four kinds
        boolean over = false;
        if (c.is(Specialty.LOG_TONGS) && job.brings() && c.carried() + fallen.stream().mapToInt(ItemStack::getCount).sum() > c.loadLimit()) drag(true);
        for (ItemStack drop : fallen) {
            if (drop.isEmpty()) continue;
            over |= job.brings() && c.roomFor(drop) < drop.getCount();
            job.store(level, pos, drop);
        }
        if (over) pile = pos.immutable();
    }

    // ------------------------------------------------------------------------------------------------ saplings

    private static boolean isSapling(ItemStack s) { return !s.isEmpty() && Block.byItem(s.getItem()).defaultBlockState().is(BlockTags.SAPLINGS); }

    /** The sapling that goes with this wood, by its name: oak_log and oak_sapling. Null for wood that is named some other way. */
    @Nullable
    private static Item saplingOf(BlockState log) {
        ResourceLocation id = BuiltInRegistries.BLOCK.getKey(log.getBlock());
        String kind = id.getPath().replace("stripped_", "");
        for (String end : new String[] {"_log", "_wood"}) if (kind.endsWith(end)) {
            Item sapling = BuiltInRegistries.ITEM.get(ResourceLocation.fromNamespaceAndPath(id.getNamespace(), kind.substring(0, kind.length() - end.length()) + "_sapling"));
            if (isSapling(new ItemStack(sapling))) return sapling;
        }
        return null;
    }

    private static boolean canGrow(Level level, BlockPos pos, Item sapling) {
        return level.getBlockState(pos).canBeReplaced() && level.getFluidState(pos).isEmpty() && Block.byItem(sapling).defaultBlockState().canSurvive(level, pos);
    }

    /** Puts one back right away, out of what fell from the tree or what it has with it. Otherwise it makes a note of the place. */
    private void sapling(ServerLevel level, BlockPos pos, BlockState log, List<ItemStack> fallen) {
        Item kind = saplingOf(log);
        ItemStack found = null;
        for (ItemStack s : fallen) if (found == null && (kind == null ? isSapling(s) : s.is(kind))) found = s;
        if (found == null && kind != null) for (ItemStack s : c.load().getItems()) if (found == null && s.is(kind)) found = s;
        if (found == null) {
            if (kind != null && bare.size() < MOST_STUMPS && canGrow(level, pos, kind)) bare.add(new Stump(pos.immutable(), kind));
            return;
        }
        if (!canGrow(level, pos, found.getItem())) return;
        level.setBlockAndUpdate(pos, Block.byItem(found.getItem()).defaultBlockState());
        found.shrink(1);
        c.loadChanged();
    }

    private static final int NURSERY = 5;

    /** NURSERY: if a sapling is left over, it gets a place of its own near by, as long as there is one within the area. */
    private void nursery(ServerLevel level, BlockPos at, BlockState log, List<ItemStack> fallen) {
        Item kind = saplingOf(log);
        for (ItemStack s : fallen) if (!s.isEmpty() && (kind == null ? isSapling(s) : s.is(kind)) && !s.is(Seeder.IN_FOURS)) for (BlockPos p : BlockPos.withinManhattan(at, NURSERY, 2, NURSERY)) {
            if (p.distManhattan(at) < 4 || !level.getBlockState(p.below()).is(BlockTags.DIRT) || !canGrow(level, p, s.getItem()) || !isIn(p) || !job.mayUse(p) || !level.mayInteract(c.hands(), p) || !Seeder.hasRoom(level, p)) continue;
            if (!Rounds.put(c, level, p.immutable(), Block.byItem(s.getItem()).defaultBlockState())) continue;
            c.toss(p.immutable(), s.copyWithCount(1), false);
            s.shrink(1);
            return;
        }
    }

    private boolean isIn(BlockPos p) { return job.areas.stream().anyMatch(a -> a.box(1, 3).contains(p.getCenter())); }

    private static BlockState leaf(Level level, BlockPos pos) {
        for (BlockPos p : BlockPos.withinManhattan(pos.above(4), 2, 3, 2)) if (level.getBlockState(p).getBlock() instanceof LeavesBlock) return level.getBlockState(p);
        return Blocks.OAK_LEAVES.defaultBlockState();
    }

    boolean isPlanting() { return planting != null; }

    /** With nothing else to do: is there a bare place, and a sapling for it? */
    boolean replant(ServerLevel level) {
        bare.removeIf(s -> level.isLoaded(s.pos) && !canGrow(level, s.pos, s.sapling));
        for (Stump s : bare) if (job.mayUse(s.pos) && (c.load().countItem(s.sapling) > 0 || nursery(s.sapling) != null)) {
            planting = s;
            return true;
        }
        return false;
    }

    /** Where its wood goes it also finds the saplings that went there with it. */
    @Nullable
    private WorkPoint nursery(Item sapling) {
        for (WorkPoint p : job.stores()) if (job.mayUse(p.pos()) && c.port(p) instanceof ItemPort port && slotOf(port, sapling) >= 0) return p;
        return null;
    }

    private static int slotOf(ItemPort port, Item what) {
        for (int i = 0; i < port.slots(); i++) if (port.peek(i, 1).is(what)) return i;
        return -1;
    }

    CoglingStatus plant(ServerLevel level) {
        Stump s = planting;
        if (!canGrow(level, s.pos, s.sapling) || !level.mayInteract(c.hands(), s.pos)) {
            bare.remove(s);
            planting = null;
            return CoglingStatus.WORKING;
        }
        if (c.load().countItem(s.sapling) == 0) {
            WorkPoint p = nursery(s.sapling);
            if (p == null) {
                planting = null;
                return CoglingStatus.NOTHING;
            }
            switch (job.goTo(p)) {
                case MOVING -> { return CoglingStatus.WALKING; }
                case FAILED -> { planting = null; return CoglingStatus.UNREACHABLE; }
                case ARRIVED -> { }
            }
            ItemPort port = c.port(p);
            int slot = port == null ? -1 : slotOf(port, s.sapling);
            if (slot < 0) return CoglingStatus.WORKING;
            ItemStack got = port.take(slot, 1), over = c.pickUp(got);
            if (!over.isEmpty()) c.spawnAtLocation(over);
            job.took(p, got);
            return CoglingStatus.WORKING;
        }
        switch (c.travel().to(s.pos)) {
            case MOVING -> { return CoglingStatus.WALKING; }
            case FAILED -> { planting = null; return CoglingStatus.UNREACHABLE; }
            case ARRIVED -> { }
        }
        c.load().removeItemType(s.sapling, 1);
        c.loadChanged();
        level.setBlockAndUpdate(s.pos, Block.byItem(s.sapling).defaultBlockState());
        c.act(s.pos);
        bare.remove(s);
        planting = null;
        return CoglingStatus.WORKING;
    }

    // ------------------------------------------------------------------------------------------------ what was too much to carry

    boolean hasPile() { return pile != null; }

    /** Back to where the rest lies, for another load. Null when there is nothing left to get. */
    @Nullable
    CoglingStatus gather(ServerLevel level) {
        List<ItemEntity> lying = !job.brings() || !job.mayUse(pile) ? List.of() : level.getEntitiesOfClass(ItemEntity.class, new AABB(pile).inflate(2.5, 1.5, 2.5), e -> e.isAlive() && !e.getItem().isEmpty() && !e.hasPickUpDelay()); // what somebody has just thrown down is theirs for the moment
        if (lying.isEmpty() || c.isFull()) {
            if (lying.isEmpty()) pile = null;
            return null;
        }
        switch (c.travel().to(pile)) {
            case MOVING -> { return CoglingStatus.WALKING; }
            case FAILED -> { pile = null; return null; }
            case ARRIVED -> { }
        }
        boolean any = false;
        for (ItemEntity e : lying) {
            ItemStack all = e.getItem(), left = c.pickUp(all.copy());
            any |= left.getCount() < all.getCount();
            if (left.isEmpty()) e.discard();
            else e.setItem(left);
        }
        if (!any) {
            pile = null;
            return null;
        }
        c.act(pile);
        return CoglingStatus.WORKING;
    }
}
