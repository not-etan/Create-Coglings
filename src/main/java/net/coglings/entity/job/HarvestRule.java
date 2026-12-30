package net.coglings.entity.job;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.List;
import java.util.Optional;
import net.coglings.Coglings;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.Property;
import net.neoforged.neoforge.registries.datamaps.DataMapType;
import javax.annotation.Nullable;

/**
 * Data map create_coglings:harvest on blocks: plants that show in their own way that they are ripe. data/create_coglings/data_maps/block/harvest.json, written by any mod or datapack.
 * {"values": {"mymod:plum_leaves": {"property": "stage", "ripe": ["fruits"], "click": true}, "mymod:hemp": {"property": "growth", "ripe": ["7"], "after": "0"}}}
 * With click it is picked by hand and stays; otherwise it is cut, and "after" is what is left standing.
 */
public record HarvestRule(String property, List<String> ripe, Optional<String> after, boolean click) {
    public static final Codec<HarvestRule> CODEC = RecordCodecBuilder.create(i -> i.group(
        Codec.STRING.fieldOf("property").forGetter(HarvestRule::property),
        Codec.STRING.listOf().fieldOf("ripe").forGetter(HarvestRule::ripe),
        Codec.STRING.optionalFieldOf("after").forGetter(HarvestRule::after),
        Codec.BOOL.optionalFieldOf("click", false).forGetter(HarvestRule::click)).apply(i, HarvestRule::new));
    public static final DataMapType<Block, HarvestRule> TYPE = DataMapType.builder(Coglings.id("harvest"), Registries.BLOCK, CODEC).build();

    @Nullable static HarvestRule of(BlockState s) { return s.getBlockHolder().getData(TYPE); }

    boolean isRipe(BlockState s) {
        Property<?> p = s.getBlock().getStateDefinition().getProperty(property);
        return p != null && ripe.contains(name(s, p));
    }

    /** Null when nothing is left. */
    @Nullable
    BlockState rest(BlockState s) {
        Property<?> p = s.getBlock().getStateDefinition().getProperty(property);
        return p == null || after.isEmpty() ? null : with(s, p, after.get());
    }

    private static <T extends Comparable<T>> String name(BlockState s, Property<T> p) { return p.getName(s.getValue(p)); }
    @Nullable private static <T extends Comparable<T>> BlockState with(BlockState s, Property<T> p, String value) { return p.getValue(value).map(v -> s.setValue(p, v)).orElse(null); }
}
