package net.coglings.entity.job;

import java.util.List;
import java.util.function.Predicate;
import javax.annotation.Nullable;
import net.coglings.Coglings;
import net.coglings.CoglingsConfig;
import net.coglings.Talent;
import net.coglings.card.Job;
import net.coglings.card.WorkPoint;
import net.coglings.entity.Cogling;
import net.coglings.entity.CoglingStatus;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.level.storage.loot.LootTable;
import net.minecraft.world.level.storage.loot.parameters.LootContextParamSets;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.level.BlockEvent;

/** A mopper with a Canal Rake looks after water that is to stay: no ice, no weeds. Where ice is marked it is the other way round, and it looks after the road. */
final class Canal {
    static final ResourceKey<LootTable> FINDS = ResourceKey.create(Registries.LOOT_TABLE, Coglings.id("gameplay/mudlark"));
    private static final int CELLS = 64, DOWN = 3, UP = 2, BOTTOM = 12, REST = 200, PAUSE = 6, FIND = 12, GRACE = 60;
    private final Cogling c;
    private final WorkJob job;
    private final List<WorkPoint> work;
    private final int radius;
    private final Supply supply;
    @Nullable private BlockPos spot;
    private int cursor, pause;
    private boolean clean = true;
    private long restUntil;

    Canal(Cogling c, WorkJob job, List<WorkPoint> work, int radius, Supply supply) {
        this.c = c;
        this.job = job;
        this.work = work;
        this.radius = radius;
        this.supply = supply;
    }

    void interrupt() { spot = null; }

    /** All that it brings home. */
    private static final Predicate<ItemStack> CATCH = s -> true;

    private static boolean isIce(BlockState s) { return s.is(Blocks.ICE) || s.is(Blocks.FROSTED_ICE); }
    private static boolean isRoad(BlockState s) { return s.is(Blocks.ICE) || s.is(Blocks.PACKED_ICE) || s.is(Blocks.BLUE_ICE); }

    /** The kind of ice that somebody marked as a road, or null for water. */
    @Nullable
    private Block road(ServerLevel level, BlockPos mark) {
        BlockState s = level.getBlockState(mark);
        return c.knows(Talent.ICE_ROADS) && isRoad(s) ? s.getBlock() : null;
    }

    /** What there is to do at a place: null, or what belongs there instead. */
    @Nullable
    private BlockState wants(ServerLevel level, BlockPos p, BlockPos mark) {
        if (!level.isLoaded(p)) return null;
        BlockState s = level.getBlockState(p);
        Block road = road(level, mark);
        if (road != null) {
            if (s.is(Blocks.SNOW) && isRoad(level.getBlockState(p.below()))) return Blocks.AIR.defaultBlockState();
            if (p.getY() != mark.getY() || !s.canBeReplaced() || isRoad(s)) return null;
            boolean gap = false;
            for (Direction d : new Direction[]{Direction.EAST, Direction.SOUTH}) gap |= level.getBlockState(p.relative(d)).is(road) && level.getBlockState(p.relative(d.getOpposite())).is(road);
            return gap && (supply.held(i -> i.is(road.asItem())) > 0 || supply.with(i -> i.is(road.asItem())) != null) ? road.defaultBlockState() : null;
        }
        if (isIce(s)) {
            for (Direction d : Direction.values()) if (d != Direction.UP && isWet(level, p.relative(d))) return Blocks.WATER.defaultBlockState();
            return null;
        }
        if (s.is(Blocks.LILY_PAD)) return Blocks.AIR.defaultBlockState();
        if (!(s.is(Blocks.KELP) || s.is(Blocks.KELP_PLANT) || s.is(Blocks.SEAGRASS) || s.is(Blocks.TALL_SEAGRASS))) return null;
        return c.knows(Talent.DEEP_RAKE) || level.getFluidState(p.above()).isEmpty() || level.getFluidState(p.above(2)).isEmpty() ? Blocks.WATER.defaultBlockState() : null;
    }

    private static boolean isWet(ServerLevel level, BlockPos p) { return level.isLoaded(p) && (level.getFluidState(p).is(FluidTags.WATER) || isIce(level.getBlockState(p))); }

    private BlockPos mark = BlockPos.ZERO;

