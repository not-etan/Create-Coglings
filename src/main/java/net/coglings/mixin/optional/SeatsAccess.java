package net.coglings.mixin.optional;

import com.google.common.collect.ImmutableList;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;
import org.spongepowered.asm.mixin.gen.Invoker;

/** Who sits where. The game puts every player who gets in at the wheel. */
@Mixin(Entity.class)
public interface SeatsAccess {
    @Invoker("canAddPassenger") boolean coglings$fits(Entity who);
    @Accessor("passengers") void coglings$seat(ImmutableList<Entity> all);
}
