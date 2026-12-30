package net.coglings.mixin.optional;

import net.coglings.entity.Wreckage;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.CropBlock;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** A Ravager runs through a field, and the game tells nobody. */
@Mixin(CropBlock.class)
public class CropBlockMixin {
    @Inject(method = "entityInside", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/level/Level;destroyBlock(Lnet/minecraft/core/BlockPos;ZLnet/minecraft/world/entity/Entity;)Z"), require = 0)
    private void coglings$trampled(BlockState state, Level level, BlockPos pos, Entity who, CallbackInfo ci) { Wreckage.burning(level, pos); }
}
