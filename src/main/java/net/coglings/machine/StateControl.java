package net.coglings.machine;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.List;
import java.util.Optional;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.coglings.Coglings;
import net.minecraft.world.level.block.Block;
import net.neoforged.neoforge.registries.datamaps.*;

/**
 * Data map create_coglings:controls on blocks: data/create_coglings/data_maps/block/controls.json, written by any mod or datapack.
 * {"values": {"mymod:valve": {"property": "open"}, "mymod:selector": {"property": "mode", "side": "up", "values": ["low", "high"]}, "#mymod:pumps": {"property": "running"}, "mymod:bomb": {"control": false}}}
 */
public record StateControl(Optional<String> property, Optional<Direction> side, List<String> values, boolean control, boolean sneak) {
    public static final Codec<StateControl> CODEC = RecordCodecBuilder.create(i -> i.group(
        Codec.STRING.optionalFieldOf("property").forGetter(StateControl::property),
        Direction.CODEC.optionalFieldOf("side").forGetter(StateControl::side), // where to click, when only one side works; default: the side that was marked
        Codec.STRING.listOf().optionalFieldOf("values", List.of()).forGetter(StateControl::values), // only these may be asked for; default: all
        Codec.BOOL.optionalFieldOf("control", true).forGetter(StateControl::control), // false: never treat this block as a control
        Codec.BOOL.optionalFieldOf("sneak", false).forGetter(StateControl::sneak)).apply(i, StateControl::new)); // for blocks that only answer to a sneaking player
    public static final DataMapType<Block, StateControl> TYPE = DataMapType.builder(Coglings.id("controls"), Registries.BLOCK, CODEC).synced(CODEC, false).build();

    public static void register(RegisterDataMapTypesEvent e) { e.register(TYPE); }
}
