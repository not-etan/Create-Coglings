package net.coglings.card;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import javax.annotation.Nullable;
import net.coglings.Coglings;
import net.minecraft.core.HolderSet;
import net.minecraft.core.RegistryCodecs;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import java.util.List;
import java.util.Optional;
import net.minecraft.world.level.block.state.properties.Property;
import net.neoforged.neoforge.registries.datamaps.DataMapType;

/**
 * Data map create_coglings:hand_fed on blocks: machines that take something only from a hand, such as oil for an engine. {"values": {"mymod:engine": {"items": "#mymod:oils"}}}
 * A list, because depots, pedestals and the like would swallow whatever is held out to them.
 * With "property" and "when" it is a chore that is only done while the block looks like it needs it: {"values": {"mymod:trough": {"items": "#mymod:feed", "property": "level", "when": ["0", "1"]}}}
 * A chore is clicked as a player would, so the item has its say where the block has none: {"values": {"minecraft:candle": {"items": ["minecraft:flint_and_steel"], "property": "lit", "when": ["false"]}}}
 */
public record HandFed(HolderSet<Item> items, Optional<String> property, List<String> when) {
    public static final Codec<HandFed> CODEC = RecordCodecBuilder.create(i -> i.group(
        RegistryCodecs.homogeneousList(Registries.ITEM).fieldOf("items").forGetter(HandFed::items),
        Codec.STRING.optionalFieldOf("property").forGetter(HandFed::property),
        Codec.STRING.listOf().optionalFieldOf("when", List.of()).forGetter(HandFed::when)).apply(i, HandFed::new));

    /** Whether the block shows that it wants something right now. One that shows nothing always does. */
    public boolean isDue(BlockState s) {
        if (property.isEmpty()) return true;
        Property<?> p = s.getBlock().getStateDefinition().getProperty(property.get());
        return p != null && when.contains(name(s, p));
    }

    private static <T extends Comparable<T>> String name(BlockState s, Property<T> p) { return p.getName(s.getValue(p)); }
    public static final DataMapType<Block, HandFed> TYPE = DataMapType.builder(Coglings.id("hand_fed"), Registries.BLOCK, CODEC).build();

    @Nullable public static HandFed of(BlockState s) { return s.getBlockHolder().getData(TYPE); }
}
