package net.coglings.entity.job;

import java.util.List;
import java.util.function.Predicate;
import javax.annotation.Nullable;
import net.coglings.Coglings;
import net.coglings.Specialty;
import net.coglings.CoglingsConfig;
import net.coglings.card.PointMode;
import net.coglings.card.WorkCard;
import net.coglings.card.WorkPoint;
import net.coglings.entity.Cogling;
import net.coglings.entity.CoglingStatus;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.LightLayer;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.SeaPickleBlock;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.neoforged.neoforge.common.util.BlockSnapshot;
import net.neoforged.neoforge.event.EventHooks;

/**
 * The lamplighter in a mechanic: with torches in one of its marked inventories, it puts one wherever the floor of its area is dark enough for monsters.
 * A torch lights fourteen blocks around, so the next dark spot is that far away: the spacing comes by itself. No torches in the inventories, no lamplighter.
 * One that swims does the same on the sea floor, with lights that burn under water.
 */
final class Lamps {
    /** What it lights a place with. Each must be a block that stands on a floor. */
    static final TagKey<Item> LIGHTS = TagKey.create(Registries.ITEM, Coglings.id("lamplighter_lights")), SEA_LIGHTS = TagKey.create(Registries.ITEM, Coglings.id("lamplighter_sea_lights"));
    private static final Predicate<ItemStack> DRY = s -> s.is(LIGHTS), WET = s -> s.is(SEA_LIGHTS), ANY = DRY.or(WET);
    static final Predicate<ItemStack> TORCHES = DRY;
    static final int DOWN = 3, UP = 5;
    private static final int CELLS_PER_TICK = 48, ARMFUL = 8, ASK_AGAIN = 600, PAUSE = 10;
    private final Cogling c;
    private final WorkJob job;
    private final WorkCard card;
    private final List<WorkPoint> work;
    private final Supply supply;
    @Nullable private BlockPos spot;
    private int cursor, pause;
    private long noneUntil;
    /** What it has nothing for: places in the air, and under water. */
    private boolean noDry = true, noWet = true;
    private boolean wet, clean, swept;

    private final Caves caves;
    private final Lanterns lanterns;

    Lamps(Cogling c, WorkJob job, WorkCard card) {
        this.c = c;
        this.job = job;
        this.card = card;
        work = card.points(PointMode.WORK);
        supply = new Supply(c, job, card.points(PointMode.TAKE));
        caves = new Caves(c, job, work, card.radius(), supply);
        lanterns = new Lanterns(c, job, work, card.radius(), supply);
    }

    /** A light that it is taking somewhere. */
    boolean needs(ItemStack s) { return (spot != null || c.is(Specialty.TORCH_QUIVER) && caves.isSearching()) && ANY.test(s) || lanterns.needs(s); }

    /** Every tick, whatever else it does. */
    void observe(ServerLevel level) { if (c.is(Specialty.LANTERN_HOOK) && !work.isEmpty()) lanterns.watch(level); }

    void interrupt() {
        spot = null;
        supply.forget();
        caves.interrupt();
        lanterns.interrupt();
    }

    /** Null when there is nothing to light, or nothing to light it with. */
    @Nullable
    CoglingStatus tick(ServerLevel level) {
        if (!CoglingsConfig.LAMPS.get() || work.isEmpty()) return null;
        boolean cave = c.is(Specialty.TORCH_QUIVER), street = c.is(Specialty.LANTERN_HOOK);
        CoglingStatus first = cave ? caves.beware(level) : null;
        if (first == null && cave) first = caves.cover(level);
        if (first == null && street) first = lanterns.isBusy() ? build(level) : lanterns.candles(level);
        if (first != null) return first;
        if (street && !lanterns.isReady()) return null;
        if (pause > 0) {
            pause--;
            return cave && caves.isSearching() ? CoglingStatus.NOTHING : null;
        }
        long now = level.getGameTime();
        if (spot == null) {
            if (now >= noneUntil) { // looking through the inventories takes a while, and whoever wants a lamplighter puts torches in once
                noneUntil = now + ASK_AGAIN;
                noDry = supply.held(DRY) == 0 && !supply.any(DRY) && !(cave && caves.canMake()) && !(street && lanterns.hasAny());
                if (noDry) Wishes.tell(c, net.minecraft.world.item.Items.TORCH, 2 * ARMFUL);
                noWet = !c.swims() || supply.held(WET) == 0 && !supply.any(WET);
            }
            if (noDry && noWet) return null;
            spot = cave ? caves.search(level, p -> isDark(level, p) && level.getFluidState(p).isEmpty()) : search(level);
            if (spot != null && cave) {
                wet = false;
                swept = false;
            }
            if (spot == null) {
                if (street && swept && supply.held(lanterns::isMine) > 0) return supply.giveBack(lanterns::isMine);
                if (swept && supply.held(ANY) > 0) return supply.giveBack(ANY); // all of it is lit: the rest of the armful goes back
                return cave && caves.isSearching() ? CoglingStatus.NOTHING : null; // it waits out there until it knows where to go on
            }
        }
        if (!isDark(level, spot)) {
            spot = null;
            return CoglingStatus.WORKING;
        }
        if (street && !wet && lanterns.hasAny()) {
            lanterns.plan(level, spot);
            if (!lanterns.isBusy()) c.travel().avoid(spot);
            spot = null;
            return CoglingStatus.WORKING;
        }
        if (cave && !wet && supply.held(DRY) == 0 && !supply.any(DRY) && caves.canMake()) {
            CoglingStatus made = caves.make(level);
            if (made != null) {
                if (made == CoglingStatus.STUCK || made == CoglingStatus.UNREACHABLE) spot = null;
                return made;
            }
        }
        CoglingStatus s = supply.fetch(wet ? WET : DRY, x -> true, 1, cave ? Caves.ARMFUL : ARMFUL);
        if (s == CoglingStatus.STUCK || s == CoglingStatus.UNREACHABLE) {
            if (wet) noWet = true;
            else noDry = true;
            noneUntil = now + ASK_AGAIN;
            spot = null;
            return null;
        }
        if (s != null) return s;
        switch (c.travel().near(spot, CoglingsConfig.TOSS.get())) {
            case MOVING -> { return CoglingStatus.WALKING; }
            case FAILED -> { spot = null; return CoglingStatus.UNREACHABLE; }
            case ARRIVED -> { }
        }
        place(level, spot);
        if (cave) {
            caves.lit(level, spot);
            if (!level.canSeeSky(spot)) c.award("step/caves");
        }
        spot = null;
        pause = PAUSE;
        return CoglingStatus.WORKING;
    }

