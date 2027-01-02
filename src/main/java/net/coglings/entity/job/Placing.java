package net.coglings.entity.job;

import net.coglings.entity.Cogling;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.common.util.BlockSnapshot;
import net.neoforged.neoforge.event.EventHooks;

/** Puts a block somewhere as if a player had placed it, so land claims have their say. */
final class Placing {
    private Placing() {}

    /** False when somebody minds. Then everything is as before. */
    static boolean put(Cogling c, ServerLevel level, BlockPos p, BlockState state) {
        if (!level.mayInteract(c.hands(), p)) return false;
        BlockSnapshot before = BlockSnapshot.create(level.dimension(), level, p);
        level.setBlock(p, state, Block.UPDATE_ALL);
        if (EventHooks.onBlockPlace(c.hands(), before, Direction.UP)) {
            level.restoringBlockSnapshots = true;
            before.restore(Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE | Block.UPDATE_SUPPRESS_DROPS);
            level.restoringBlockSnapshots = false;
            return false;
        }
        SoundType sound = state.getSoundType(level, p, c);
        level.playSound(null, p, sound.getPlaceSound(), SoundSource.BLOCKS, (sound.getVolume() + 1F) / 2F, sound.getPitch() * 0.8F);
        return true;
    }
}
