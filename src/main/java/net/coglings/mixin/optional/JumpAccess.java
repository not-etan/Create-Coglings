package net.coglings.mixin.optional;

import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

/** Whether somebody presses jump. The game tells the server so for whoever rides in something. */
@Mixin(LivingEntity.class)
public interface JumpAccess {
    @Accessor("jumping") boolean coglings$jumps();
}
