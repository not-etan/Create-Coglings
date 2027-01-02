package net.coglings.entity.job;

import java.util.function.Predicate;
import javax.annotation.Nullable;
import net.coglings.CoglingsConfig;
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
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.neoforged.neoforge.common.DataMapHooks;

/**
 * The polisher scrapes the patina off copper, one stage after the other like an axe does, and waxes it when it has honeycomb, so that it stays that way.
 * With some copper in the filter slot of its card it stops at the age of that. What is waxed already is somebody's choice, and stays as it is.
 */
final class Polish extends Rounds {
    private static final Predicate<ItemStack> WAX = s -> s.is(Items.HONEYCOMB);
    private static final int ARMFUL = 16, SCRUB = 24, RUB = 14, PAUSE = 4, NO_WAX = 600, CLOSE = 4;
    private final Scaffold scaffold;
    /** How old the copper should look: 0 is fresh. */
    private final int age;
    @Nullable private BlockPos spot;
    private int hands, pause;
    private long noWaxUntil, tooHigh;
    private boolean waxed, far, leftovers;

    Polish(Cogling c, WorkJob job, WorkCard card) {
        super(c, job, card, 6, 22);
        scaffold = new Scaffold(c, supply);
        age = card.filter().getItem() instanceof BlockItem i ? age(bare(i.getBlock())) : 0;
    }

    void interrupt() {
        if (spot != null) Claims.release(c.level(), spot, c.getUUID());
        spot = null;
        hands = 0;
        far = false;
        supply.forget();
        scaffold.interrupt();
    }

    private static Block bare(Block b) { return DataMapHooks.getBlockUnwaxed(b) instanceof Block u ? u : b; }

    private static int age(Block b) {
        int n = 0;
        while (n < 8 && DataMapHooks.getPreviousOxidizedStage(b) instanceof Block younger) {
            b = younger;
            n++;
        }
        return n;
    }

    /** What the block there should turn into next, or null if it is fine. */
    @Nullable
    private BlockState next(ServerLevel level, BlockState s) {
        Block b = s.getBlock(), younger = DataMapHooks.getPreviousOxidizedStage(b), wax = DataMapHooks.getBlockWaxed(b);
        if (younger == null && wax == null || s.hasProperty(BlockStateProperties.DOUBLE_BLOCK_HALF) && s.getValue(BlockStateProperties.DOUBLE_BLOCK_HALF) == DoubleBlockHalf.UPPER) return null; // the top of a door follows the other half
        int old = age(b);
        return old > age && younger != null ? younger.withPropertiesOf(s) : old == age && wax != null && hasWax(level) ? wax.withPropertiesOf(s) : null;
    }

    private boolean hasWax(ServerLevel level) {
        if (supply.held(WAX) > 0) return true;
        if (level.getGameTime() < noWaxUntil) return false;
        if (supply.with(WAX) != null) return true;
        noWaxUntil = level.getGameTime() + NO_WAX;
        return false;
    }

    @Override protected boolean see(ServerLevel level, BlockPos p, BlockState s) { return !s.isAir() && next(level, s) != null && Claims.isFree(level, p, c.getUUID()); }

    /** Null with nothing to do. */
    @Nullable
    CoglingStatus tick(ServerLevel level) {
        if (pause > 0) {
            pause--;
            return CoglingStatus.WORKING;
        }
        if (spot == null) {
            BlockPos p = search(level);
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
        BlockState state = level.getBlockState(spot), better = next(level, state);
        c.setAt(state.getBlock().getName());
        if (better == null || !Claims.claim(level, spot, c.getUUID())) return done();
        if (scaffold.isRaising()) {
            CoglingStatus s = scaffold.raise(level);
            if (s != null) return s;
            if (scaffold.hasGivenUp()) return giveUp(level);
        }
        waxed = DataMapHooks.getBlockWaxed(state.getBlock()) == better.getBlock();
        if (waxed) {
            CoglingStatus s = supply.fetch(WAX, x -> x.is(Items.SCAFFOLDING) || WAX.test(x), 1, ARMFUL);
            leftovers = true;
            if (s == CoglingStatus.STUCK || s == CoglingStatus.UNREACHABLE) {
                noWaxUntil = level.getGameTime() + NO_WAX;
                return done();
            }
            if (s != null) return s;
        }
        switch (c.travel().near(spot, far ? CoglingsConfig.TOSS.get() : CLOSE)) {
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
        if (!put(c, level, spot, better)) {
            c.travel().avoid(spot); // a protection mod said no
            return done();
        }
        if (waxed) {
            supply.use(WAX, 1);
            level.levelEvent(3003, spot, 0);
        } else {
            level.playSound(null, spot, SoundEvents.AXE_SCRAPE, SoundSource.BLOCKS, 0.6F, 1.1F);
            level.levelEvent(3005, spot, 0);
        }
        if (far) c.toss(spot, new ItemStack(waxed ? Items.HONEYCOMB : Items.BRUSH), false);
        else c.act(spot);
        c.service().add(Job.MAINTAIN, 1);
        c.award("job/polisher");
        pause = PAUSE;
        return next(level, level.getBlockState(spot)) != null ? CoglingStatus.WORKING : done(); // on with the same block until it is done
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
