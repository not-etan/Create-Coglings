package net.coglings.mixin.optional;

import com.maxenonyme.highseas.helm.HelmInput;
import net.coglings.machine.HighSeas;
import net.minecraft.world.level.block.entity.BlockEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

/** High Seas only knows keys that a real player has sent. A key that a Cogling holds at the tiller counts as well; one player at it, and the Cogling has let go. */
@Pseudo
@Mixin(targets = "com.maxenonyme.highseas.block.entity.BoatEngineBlockEntity", remap = false)
public class BoatEngineBlockEntityMixin {
    @Redirect(method = "tickHelm", at = @At(value = "INVOKE", target = "Lcom/maxenonyme/highseas/helm/HelmInput;has(BI)Z"), require = 0)
    private boolean coglings$alsoHeld(byte sent, int key) { return HelmInput.has(sent, key) | HighSeas.isDown((BlockEntity) (Object) this, key); }
}
