package net.coglings.entity.job;

import java.util.function.Predicate;
import javax.annotation.Nullable;
import net.coglings.CoglingsConfig;
import net.coglings.Specialty;
import net.coglings.Talent;
import net.coglings.card.Job;
import net.coglings.card.WorkCard;
import net.coglings.entity.Claims;
import net.coglings.entity.Cogling;
import net.coglings.entity.CoglingStatus;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.common.DataMapHooks;

/**
 * The polisher scrapes the patina off copper, one stage after the other like an axe does, and waxes it when it has honeycomb, so that it stays that way.
 * With some copper in the filter slot of its card it stops at the age of that. What is waxed already is somebody's choice, and stays as it is.
 */
final class Polish extends Rounds {
    private static final Predicate<ItemStack> WAX = s -> s.is(Items.HONEYCOMB);
    private static final int ARMFUL = 16, SCRUB = 24, RUB = 14, PAUSE = 4, NO_WAX = 600, CLOSE = 4, LONG = 8;
    private final Scaffold scaffold;
    private final Patina patina;
    @Nullable private BlockPos spot;
    /** What a Weatherer has made a shade older in this round. */
    private final it.unimi.dsi.fastutil.longs.LongOpenHashSet aged = new it.unimi.dsi.fastutil.longs.LongOpenHashSet();
    private int hands, pause;
    private long noWaxUntil, tooHigh;
    private boolean waxed, far, leftovers;

    Polish(Cogling c, WorkJob job, WorkCard card) {
        super(c, job, card, 6, 22);
        scaffold = new Scaffold(c, supply);
        patina = new Patina(c, supply, card.filter().getItem() instanceof BlockItem i && (DataMapHooks.getNextOxidizedStage(Patina.bare(i.getBlock())) != null || Patina.age(Patina.bare(i.getBlock())) > 0) ? Patina.age(Patina.bare(i.getBlock())) : -1);
    }

    /** Every tick, whatever else it does. */
    void observe() { Patina.weathers(c, card.points(net.coglings.card.PointMode.WORK), card.radius()); }

    @Nullable private Patina.Change next(ServerLevel level, BlockPos p) { return patina.next(level, p, level.getBlockState(p), this::hasWax); }

    @Override protected void again() { aged.clear(); }

    void interrupt() {
        if (spot != null) Claims.release(c.level(), spot, c.getUUID());
        spot = null;
        hands = 0;
        far = false;
        supply.forget();
        scaffold.interrupt();
    }

    private boolean hasWax(ServerLevel level) {
        if (supply.held(WAX) > 0) return true;
        if (level.getGameTime() < noWaxUntil) return false;
        if (supply.with(WAX) != null) return true;
        noWaxUntil = level.getGameTime() + NO_WAX;
        return false;
    }

    @Override protected boolean see(ServerLevel level, BlockPos p, BlockState s) { return !aged.contains(p.asLong()) && (!s.isAir() || c.knows(Talent.FILLS_GAPS)) && patina.next(level, p, s, this::hasWax) != null && Claims.isFree(level, p, c.getUUID()); }

