package net.coglings.entity.job;

import it.unimi.dsi.fastutil.objects.Object2IntMap;
import it.unimi.dsi.fastutil.objects.Object2IntOpenHashMap;
import javax.annotation.Nullable;
import net.coglings.Coglings;
import net.coglings.Specialty;
import net.coglings.Talent;
import net.coglings.card.Job;
import net.coglings.card.Trade;
import net.coglings.entity.Cogling;
import net.coglings.entity.CoglingStatus;
import net.coglings.machine.Touch;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.BoneMealItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.BonemealableBlock;
import net.minecraft.world.level.block.CocoaBlock;
import net.minecraft.world.level.block.ComposterBlock;
import net.minecraft.world.level.block.CropBlock;
import net.minecraft.world.level.block.StemBlock;
import net.minecraft.world.level.block.SweetBerryBushBlock;
import net.minecraft.world.level.block.state.BlockState;

/**
 * The Compost Drum: spare seeds never get into its arms. They are ground up on the spot, as in a Composter, and the bone meal goes to what still grows near.
 * So it brings home a whole armful of harvest instead of one that is mostly seeds.
 */
final class Drum {
    private static final TagKey<Item> GROUND_UP = TagKey.create(Registries.ITEM, Coglings.id("ground_up"));
    private static final int FULL = 8, LAYERS = 5, SACK = 4, REACH = 4, LOOK_EVERY = 20, KEEP = 4, PLENTY = 64, ARMFUL = 32;
    private final Cogling c;
    private final WorkJob job;
    private final Supply supply;
    /** What is being ground, in layers of a Composter, and the bone meal that has come of it. */
    private float mash;
    private int meals, look;
    @Nullable private BlockPos plant;
    /** Out of the chest, for the drum. */
    @Nullable private Item spare;
    private long again;

    Drum(Cogling c, WorkJob job, Supply supply) {
        this.c = c;
        this.job = job;
        this.supply = supply;
    }

    void interrupt() {
        plant = null;
        spare = null;
    }

    void spill() {
        if (meals > 0) Ground.hand(c, new ItemStack(Items.BONE_MEAL, meals));
        meals = 0;
    }

    void save(CompoundTag t) {
        if (mash > 0) t.putFloat("Mash", mash);
        if (meals > 0) t.putInt("Meals", meals);
    }

    void load(CompoundTag t) {
        mash = Math.clamp(t.getFloat("Mash"), 0, LAYERS);
        meals = Math.clamp(t.getInt("Meals"), 0, FULL);
    }

    /** What falls while it works. True if it is gone: then there is nothing to carry. */
    boolean takes(ItemStack drop) {
        if (!c.is(Specialty.COMPOST_DRUM) || meals >= FULL || !drop.is(GROUND_UP)) return false;
        if (net.minecraft.world.level.block.Block.byItem(drop.getItem()).defaultBlockState().is(BlockTags.SAPLINGS) && supply.held(s -> s.is(drop.getItem())) < KEEP) return false; // for the next tree
        return grind(drop);
    }

    boolean grind(ItemStack what) {
        float worth = ComposterBlock.getValue(what);
        if (worth <= 0) return false;
        mash += worth * what.getCount();
        while (mash >= LAYERS && meals < FULL) {
            mash -= LAYERS;
            meals++;
        }
        mash = Math.min(mash, LAYERS);
        c.level().playSound(null, c.blockPosition(), SoundEvents.COMPOSTER_FILL_SUCCESS, SoundSource.NEUTRAL, 0.4F, 1.2F);
        return true;
    }

    private boolean isGrowing(ServerLevel level, BlockPos p) {
        BlockState s = level.getBlockState(p);
        boolean mine = s.getBlock() instanceof CropBlock || s.getBlock() instanceof StemBlock || s.getBlock() instanceof CocoaBlock || s.getBlock() instanceof SweetBerryBushBlock || c.trade() != Trade.FARMER && s.is(BlockTags.SAPLINGS);
        return mine && s.getBlock() instanceof BonemealableBlock b && b.isValidBonemealTarget(level, p, s) && job.usable(p) && level.mayInteract(c.hands(), p);
    }

    @Nullable
    private BlockPos near(ServerLevel level, BlockPos at, int far, @Nullable BlockPos but) {
        BlockPos best = null;
        for (BlockPos p : BlockPos.betweenClosed(at.offset(-far, -1, -far), at.offset(far, 1, far))) if (!p.equals(but) && (best == null || p.distSqr(at) < best.distSqr(at)) && isIn(p) && isGrowing(level, p)) best = p.immutable();
        return best;
    }

    private boolean isIn(BlockPos p) {
        for (net.coglings.card.WorkCard.Area a : job.areas) if (a.box(1, 3).contains(p.getCenter())) return true;
        return false;
    }