    private CoglingStatus build(ServerLevel level) {
        CoglingStatus s = lanterns.build(level);
        if (s != null) return s;
        pause = PAUSE;
        c.service().add(net.coglings.card.Job.MAINTAIN, 1);
        c.award("lamplighter");
        return CoglingStatus.WORKING;
    }

    /** A few cells of its area per tick, in turn, so a big area costs no more than a small one. */
    @Nullable
    private BlockPos search(ServerLevel level) {
        int r = card.radius(), side = 2 * r + 1, high = DOWN + UP + 1, perPoint = side * side * high, total = perPoint * work.size();
        BlockPos.MutableBlockPos p = new BlockPos.MutableBlockPos();
        for (int n = 0; n < CELLS_PER_TICK; n++) {
            if (cursor >= total) {
                cursor = 0;
                swept = clean; // once round without a dark spot
                clean = true;
            }
            int i = cursor % perPoint;
            BlockPos centre = work.get(cursor / perPoint).pos();
            cursor++;
            p.set(centre.getX() + i % side - r, centre.getY() - DOWN + i / (side * side), centre.getZ() + i / side % side - r);
            if (isDark(level, p)) {
                wet = !level.getFluidState(p).isEmpty();
                clean = swept = false;
                return p.immutable();
            }
        }
        return null;
    }

    /** Air over a floor that a zombie could turn up on, or water over one for the Drowned, with no light from any lamp. Daylight doesn't count: the night comes. */
    private boolean isDark(ServerLevel level, BlockPos p) {
        if (!level.isLoaded(p)) return false;
        BlockState here = level.getBlockState(p);
        boolean water = here.is(Blocks.WATER) && here.getFluidState().isSource();
        if (water ? noWet : noDry || !here.isAir()) return false;
        if (level.getBrightness(LightLayer.BLOCK, p) > 0) return false;
        if (lanterns.isByCandle(p)) return false;
        BlockPos under = p.below();
        BlockState floor = level.getBlockState(under);
        return floor.isFaceSturdy(level, under, Direction.UP) && floor.isValidSpawn(level, under, water ? EntityType.DROWNED : EntityType.ZOMBIE) && (c.is(Specialty.TORCH_QUIVER) ? job.ticking(p) : job.usable(p)) && !c.travel().isAvoided(p) && level.mayInteract(c.hands(), p);
    }

    /** As if a player had placed it, so land claims have their say. */
    private void place(ServerLevel level, BlockPos p) {
        ItemStack light = ItemStack.EMPTY;
        for (ItemStack s : c.load().getItems()) if (light.isEmpty() && (wet ? WET : DRY).test(s)) light = s;
        BlockState state = Block.byItem(light.getItem()).defaultBlockState();
        int n = 1;
        if (state.getBlock() instanceof SeaPickleBlock) state = state.setValue(SeaPickleBlock.PICKLES, n = Math.min(SeaPickleBlock.MAX_PICKLES, light.getCount())); // one alone is a poor lamp
        if (state.hasProperty(BlockStateProperties.WATERLOGGED)) state = state.setValue(BlockStateProperties.WATERLOGGED, wet);
        if (light.isEmpty() || state.isAir() || !state.canSurvive(level, p)) {
            c.travel().avoid(p);
            return;
        }
        BlockSnapshot before = BlockSnapshot.create(level.dimension(), level, p);
        level.setBlock(p, state, Block.UPDATE_ALL);
        if (EventHooks.onBlockPlace(c.hands(), before, Direction.UP)) {
            level.restoringBlockSnapshots = true;
            before.restore(Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE | Block.UPDATE_SUPPRESS_DROPS);
            level.restoringBlockSnapshots = false;
            c.travel().avoid(p);
            return;
        }
        c.toss(p, light.copyWithCount(1), false);
        Item kind = light.getItem();
        supply.use(s -> s.is(kind), n);
        SoundType sound = state.getSoundType(level, p, c);
        level.playSound(null, p, sound.getPlaceSound(), SoundSource.BLOCKS, (sound.getVolume() + 1F) / 2F, sound.getPitch() * 0.8F);
        c.service().add(net.coglings.card.Job.MAINTAIN, 1);
        c.award("lamplighter");
    }
}
