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
import net.neoforged.neoforge.registries.datamaps.DataMapType;

/**
 * Data map create_coglings:hand_fed on blocks: machines that take something only from a hand, such as oil for an engine. {"values": {"mymod:engine": {"items": "#mymod:oils"}}}
 * A list, because depots, pedestals and the like would swallow whatever is held out to them.
 */
public record HandFed(HolderSet<Item> items) {
    public static final Codec<HandFed> CODEC = RecordCodecBuilder.create(i -> i.group(RegistryCodecs.homogeneousList(Registries.ITEM).fieldOf("items").forGetter(HandFed::items)).apply(i, HandFed::new));
    public static final DataMapType<Block, HandFed> TYPE = DataMapType.builder(Coglings.id("hand_fed"), Registries.BLOCK, CODEC).build();

    @Nullable public static HandFed of(BlockState s) { return s.getBlockHolder().getData(TYPE); }
}