    private static final int WARM_EVERY = 55, WARM_TRIES = 12;
    private static final float ROTS = 0.03F;

    /** WARM_HEAP: with something rotting in it the drum is warm, and what stands near grows faster. */
    void warm(ServerLevel level) {
        if (mash <= 0 || c.tickCount % WARM_EVERY != 0 || !c.is(Specialty.COMPOST_DRUM) || !c.knows(Talent.WARM_HEAP)) return;
        var r = c.getRandom();
        for (int i = 0; i < WARM_TRIES; i++) {
            BlockPos p = c.blockPosition().offset(r.nextInt(2 * REACH + 1) - REACH, r.nextInt(3) - 1, r.nextInt(2 * REACH + 1) - REACH);
            if (!Tended.nudge(level, p)) continue;
            mash = Math.max(0, mash - ROTS);
            level.sendParticles(ParticleTypes.CAMPFIRE_COSY_SMOKE, c.getX(), c.getY() + 0.7, c.getZ(), 0, 0, 0.03, 0, 1);
            return;
        }
    }

    /** With bone meal in the drum, the next plant that could do with it. Null when there is none. */
    @Nullable
    CoglingStatus feed(ServerLevel level) {
        if (!c.is(Specialty.COMPOST_DRUM) || meals == 0) return null;
        if (plant == null) {
            if (look-- > 0) return null;
            look = LOOK_EVERY;
            plant = near(level, c.blockPosition(), REACH, null);
            if (plant == null) {
                if (meals >= SACK && c.knows(Talent.BONE_BAG) && (!(job instanceof HarvestJob) || !job.deposits.isEmpty()) && c.roomFor(new ItemStack(Items.BONE_MEAL)) >= meals) { // nobody here needs it: it goes home with the harvest
                    c.pickUp(new ItemStack(Items.BONE_MEAL, meals));
                    meals = 0;
                }
                return null;
            }
        }
        if (!isGrowing(level, plant)) {
            plant = null;
            look = 0;
            return null;
        }
        switch (c.travel().near(plant, 2.5)) {
            case MOVING -> { return CoglingStatus.WALKING; }
            case FAILED -> { plant = null; return null; }
            case ARRIVED -> { }
        }
        c.travel().stop();
        BlockPos at = plant;
        plant = null;
        look = 0;
        boolean did = give(level, at);
        if (did && c.knows(Talent.GREEN_THUMB)) for (int i = 0; i < 2; i++) if (near(level, at, 1, at) instanceof BlockPos p) give(level, p);
        if (!did) return null;
        meals--;
        c.act(at);
        c.service().add(job.card.job(), 1);
        c.award("step/grower");
        return CoglingStatus.WORKING;
    }

    private boolean give(ServerLevel level, BlockPos p) {
        if (!Touch.allowed(level, p, Direction.UP, c.hands())) { // on someone else's land
            c.travel().avoid(p);
            return false;
        }
        if (!BoneMealItem.applyBonemeal(new ItemStack(Items.BONE_MEAL), level, p, c.hands())) return false;
        level.levelEvent(1505, p, 15);
        if (c.knows(Talent.WELL_FED)) Tended.fed(level, p);
        return true;
    }

    /** LEFTOVERS, with nothing else to do and empty arms: an armful of what there is too much of, as long as something grows here. Null when there is nothing to grind. */
    @Nullable
    CoglingStatus leftovers(ServerLevel level) {
        if (!c.is(Specialty.COMPOST_DRUM) || !c.knows(Talent.LEFTOVERS) || meals > 0) {
            spare = null;
            return null;
        }
        if (spare == null) {
            if (level.getGameTime() < again) return null;
            again = level.getGameTime() + 200;
            if (!c.knows(Talent.BONE_BAG) && near(level, c.blockPosition(), 2 * REACH, null) == null) return null;
            Object2IntMap<Item> all = new Object2IntOpenHashMap<>();
            supply.count(all);
            for (Object2IntMap.Entry<Item> e : all.object2IntEntrySet()) if (e.getIntValue() >= PLENTY + ARMFUL && ComposterBlock.getValue(e.getKey().getDefaultInstance()) > 0) spare = e.getKey();
            if (spare == null) return null;
        }
        Item what = spare;
        CoglingStatus s = supply.fetch(x -> x.is(what), ARMFUL);
        if (s != null) {
            if (s == CoglingStatus.STUCK || s == CoglingStatus.UNREACHABLE) spare = null;
            return spare == null ? null : s;
        }
        grind(new ItemStack(what, supply.held(x -> x.is(what))));
        supply.use(x -> x.is(what), Integer.MAX_VALUE);
        spare = null;
        again = 0;
        return CoglingStatus.WORKING;
    }

    boolean isBusy() { return spare != null; }
}
