package net.coglings.mixin.optional;

import dev.simulated_team.simulated.util.click_interactions.InteractCallback;
import net.coglings.card.PunchCardItem;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** At the tiller of a Boat Engine, High Seas takes any right-click for the speed limit. With a punch card in hand it is meant to show the card what is held. */
@Pseudo
@Mixin(targets = "com.maxenonyme.highseas.client.EngineThrottleHandler", remap = false)
public class EngineThrottleHandlerMixin {
    @Inject(method = "onUse", at = @At("HEAD"), cancellable = true, require = 0)
    private void coglings$markInstead(CallbackInfoReturnable<InteractCallback.Result> cir) {
        Player p = net.coglings.client.CoglingsClient.player();
        if (p != null && p.getMainHandItem().getItem() instanceof PunchCardItem) cir.setReturnValue(InteractCallback.Result.empty());
    }
}
