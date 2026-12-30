package net.coglings.mixin.optional;

import com.simibubi.create.content.trains.entity.Carriage;
import java.util.Map;
import net.minecraft.nbt.CompoundTag;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

/** Who sits in a carriage while it is far from every player. */
@Mixin(value = Carriage.class, remap = false)
public interface CarriageAccess {
    @Accessor("serialisedPassengers") Map<Integer, CompoundTag> coglings$away();
}
