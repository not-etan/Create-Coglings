package net.coglings.mixin.optional;

import net.coglings.entity.Wreckage;
import net.coglings.entity.job.Wet;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.FireBlock;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** The game tells nobody when fire eats a block. This is the moment before, while the torches on it still hang. */
@Mixin(FireBlock.class)
public class FireBlockMixin {
    /** What a pumper has sprayed doesn't burn. */
    @Inject(method = "checkBurnOut", at = @At("HEAD"), cancellable = true, require = 0)
    private void coglings$wet(Level level, BlockPos pos, int chance, RandomSource random, int age, Direction face, CallbackInfo ci) { if (Wet.is(level, pos)) ci.cancel(); }

    /** Nor does fire jump to the air beside it, if everything there is wet. */
    @Inject(method = "getIgniteOdds(Lnet/minecraft/world/level/LevelReader;Lnet/minecraft/core/BlockPos;)I", at = @At("HEAD"), cancellable = true, require = 0)
    private void coglings$allWet(LevelReader level, BlockPos pos, CallbackInfoReturnable<Integer> ci) {
        for (Direction d : Direction.values()) if (Wet.is(level, pos.relative(d))) { ci.setReturnValue(0); return; }
    }

    @Inject(method = "checkBurnOut", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/level/Level;setBlock(Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/level/block/state/BlockState;I)Z"), require = 0)
    private void coglings$spreads(Level level, BlockPos pos, int chance, RandomSource random, int age, Direction face, CallbackInfo ci) { Wreckage.burning(level, pos); }

    @Inject(method = "checkBurnOut", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/level/Level;removeBlock(Lnet/minecraft/core/BlockPos;Z)Z"), require = 0)
    private void coglings$eats(Level level, BlockPos pos, int chance, RandomSource random, int age, Direction face, CallbackInfo ci) { Wreckage.burning(level, pos); }
}
