package net.coglings.mixin.optional;

import com.simibubi.create.content.contraptions.actors.seat.SeatBlock;
import net.coglings.entity.Cogling;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Seats don't catch Coglings that walk by, but a player with a lead can put one there, like any other mob. */
@Mixin(value = SeatBlock.class, remap = false)
public class SeatBlockMixin {
    @Inject(method = "canBePickedUp", at = @At("HEAD"), cancellable = true, require = 0)
    private static void coglings$led(Entity e, CallbackInfoReturnable<Boolean> cir) {
        if (e instanceof Cogling c && c.getLeashHolder() instanceof Player) cir.setReturnValue(true);
    }
}
