package net.coglings.mixin.optional;

import net.coglings.card.PunchCardItem;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Create: Simulated takes any click on the rim as grabbing the wheel and never tells the server. With a punch card in hand it is meant to be marked. */
@Pseudo
@Mixin(targets = "dev.simulated_team.simulated.content.blocks.steering_wheel.SteeringWheelBlock", remap = false)
public class SteeringWheelBlockMixin {
    @Inject(method = "quietUse", at = @At("HEAD"), cancellable = true, require = 0)
    private void coglings$markInstead(CallbackInfoReturnable<InteractionResult> cir) {
        Player p = net.coglings.client.CoglingsClient.player();
        if (p != null && (p.getMainHandItem().getItem() instanceof PunchCardItem)) cir.setReturnValue(null);
    }
}
