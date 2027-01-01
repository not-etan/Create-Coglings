package net.coglings.entity.job;

import java.util.List;
import java.util.function.Predicate;
import javax.annotation.Nullable;
import net.coglings.CoglingsConfig;
import net.coglings.card.WorkCard;
import net.coglings.entity.Cogling;
import net.coglings.entity.CoglingStatus;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.BeehiveBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.common.Tags;

/**
 * The beekeeper in a herder: hives and nests in its area that are full of honey. With glass bottles in its marked inventories it bottles the honey,
 * otherwise it cuts the combs with its shears. It takes its time and lets nobody out, so the bees stay calm; they couldn't hurt brass anyway.
 */
final class Hives {
    private static final Predicate<ItemStack> BOTTLE = s -> s.is(Items.GLASS_BOTTLE);
    private static final int CELLS_PER_TICK = 64, UP = 4, SWING = 20;
    private final Cogling c;
    private final WorkJob job;
    private final List<WorkCard.Area> areas;
    private final Supply supply;
    @Nullable private BlockPos hive;
    private int area, cursor, swing;
    private boolean bottles;

    Hives(Cogling c, WorkJob job, List<WorkCard.Area> areas, Supply supply) {
        this.c = c;
        this.job = job;
        this.areas = areas;
        this.supply = supply;
    }

    boolean isBusy() { return hive != null; }

    void interrupt() {
        hive = null;
        swing = 0;
    }

    private static boolean isFull(BlockState s) { return s.getBlock() instanceof BeehiveBlock && s.getValue(BeehiveBlock.HONEY_LEVEL) >= BeehiveBlock.MAX_HONEY_LEVELS; }

    /** A few cells of its area per tick, in turn. */
    @Nullable
    private BlockPos search(ServerLevel level) {
        BlockPos.MutableBlockPos p = new BlockPos.MutableBlockPos();
        for (int n = 0; n < CELLS_PER_TICK; n++) {
            if (area >= areas.size()) area = 0;
            WorkCard.Area a = areas.get(area);
            int wide = a.wide(), floor = wide * a.deep();
            if (cursor >= floor * (a.max().getY() - a.min().getY() + 2 * UP + 1)) {
                cursor = 0;
                area++;
                continue;
            }
            p.set(a.min().getX() + cursor % wide, a.min().getY() - UP + cursor / floor, a.min().getZ() + cursor % floor / wide);
            cursor++;
            if (level.isLoaded(p) && isFull(level.getBlockState(p)) && job.usable(p) && level.mayInteract(c.hands(), p)) return p.immutable();
        }
        return null;
    }

    /** Null when no hive is full, or it has neither bottles nor shears for it. */
    @Nullable
    CoglingStatus tick(ServerLevel level) {
        if (!CoglingsConfig.HIVES.get() || areas.isEmpty()) return null;
        if (hive == null) {
            hive = search(level);
            if (hive == null) return null;
            bottles = supply.held(BOTTLE) > 0 || supply.with(BOTTLE) != null;
            if (!bottles && !c.tool().is(Tags.Items.TOOLS_SHEAR)) { // nothing to take the honey with
                interrupt();
                return null;
            }
        }
        if (!isFull(level.getBlockState(hive))) {
            interrupt();
            return CoglingStatus.WORKING;
        }
        if (bottles) {
            CoglingStatus s = supply.fetch(BOTTLE, x -> true, 1, 3);
            if (s == CoglingStatus.STUCK || s == CoglingStatus.UNREACHABLE) {
                interrupt();
                return null;
            }
            if (s != null) return s;
        }
        switch (c.travel().to(hive)) {
            case MOVING -> { return CoglingStatus.WALKING; }
            case FAILED -> { interrupt(); return CoglingStatus.UNREACHABLE; }
            case ARRIVED -> { }
        }
        if (swing == 0) {
            c.face(hive);
            c.swing(hive);
        }
        if (++swing < SWING) return CoglingStatus.WORKING;
        BlockPos at = hive;
        BlockState state = level.getBlockState(at);
        interrupt();
        if (bottles) {
            supply.use(BOTTLE, 1);
            ItemStack over = c.pickUp(new ItemStack(Items.HONEY_BOTTLE));
            if (!over.isEmpty()) c.spawnAtLocation(over);
            level.playSound(null, at, SoundEvents.BOTTLE_FILL, SoundSource.BLOCKS, 0.8F, 1F);
        } else {
            BeehiveBlock.dropHoneycomb(level, at);
            c.tool().hurtAndBreak(1, c, EquipmentSlot.MAINHAND);
            level.playSound(null, at, SoundEvents.BEEHIVE_SHEAR, SoundSource.BLOCKS, 0.8F, 1F);
        }
        ((BeehiveBlock) state.getBlock()).resetHoneyLevel(level, state, at); // nobody is let out and nobody gets angry
        c.act(at);
        c.spend(CoglingsConfig.ACTION_COST.get());
        c.service().add(net.coglings.card.Job.HERD, 1);
        c.award("beekeeper");
        return CoglingStatus.WORKING;
    }
}
