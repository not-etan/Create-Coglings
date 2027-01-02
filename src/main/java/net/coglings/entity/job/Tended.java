package net.coglings.entity.job;

import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.WeakHashMap;
import net.coglings.entity.Cogling;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.entity.animal.Animal;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.BonemealableBlock;
import net.minecraft.world.level.block.CocoaBlock;
import net.minecraft.world.level.block.CropBlock;
import net.minecraft.world.level.block.NetherWartBlock;
import net.minecraft.world.level.block.StemBlock;
import net.minecraft.world.level.block.SweetBerryBushBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.level.storage.loot.parameters.LootContextParamSets;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;

/** What one specialist leaves behind in a field or a pasture for the next to profit from. Each of these counts once, however many see to it. */
public final class Tended {
    private Tended() {}

    private static final int MOST = 4096;
    /** Plants that had well rotted compost: whoever harvests them gets one more. Forgotten when the world is closed. */
    private static final Map<ServerLevel, LongOpenHashSet> FED = new WeakHashMap<>();
    /** Animals that may have young again sooner, and until when they can't be helped again. */
    private static final Map<Animal, Long> HELPED = new WeakHashMap<>();
    /** Raised on the bottle by somebody who knows how: it gives more all its life. And one that finds its way home. */
    public static final String RAISED = "create_coglings.well_raised", HOMEBODY = "create_coglings.homebody";

    private static final int CREW = 10, ASK_EVERY = 40;
    private record Asked(long when, java.util.List<Cogling> mates) {}
    private static final Map<Cogling, Asked> ASKED = new WeakHashMap<>();

    /** Others of its own crew in the same field: what they can do is good for the field, not only for the plants that they see to themselves. */
    static java.util.List<Cogling> mates(Cogling c) {
        long now = c.level().getGameTime();
        Asked a = ASKED.get(c);
        if (a == null || now - a.when >= ASK_EVERY || now < a.when) ASKED.put(c, a = new Asked(now, c.level().getEntitiesOfClass(Cogling.class, c.getBoundingBox().inflate(CREW, 3, CREW), o -> o != c && (o.is(net.coglings.Specialty.SEED_DRILL) || o.is(net.coglings.Specialty.COMPOST_DRUM)) && java.util.Objects.equals(o.getOwnerUUID(), c.getOwnerUUID()))));
        return a.mates;
    }

    /** By itself or with the help of a mate. */
    static boolean knows(Cogling c, net.coglings.Talent t) {
        if (c.knows(t)) return true;
        for (Cogling o : mates(c)) if (o.isAlive() && !o.isPaused() && o.tension() > 0 && o.knows(t)) return true;
        return false;
    }

    static boolean grows(BlockState s) {
        return s.getBlock() instanceof CropBlock || s.getBlock() instanceof StemBlock || s.getBlock() instanceof NetherWartBlock || s.getBlock() instanceof CocoaBlock || s.getBlock() instanceof SweetBerryBushBlock || s.is(BlockTags.SAPLINGS);
    }

    /** The same as if the game had come past this plant once more. What decides is still the soil, the light and its neighbours. */
    static boolean nudge(ServerLevel level, BlockPos p) {
        BlockState s = level.getBlockState(p);
        if (!grows(s) || !s.isRandomlyTicking() || s.getBlock() instanceof BonemealableBlock b && !(s.getBlock() instanceof NetherWartBlock) && !b.isValidBonemealTarget(level, p, s)) return false;
        s.randomTick(level, p, level.random);
        return true;
    }

    /** Water for a plant and the eight around it. */
    static void water(ServerLevel level, BlockPos at) { water(level, at, 1); }

    /** What a mate has planted only gets a little of it. */
    static void water(ServerLevel level, BlockPos at, int wide) {
        for (BlockPos p : BlockPos.betweenClosed(at.offset(-wide, 0, -wide), at.offset(wide, 0, wide))) nudge(level, p);
        level.sendParticles(ParticleTypes.SPLASH, at.getX() + 0.5, at.getY() + 0.3, at.getZ() + 0.5, 12, 0.7, 0.1, 0.7, 0);
    }

    /** The same plant, but already on its way. */
    static BlockState sprouted(BlockState s) {
        if (s.getBlock() instanceof CropBlock crop && crop.getMaxAge() > 1) {
            int age = Math.min(crop.getMaxAge() - 1, Math.max(1, crop.getMaxAge() * 2 / 7));
            BlockState up = crop.getStateForAge(age);
            return crop.getAge(s) < age && up.is(crop) ? up : s;
        }
        if (s.getBlock() instanceof NetherWartBlock && s.getValue(NetherWartBlock.AGE) == 0) return s.setValue(NetherWartBlock.AGE, 1);
        return s.is(BlockTags.SAPLINGS) && s.hasProperty(BlockStateProperties.STAGE) ? s.setValue(BlockStateProperties.STAGE, 1) : s;
    }

    static void fed(ServerLevel level, BlockPos p) {
        LongOpenHashSet l = FED.computeIfAbsent(level, k -> new LongOpenHashSet());
        if (l.size() >= MOST) l.clear();
        l.add(p.asLong());
    }

    /** Only once for each time it was fed. */
    static boolean wasFed(ServerLevel level, BlockPos p) {
        LongOpenHashSet l = FED.get(level);
        return l != null && l.remove(p.asLong());
    }

    static boolean canRest(Animal a) { return a.getAge() > 600 && HELPED.getOrDefault(a, 0L) < a.level().getGameTime(); }

    /** Half the time that it still needs until it may have young again. */
    static void rested(Animal a) {
        HELPED.put(a, a.level().getGameTime() + a.getAge());
        a.setAge(a.getAge() / 2);
        if (a.level() instanceof ServerLevel l) l.sendParticles(ParticleTypes.HAPPY_VILLAGER, a.getX(), a.getY() + a.getBbHeight(), a.getZ(), 4, 0.25, 0.2, 0.25, 0);
    }

    /** One more of each thing that somebody well raised leaves behind: only what grew on it, and not what it had in its bags. */
    public static void drops(net.neoforged.neoforge.event.entity.living.LivingDropsEvent e) {
        if (!(e.getEntity() instanceof Animal a) || e.getDrops().isEmpty() || !(a.level() instanceof ServerLevel) || a.isBaby() || !a.getTags().contains(RAISED)) return;
        ServerLevel level = (ServerLevel) a.level();
        var p = new LootParams.Builder(level).withParameter(LootContextParams.THIS_ENTITY, a).withParameter(LootContextParams.ORIGIN, a.position()).withParameter(LootContextParams.DAMAGE_SOURCE, e.getSource())
            .withOptionalParameter(LootContextParams.ATTACKING_ENTITY, e.getSource().getEntity()).withOptionalParameter(LootContextParams.DIRECT_ATTACKING_ENTITY, e.getSource().getDirectEntity()).create(LootContextParamSets.ENTITY);
        Set<Item> had = new HashSet<>();
        for (ItemStack s : level.getServer().reloadableRegistries().getLootTable(a.getLootTable()).getRandomItems(p)) if (s.isStackable() && had.add(s.getItem())) e.getDrops().add(new ItemEntity(level, a.getX(), a.getY(), a.getZ(), s.copyWithCount(1)));
    }
}