    /** Null with nothing to do. */
    @Nullable
    CoglingStatus tick(ServerLevel level) {
        if (pause > 0) {
            pause--;
            return CoglingStatus.WORKING;
        }
        if (spot == null) {
            CoglingStatus full = leftovers && c.isFull() ? supply.giveBack(x -> true) : null;
            if (full != null) return full;
            BlockPos p = search(level);
            if (p != null && c.knows(Talent.DRIP)) while (job.usable(p.above()) && see(level, p.above(), level.getBlockState(p.above()))) p = p.above(); // it runs down from the top
            if (p != null && Claims.claim(level, p, c.getUUID())) spot = p;
            if (spot == null) {
                if (tooHigh > level.getGameTime()) c.setAt(net.minecraft.network.chat.Component.translatable("create_coglings.goggles.copper_too_high"));
                if (!swept) return null;
                if (scaffold.has()) {
                    leftovers = true;
                    return scaffold.strike(level);
                }
                CoglingStatus s = leftovers ? supply.giveBack(x -> true) : null;
                if (s == null) leftovers = false;
                return s;
            }
        }
        BlockState state = level.getBlockState(spot);
        Patina.Change change = next(level, spot);
        c.setAt((state.isAir() && change != null ? change.to() : state).getBlock().getName());
        if (change == null || !Claims.claim(level, spot, c.getUUID())) return done();
        if (scaffold.isRaising()) {
            CoglingStatus s = scaffold.raise(level);
            if (s != null) return s;
            if (scaffold.hasGivenUp()) return giveUp(level);
        }
        waxed = DataMapHooks.getBlockWaxed(state.getBlock()) == change.to().getBlock();
        if (change.takes() != null) {
            CoglingStatus s = supply.fetch(change.takes(), x -> x.is(Items.SCAFFOLDING) || change.takes().test(x), change.count(), ARMFUL);
            leftovers = true;
            if (s == CoglingStatus.STUCK || s == CoglingStatus.UNREACHABLE) {
                if (waxed) noWaxUntil = level.getGameTime() + NO_WAX;
                else c.travel().avoid(spot);
                return done();
            }
            if (s != null) return s;
        }
        switch (c.travel().near(spot, c.knows(Talent.LONG_BRUSH) ? LONG : far ? CoglingsConfig.TOSS.get() : CLOSE)) {
            case MOVING -> { return CoglingStatus.WALKING; }
            case FAILED -> {
                c.travel().forgive(spot);
                if (!far) { // from further off, then: it has a long arm, and a cloth on a stick
                    far = true;
                    return CoglingStatus.WALKING;
                }
                if (CoglingsConfig.SCAFFOLDS.get() && scaffold.begin(level, spot, q -> false)) return CoglingStatus.WORKING;
                return giveUp(level);
            }
            case ARRIVED -> { }
        }
        c.travel().stop();
        c.face(spot);
        if (hands++ % 7 == 0) c.swing(spot);
        if (hands < (waxed ? RUB : SCRUB)) return CoglingStatus.WORKING;
        hands = 0;
        ItemStack shown = ItemStack.EMPTY;
        if (change.takes() != null) for (ItemStack i : c.load().getItems()) if (shown.isEmpty() && change.takes().test(i)) shown = i.copyWithCount(1);
        java.util.List<BlockPos> more = patina.more(level, spot, state.getBlock(), this::hasWax);
        if (!put(c, level, spot, change.to())) {
            c.travel().avoid(spot); // a protection mod said no
            return done();
        }
        finish(level, spot, state, change);
        for (BlockPos q : more) {
            BlockState was = level.getBlockState(q);
            Patina.Change as = next(level, q);
            if (as == null || as.takes() != null && supply.held(as.takes()) < as.count() || !level.mayInteract(c.hands(), q) || !put(c, level, q, as.to())) continue;
            finish(level, q, was, as);
            c.spend(CoglingsConfig.ACTION_COST.get());
        }
        if (far || c.knows(Talent.LONG_BRUSH)) c.toss(spot, shown.isEmpty() ? new ItemStack(Items.BRUSH) : shown, false);
        else c.act(spot);
        c.service().add(Job.MAINTAIN, 1);
        c.award("job/polisher");
        pause = PAUSE;
        return !c.is(Specialty.PATINA_FLASK) && next(level, spot) != null ? CoglingStatus.WORKING : done(); // on with the same block until it is done
    }

    private void finish(ServerLevel level, BlockPos p, BlockState was, Patina.Change change) {
        if (change.takes() != null) supply.use(change.takes(), change.count());
        if (c.is(Specialty.PATINA_FLASK)) aged.add(p.asLong());
        boolean wax = DataMapHooks.getBlockWaxed(was.getBlock()) == change.to().getBlock();
        if (wax) level.levelEvent(3003, p, 0);
        else if (was.isAir() || change.takes() != null) level.playSound(null, p, change.to().getSoundType(level, p, c).getPlaceSound(), SoundSource.BLOCKS, 0.7F, 0.9F);
        else if (c.is(Specialty.PATINA_FLASK)) {
            level.playSound(null, p, SoundEvents.GENERIC_EXTINGUISH_FIRE, SoundSource.BLOCKS, 0.2F, 1.8F);
            level.sendParticles(net.minecraft.core.particles.ParticleTypes.SPLASH, p.getX() + 0.5, p.getY() + 1.05, p.getZ() + 0.5, 6, 0.3, 0, 0.3, 0);
        } else if (DataMapHooks.getPreviousOxidizedStage(was.getBlock()) != null) {
            level.playSound(null, p, SoundEvents.AXE_SCRAPE, SoundSource.BLOCKS, 0.6F, 1.1F);
            level.levelEvent(3005, p, 0);
        } else {
            level.sendParticles(new net.minecraft.core.particles.BlockParticleOption(net.minecraft.core.particles.ParticleTypes.BLOCK, was), p.getX() + 0.5, p.getY() + 0.5, p.getZ() + 0.5, 10, 0.4, 0.4, 0.4, 0.02);
            level.playSound(null, p, was.getSoundType(level, p, c).getHitSound(), SoundSource.BLOCKS, 0.7F, 1.1F);
        }
        if (change.gives().isEmpty() || card.points(net.coglings.card.PointMode.TAKE).isEmpty()) return;
        c.pickUp(change.gives().copy());
        leftovers = true;
    }

    private CoglingStatus giveUp(ServerLevel level) {
        if (scaffold.wasLacking()) tooHigh = level.getGameTime() + 2400;
        c.travel().avoid(spot);
        done();
        return CoglingStatus.UNREACHABLE;
    }

    private CoglingStatus done() {
        interrupt();
        return CoglingStatus.WORKING;
    }
}