    /** Null when all is as it should be. */
    @Nullable
    CoglingStatus tick(ServerLevel level) {
        if (pause > 0) {
            pause--;
            return CoglingStatus.WORKING;
        }
        if (spot == null) {
            if (c.isFull()) {
                CoglingStatus s = supply.giveBack(CATCH);
                if (s != null) return s;
            }
            if (level.getGameTime() >= restUntil) spot = search(level);
            if (spot == null) return c.isCarrying() && level.getGameTime() < restUntil ? supply.giveBack(CATCH) : null;
        }
        BlockState to = wants(level, spot, mark);
        if (to == null) {
            spot = null;
            return CoglingStatus.WORKING;
        }
        boolean lays = isRoad(to);
        if (lays) {
            CoglingStatus s = supply.fetch(i -> i.is(to.getBlock().asItem()), 8 > supply.held(i -> i.is(to.getBlock().asItem())) ? 1 : 8);
            if (s == CoglingStatus.STUCK || s == CoglingStatus.UNREACHABLE) spot = null;
            if (s != null) return s;
        }
        switch (c.travel().near(spot, CoglingsConfig.TOSS.get())) {
            case MOVING -> { return CoglingStatus.WALKING; }
            case FAILED -> { c.travel().avoid(spot); spot = null; return CoglingStatus.UNREACHABLE; }
            case ARRIVED -> { }
        }
        BlockPos p = spot;
        spot = null;
        pause = PAUSE;
        if (lays) {
            if (!Placing.put(c, level, p, to)) {
                c.travel().avoid(p);
                return CoglingStatus.WORKING;
            }
            c.toss(p, new ItemStack(to.getBlock()), false);
            supply.use(i -> i.is(to.getBlock().asItem()), 1);
        } else {
            BlockState was = level.getBlockState(p);
            if (!level.mayInteract(c.hands(), p) || NeoForge.EVENT_BUS.post(new BlockEvent.BreakEvent(level, p, was, c.hands())).isCanceled()) {
                c.travel().avoid(p);
                return CoglingStatus.WORKING;
            }
            level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, was), p.getX() + 0.5, p.getY() + 0.6, p.getZ() + 0.5, 12, 0.3, 0.3, 0.3, 0.05);
            level.playSound(null, p, was.getSoundType(level, p, c).getBreakSound(), SoundSource.BLOCKS, 0.7F, 0.9F);
            level.setBlock(p, to, Block.UPDATE_ALL);
            c.act(p);
            if (was.is(BlockTags.ICE)) gather(c.knows(Talent.ICE_SAW) ? new ItemStack(Items.ICE) : ItemStack.EMPTY);
            else if (was.is(Blocks.SNOW)) gather(ItemStack.EMPTY);
            else gather(new ItemStack(was.is(Blocks.LILY_PAD) ? Items.LILY_PAD : was.is(Blocks.SEAGRASS) || was.is(Blocks.TALL_SEAGRASS) ? c.knows(Talent.DEEP_RAKE) ? Items.SEAGRASS : Items.AIR : Items.KELP));
            if (c.knows(Talent.MUDLARK) && !was.is(Blocks.SNOW) && c.getRandom().nextInt(FIND) == 0) for (ItemStack s : level.getServer().reloadableRegistries().getLootTable(FINDS).getRandomItems(new LootParams.Builder(level).withParameter(LootContextParams.ORIGIN, Vec3.atCenterOf(p)).create(LootContextParamSets.CHEST))) {
                gather(s);
                level.sendParticles(ParticleTypes.HAPPY_VILLAGER, c.getX(), c.getY() + 0.9, c.getZ(), 6, 0.3, 0.2, 0.3, 0);
            }
        }
        c.service().add(Job.MAINTAIN, 1);
        return CoglingStatus.WORKING;
    }

    /** Only if there is a chest for it. */
    private void gather(ItemStack s) {
        if (!s.isEmpty() && supply.hasStores()) c.pickUp(s);
    }

    @Nullable
    private BlockPos search(ServerLevel level) {
        int low = c.knows(Talent.DEEP_RAKE) ? BOTTOM : DOWN, side = 2 * radius + 1, per = side * side * (low + UP + 1), total = per * work.size();
        for (int n = 0; n < CELLS; n++) {
            if (cursor >= total) {
                cursor = 0;
                if (clean) restUntil = level.getGameTime() + REST;
                clean = true;
                return null;
            }
            int i = cursor % per;
            mark = work.get(cursor / per).pos();
            cursor++;
            BlockPos p = mark.offset(i % side - radius, UP - i / (side * side), i / side % side - radius); // from the top down
            if (wants(level, p, mark) == null || !job.usable(p)) continue;
            clean = false;
            return p;
        }
        return null;
    }

    /** Whoever swims in its water gets along better. */
    void observe(ServerLevel level) {
        if (!c.knows(Talent.DOLPHINS) || c.tickCount % 20 != 0 || c.tension() <= 0) return;
        for (WorkPoint w : work) {
            AABB area = new AABB(w.pos()).inflate(radius, DOWN + UP, radius);
            for (Player p : level.getEntitiesOfClass(Player.class, area, p -> p.isInWater() && !p.isSpectator() && Cogling.isFriend(level, c.getOwnerUUID(), p))) p.addEffect(new MobEffectInstance(MobEffects.DOLPHINS_GRACE, GRACE, 0, true, false));
            for (Cogling m : level.getEntitiesOfClass(Cogling.class, area, m -> m != c && m.isInWater() && java.util.Objects.equals(m.getOwnerUUID(), c.getOwnerUUID()))) m.pace().spurt(GRACE);
        }
    }
}
