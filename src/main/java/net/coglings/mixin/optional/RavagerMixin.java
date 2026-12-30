package net.coglings.mixin.optional;

import net.coglings.entity.Wreckage;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.monster.Ravager;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;

/** A Ravager breaks through hedges without asking anyone but the game rule. */
@Mixin(Ravager.class)
public class RavagerMixin {
    @ModifyArg(method = "aiStep", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/level/Level;destroyBlock(Lnet/minecraft/core/BlockPos;ZLnet/minecraft/world/entity/Entity;)Z"), index = 0, require = 0)
    private BlockPos coglings$breaks(BlockPos pos) {
        Wreckage.burning(((Ravager) (Object) this).level(), pos);
        return pos;
    }
}
