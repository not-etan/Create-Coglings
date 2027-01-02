package net.coglings.entity.job;

import com.simibubi.create.foundation.utility.BlockHelper;
import java.util.List;
import java.util.function.Consumer;
import javax.annotation.Nullable;
import net.coglings.Coglings;
import net.coglings.Talent;
import net.coglings.card.WorkPoint;
import net.coglings.entity.Cogling;
import net.coglings.entity.ItemPort;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.TagKey;
import net.minecraft.util.Mth;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.LightLayer;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.FallingBlock;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockState;

/** What those have in common who dig in the ground: what may be dug, how long it takes, and what they do with it. */
final class Ground {
    static final TagKey<Block> NATURAL = TagKey.create(Registries.BLOCK, Coglings.id("dug_away")), ORES = TagKey.create(Registries.BLOCK, net.minecraft.resources.ResourceLocation.fromNamespaceAndPath("c", "ores"));
    private static final TagKey<Item> SIFTED = TagKey.create(Registries.ITEM, Coglings.id("sifted")), LUCKY = TagKey.create(Registries.ITEM, Coglings.id("lucky_strikes"));
    private static final int SIFT = 14, STRIKE = 8, TORCHES = 8, LIT = 7, ASK_EVERY = 20;
    private final Cogling c;
    private int sifted, torches;

    Ground(Cogling c) { this.c = c; }

    void spill() {
        if (torches > 0) hand(c, new ItemStack(Items.TORCH, torches));
        torches = 0;
    }

    /** Into its arms, or to the ground. */
    static void hand(Cogling c, ItemStack s) {
        ItemStack over = c.pickUp(s);
        if (!over.isEmpty()) c.spawnAtLocation(over);
    }

    void save(CompoundTag t) { if (torches > 0) t.putInt("Torches", torches); }
    void load(CompoundTag t) { torches = Mth.clamp(t.getInt("Torches"), 0, TORCHES); }

    static boolean isEarth(ItemStack s) { return s.getItem() instanceof BlockItem b && b.getBlock().defaultBlockState().is(NATURAL); }

    /** The tool for it, without which a scoop or a jackhammer does very well. */
    static ItemStack tool(BlockState s) { return new ItemStack(s.is(BlockTags.MINEABLE_WITH_SHOVEL) ? Items.IRON_SHOVEL : Items.IRON_PICKAXE); }

    static int ticks(ServerLevel level, BlockPos p, BlockState s, ItemStack with) { return Mth.clamp((int) (s.getDestroySpeed(level, p) * 200F / Math.max(1F, with.getDestroySpeed(s))) + 20, 20, 400); }

    /** Nobody wants water or lava in the hole. */
    static boolean isDry(ServerLevel level, BlockPos p) {
        if (!level.getFluidState(p).isEmpty()) return false;
        for (Direction d : Direction.values()) if (!level.getFluidState(p.relative(d)).isEmpty()) return false;
        return true;
    }

    /** Only earth and rock as it grew, or as good as. Nothing that somebody has built. */
    boolean mayDig(ServerLevel level, BlockPos p) {
        BlockState s = level.getBlockState(p);
        return (s.is(NATURAL) || c.knows(Talent.PAY_DIRT) && s.is(ORES) && tool(s).isCorrectToolForDrops(s)) && s.getDestroySpeed(level, p) >= 0 && level.getBlockEntity(p) == null && isDry(level, p) && level.mayInteract(c.hands(), p);
    }

    /** Digs it out and puts away what was in it. False if a protection mod said no. */
    boolean dig(ServerLevel level, BlockPos p, ItemStack tool, boolean finds, Consumer<ItemStack> to) {
        BlockState was = level.getBlockState(p);
        boolean[] whole = {false};
        BlockHelper.destroyBlockAs(level, p, c.hands(), tool, 1F, s -> {
            whole[0] |= s.is(was.getBlock().asItem());
            to.accept(s);
        });
        if (level.getBlockState(p) == was) return false;
        if (finds) finds(p, was, whole[0], to);
        return true;
    }

    /** SIFTER and LUCKY_STRIKE: what else there was in it. Not in an ore that came off whole, or it could be set down and dug again and again. */
    private void finds(BlockPos at, BlockState was, boolean whole, Consumer<ItemStack> to) {
        boolean ore = was.is(ORES);
        if (ore && whole) return;
        if (ore ? !c.knows(Talent.LUCKY_STRIKE) || ++sifted % STRIKE != 0 : !c.knows(Talent.SIFTER) || !was.is(BlockTags.MINEABLE_WITH_SHOVEL) || ++sifted % SIFT != 0) return;
        also(at, ore ? LUCKY : SIFTED, to);
    }

    /** The same for a brush. */
    void findsRelic(BlockPos at, Consumer<ItemStack> to) { if (c.knows(Talent.LUCKY_STRIKE) && ++sifted % 4 == 0) also(at, LUCKY, to); }

    private void also(BlockPos at, TagKey<Item> what, Consumer<ItemStack> to) { find(c, at, what, to); }

