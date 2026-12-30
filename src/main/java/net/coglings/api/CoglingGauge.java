package net.coglings.api;

import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.capabilities.BlockCapability;

/** Something a Cogling can watch although it gives no redstone signal: heat, charge, pressure. 0 to 15, like a comparator. */
@FunctionalInterface
public interface CoglingGauge {
    BlockCapability<CoglingGauge, Direction> BLOCK = BlockCapability.createSided(ResourceLocation.fromNamespaceAndPath("create_coglings", "gauge"), CoglingGauge.class);
    int read();
    /** The rule comparators use: 0 only when empty, 15 only when full. */
    static int of(double now, double full) { return now <= 0 || full <= 0 ? 0 : Math.min(15, 1 + (int) (now / full * 14)); }
}
