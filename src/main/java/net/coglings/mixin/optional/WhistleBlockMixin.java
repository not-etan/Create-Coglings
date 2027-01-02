package net.coglings.mixin.optional;

import com.simibubi.create.content.decoration.steamWhistle.WhistleBlock;
import net.coglings.entity.CrewBell;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** A Steam Whistle that starts to blow is a shift bell. Create changes its state without telling the neighbours, so there is nothing else to listen to. */
@Mixin(value = WhistleBlock.class, remap = false)
public class WhistleBlockMixin {
    @Inject(method = "neighborChanged", at = @At("HEAD"), require = 0)
    private void coglings$blown(BlockState state, Level level, BlockPos pos, Block block, BlockPos from, boolean moving, CallbackInfo ci) {
        if (level instanceof ServerLevel server && !state.getValue(WhistleBlock.POWERED) && level.hasNeighborSignal(pos)) CrewBell.blown(server, pos);
    }
}