    static void find(Cogling c, BlockPos at, TagKey<Item> what, Consumer<ItemStack> to) {
        BuiltInRegistries.ITEM.getTag(what).flatMap(t -> t.getRandomElement(c.getRandom())).ifPresent(i -> {
            c.toss(at, new ItemStack(i), true);
            to.accept(new ItemStack(i));
            ((ServerLevel) c.level()).sendParticles(net.minecraft.core.particles.ParticleTypes.HAPPY_VILLAGER, at.getX() + 0.5, at.getY() + 0.5, at.getZ() + 0.5, 6, 0.4, 0.4, 0.4, 0);
        });
    }

    /** Rubble instead of what it was. */
    static ItemStack gravel(ItemStack s) { return isRock(s) ? new ItemStack(Items.GRAVEL, s.getCount()) : s; }
    /** Of no use to a builder as it is. */
    static boolean isRough(ItemStack s) { return s.is(Items.COBBLESTONE) || s.is(Items.MOSSY_COBBLESTONE) || s.is(Items.COBBLED_DEEPSLATE); }
    static boolean isRock(ItemStack s) { return s.getItem() instanceof BlockItem b && b.getBlock().defaultBlockState().is(BlockTags.MINEABLE_WITH_PICKAXE) && b.getBlock().defaultBlockState().requiresCorrectToolForDrops() && !s.is(net.neoforged.neoforge.common.Tags.Items.STORAGE_BLOCKS) && !(b.getBlock() instanceof net.minecraft.world.level.block.EntityBlock) && b.getBlock().defaultBlockState().isCollisionShapeFullBlock(net.minecraft.world.level.EmptyBlockGetter.INSTANCE, BlockPos.ZERO); }

    /** PIT_LAMPS: takes torches along from its chest whenever it stands there, and sets one where it is dark. They don't take up any room in its arms. */
    void lights(ServerLevel level, List<WorkPoint> stores, boolean working) {
        if (c.tickCount % ASK_EVERY != 0) return;
        if (!c.knows(Talent.PIT_LAMPS)) {
            if (torches > 0) c.spawnAtLocation(new ItemStack(Items.TORCH, torches));
            torches = 0;
            return;
        }
        if (torches < TORCHES / 2) for (WorkPoint p : stores) if (c.travel().inReach(p.pos()) && c.port(p) instanceof ItemPort port) for (int i = 0; i < port.slots() && torches < TORCHES; i++) if (port.peek(i, 1).is(Items.TORCH)) torches += port.take(i, TORCHES - torches).getCount();
        BlockPos at = c.blockPosition();
        if (!working || torches == 0 || level.getBrightness(LightLayer.BLOCK, at) >= LIT || level.getBrightness(LightLayer.SKY, at) >= 13) return;
        BlockState torch = Blocks.TORCH.defaultBlockState();
        for (BlockPos p : List.of(at.relative(c.getDirection().getOpposite()), at, at.relative(c.getDirection().getClockWise()), at.relative(c.getDirection().getCounterClockWise()))) {
            if (!level.getBlockState(p).isAir() || !torch.canSurvive(level, p) || !level.mayInteract(c.hands(), p) || !Rounds.put(c, level, p, torch)) continue;
            torches--;
            c.toss(p, new ItemStack(Items.TORCH), false);
            level.playSound(null, p, SoundType.WOOD.getPlaceSound(), SoundSource.BLOCKS, 0.8F, 1);
            return;
        }
    }

    /** Puts a block of earth out of its arms there. False if it has none, or somebody doesn't want it. */
    boolean fill(ServerLevel level, BlockPos p, Supply supply) {
        ItemStack with = null;
        for (ItemStack s : c.load().getItems()) if (with == null && !s.isEmpty() && isEarth(s) && !(((BlockItem) s.getItem()).getBlock() instanceof FallingBlock && FallingBlock.isFree(level.getBlockState(p.below())))) with = s;
        if (with == null) return false;
        Item item = with.getItem();
        if (!Rounds.put(c, level, p, ((BlockItem) item).getBlock().defaultBlockState())) return false;
        supply.use(s -> s.is(item), 1);
        c.toss(p, new ItemStack(item), false);
        SoundType sound = level.getBlockState(p).getSoundType(level, p, c);
        level.playSound(null, p, sound.getPlaceSound(), SoundSource.BLOCKS, (sound.getVolume() + 1F) / 2F, sound.getPitch() * 0.8F);
        return true;
    }

    /** Where there is nothing, or only water, in the middle of the ground. */
    static boolean isHole(ServerLevel level, BlockPos p) {
        if (!level.getBlockState(p).canBeReplaced() || level.getBlockState(p.below()).getCollisionShape(level, p.below()).isEmpty()) return false;
        int n = 0;
        for (Direction d : Direction.Plane.HORIZONTAL) if (level.getBlockState(p.relative(d)).is(NATURAL)) n++;
        return n >= 2;
    }

    @Nullable
    static ItemStack earthIn(Supply supply) { return supply.held(Ground::isEarth) > 0 || supply.with(Ground::isEarth) != null ? new ItemStack(Items.DIRT) : null; }
}
