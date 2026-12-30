package net.coglings.mixin.optional;

import com.simibubi.create.content.trains.entity.CarriageBogey;
import net.createmod.catnip.animation.LerpedFloat;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

/** How far the wheels have turned: a handcar's handle goes up and down with them. */
@Mixin(value = CarriageBogey.class, remap = false)
public interface CarriageBogeyAccess {
    @Accessor("wheelAngle") LerpedFloat coglings$wheels();
}
