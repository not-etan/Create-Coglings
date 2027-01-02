package net.coglings.entity;

import net.coglings.Upgrade;
import net.minecraft.core.BlockPos;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.chunk.LevelChunkSection;
import net.minecraft.world.level.chunk.status.ChunkStatus;

/** Rail Rollers: little wheels for minecart rails. On those it rolls at double speed, and anywhere else it walks as if they weren't there. */
final class Rollers {
    private Rollers() {}

    static boolean isRail(BlockGetter level, BlockPos p) { return level.getBlockState(p).is(BlockTags.RAILS); }

    /** Available on both sides. */
    static boolean rolls(Cogling c) { return c.has(Upgrade.ROLLERS) && !c.isPassenger() && !c.party().isIn() && isRail(c.level(), net.coglings.ships.Ships.blockAt(c)); }

    /** Whether there is any rail around that a way could lead along. Sections know what kinds of blocks are in them, so this costs next to nothing. */
    static boolean isNear(LevelReader level, BlockPos at, int range) {
        for (int x = at.getX() - range >> 4; x <= at.getX() + range >> 4; x++) for (int z = at.getZ() - range >> 4; z <= at.getZ() + range >> 4; z++) {
            ChunkAccess chunk = level.getChunk(x, z, ChunkStatus.FULL, false);
            if (chunk == null) continue;
            for (int y = at.getY() - 16 >> 4; y <= at.getY() + 16 >> 4; y++) {
                int i = chunk.getSectionIndexFromSectionY(y);
                if (i < 0 || i >= chunk.getSectionsCount()) continue;
                LevelChunkSection s = chunk.getSection(i);
                if (!s.hasOnlyAir() && s.maybeHas(b -> b.is(BlockTags.RAILS))) return true;
            }
        }
        return false;
    }
}
