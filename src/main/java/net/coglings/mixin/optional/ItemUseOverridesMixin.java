package net.coglings.mixin.optional;

import com.simibubi.create.content.kinetics.crank.ValveHandleBlock;
import com.simibubi.create.foundation.block.ItemUseOverrides;
import net.coglings.card.PunchCardItem;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Hand cranks, valve handles and a few other blocks of Create take a click before the item in hand hears of it. A Punch Card has to mark them instead. */
@Mixin(value = {ItemUseOverrides.class, ValveHandleBlock.class}, remap = false)
public abstract class ItemUseOverridesMixin {
    @Inject(method = "onBlockActivated", at = @At("HEAD"), cancellable = true)
    private static void coglings$cardFirst(PlayerInteractEvent.RightClickBlock event, CallbackInfo ci) {
        if (event.getItemStack().getItem() instanceof PunchCardItem) ci.cancel();
    }
}
