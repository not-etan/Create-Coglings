package net.coglings.entity.job;

import com.simibubi.create.content.kinetics.KineticNetwork;
import com.simibubi.create.content.kinetics.base.KineticBlockEntity;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;

/** What a Stressometer would say, for those who wear a Load Gauge. Counted at the speed the shafts would have, so it is right while they stand still, too. */
record Shafts(float capacity, float stress, boolean still) {
    /** Above this share of what there is, someone with foresight acts. */
    static final float EARLY = 0.9F;

    /** Null where nothing is connected. Costs a walk through the whole network, so once a second is enough. */
    @Nullable
    static Shafts at(Level level, BlockPos pos, @Nullable KineticBlockEntity without) {
        if (!(level.getBlockEntity(pos) instanceof KineticBlockEntity be) || !be.hasNetwork()) return null;
        KineticNetwork n = be.getOrCreateNetwork();
        if (n == null) return null;
        return new Shafts(n.calculateCapacity() - (without == null || !n.sources.containsKey(without) ? 0 : n.getActualCapacityOf(without)), n.calculateStress(), be.isOverStressed());
    }

    boolean isOver(float share) { return stress > capacity * share + 0.01F; }
}
