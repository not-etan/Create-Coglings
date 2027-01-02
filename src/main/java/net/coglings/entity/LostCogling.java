package net.coglings.entity;

import java.util.ArrayList;
import java.util.List;
import net.coglings.CoglingsConfig;
import net.coglings.ModRegistry;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.WorldGenRegion;
import net.minecraft.tags.StructureTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.StructureManager;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.levelgen.feature.Feature;
import net.minecraft.world.level.levelgen.feature.FeaturePlaceContext;
import net.minecraft.world.level.levelgen.feature.configurations.NoneFeatureConfiguration;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.StructurePiece;
import net.minecraft.world.level.levelgen.structure.StructureStart;
import net.minecraft.world.level.levelgen.structure.structures.MineshaftPieces;

/**
 * A Cogling that somebody left behind in an abandoned mineshaft: run down and dented, with a lantern beside it. It is a way to meet one before there is brass.
 * It belongs to whoever touches it first and gives them the Punch Card it still had.
 * The dice are thrown once for the whole mineshaft, from the seed, so every chunk of it comes to the same answer and there is never more than one.
 */
public class LostCogling extends Feature<NoneFeatureConfiguration> {
    private static final int HEALTH = 6;

    public LostCogling() { super(NoneFeatureConfiguration.CODEC); }

    @Override
    public boolean place(FeaturePlaceContext<NoneFeatureConfiguration> ctx) {
        int chance = CoglingsConfig.get(CoglingsConfig.LOST);
        if (chance <= 0) return false;
        WorldGenLevel level = ctx.level();
        ChunkPos here = new ChunkPos(ctx.origin());
        StructureManager all = level.getLevel().structureManager();
        if (level instanceof WorldGenRegion r) all = all.forWorldGenRegion(r);
        var known = level.registryAccess().registryOrThrow(net.minecraft.core.registries.Registries.STRUCTURE);
        boolean any = false;
        for (StructureStart mine : all.startsForStructure(here, s -> known.wrapAsHolder(s).is(StructureTags.MINESHAFT))) {
            RandomSource dice = RandomSource.create(level.getSeed() ^ mine.getChunkPos().toLong() * 0x9E3779B97F4A7C15L);
            if (dice.nextInt(100) >= chance) continue;
            List<StructurePiece> halls = new ArrayList<>(mine.getPieces());
            if (halls.stream().anyMatch(p -> p instanceof MineshaftPieces.MineShaftCorridor)) halls.removeIf(p -> !(p instanceof MineshaftPieces.MineShaftCorridor));
            if (halls.isEmpty()) continue;
            StructurePiece chosen = halls.get(dice.nextInt(halls.size()));
            if (!here.equals(new ChunkPos(chosen.getBoundingBox().getCenter()))) continue;
            if (leave(level, here, chosen.getBoundingBox(), dice)) { any = true; continue; }
            // no floor to sit on in that one, such as where it crosses a cave: then another hall in this chunk
            for (StructurePiece p : halls) if (p != chosen && p.getBoundingBox().intersects(here.getMinBlockX(), here.getMinBlockZ(), here.getMaxBlockX(), here.getMaxBlockZ()) && leave(level, here, p.getBoundingBox(), dice)) { any = true; break; }
        }
        return any;
    }

    /** As close to the middle of the hall as there is a floor to sit on. */
    private static boolean leave(WorldGenLevel level, ChunkPos here, BoundingBox hall, RandomSource dice) {
        BlockPos middle = hall.getCenter().atY(hall.minY());
        for (BlockPos near : BlockPos.withinManhattan(middle, 8, 2, 8)) {
            BlockPos at = near.immutable();
            if (!here.equals(new ChunkPos(at)) || !hall.isInside(at) || !isFree(level, at) || !level.isEmptyBlock(at.above())) continue;
            Cogling c = ModRegistry.COGLING.get().create(level.getLevel());
            if (c == null) return false;
            float yaw = dice.nextInt(4) * 90F;
            c.moveTo(at.getX() + 0.5, at.getY(), at.getZ() + 0.5, yaw, 0F);
            c.faceYaw(yaw);
            c.setTension(0);
            c.setHealth(HEALTH);
            c.setLost(true);
            level.addFreshEntity(c);
            for (Direction side : Direction.Plane.HORIZONTAL.shuffledCopy(dice)) {
                BlockPos lamp = at.relative(side);
                if (!here.equals(new ChunkPos(lamp)) || !isFree(level, lamp)) continue;
                level.setBlock(lamp, Blocks.LANTERN.defaultBlockState(), 2);
                break;
            }
            return true;
        }
        return false;
    }

    private static boolean isFree(WorldGenLevel level, BlockPos at) { return level.isEmptyBlock(at) && level.getBlockState(at.below()).isFaceSturdy(level, at.below(), Direction.UP); }

    /** Found by a player: from now on it is theirs. False if it can't be. */
    static boolean adopt(Cogling c, Player p) {
        if (p.isFakePlayer()) return false;
        int most = CoglingsConfig.MOST_EACH.get();
        if (most > 0 && !p.hasPermissions(2) && Cogling.countOf(p.getServer(), p.getUUID()) >= most) {
            p.displayClientMessage(Component.translatable("create_coglings.cogling.too_many", most).withStyle(ChatFormatting.RED), true);
            return false;
        }
        c.setLost(false);
        c.setOwner(p.getUUID());
        var bag = p.getInventory();
        ItemStack card = new ItemStack(ModRegistry.PUNCH_CARD.get());
        int free = 0;
        while (free < bag.items.size() && (free == bag.selected || !bag.items.get(free).isEmpty())) free++; // not into the hand: the next clicks with it empty turn the key
        if (free < bag.items.size()) bag.setItem(free, card);
        else bag.placeItemBackInInventory(card);
        p.sendSystemMessage(Component.translatable("create_coglings.cogling.found"));
        HandbookItem.give(p);
        c.award("root"); // found is as good as built: everything else comes after this one
        c.award("lost_and_found");
        return true;
    }
}
