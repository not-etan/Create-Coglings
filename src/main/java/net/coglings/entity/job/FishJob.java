package net.coglings.entity.job;

import java.util.List;
import javax.annotation.Nullable;
import net.coglings.CoglingsConfig;
import net.coglings.Specialty;
import net.coglings.Talent;
import net.coglings.card.Job;
import net.coglings.card.WorkCard;
import net.coglings.card.WorkPoint;
import net.coglings.compat.Tide;
import net.coglings.entity.Claims;
import net.coglings.entity.Cogling;
import net.coglings.entity.CoglingStatus;
import net.coglings.entity.ItemPort;
import net.coglings.entity.Travel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.FluidTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.Item;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.projectile.FishingHook;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.loot.BuiltInLootTables;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.level.storage.loot.parameters.LootContextParamSets;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.common.Tags;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.event.entity.player.ItemFishedEvent;

/** Fishes with a rod from the marked place. It is patient, but not very good at it: most fish get away, so that nets and farms are still worth building. */
public class FishJob extends WorkJob {
    private static final int BITE = 12, TRIES = 12, MOST_TRIES = 96, FAR = 12, PATIENCE = 4, ENOUGH = 4;
    /** The water it has cast into. Always where it is in the world, also from a ship. */
    @Nullable private BlockPos spot;
    private int wait, biting, rest, tries, mark, casts, caught;
    private boolean delivering, dry, up;

    public FishJob(Cogling c, WorkCard card) {
        super(c, card);
    }

    public static boolean isRod(ItemStack s) { return s.is(Tags.Items.TOOLS_FISHING_ROD); }

    @Override
    public void interrupt() {
        super.interrupt();
        reel();
        tries = 0;
        up = false;
    }

    @Override public boolean isUp() { return up; }

    /** What is too far from its seat it gets up for, unless the ship is in such a state that nobody walks about. */
    @Override
    protected Travel.Result reach(WorkPoint p) {
        if (c.mayStandUp() && !c.travel().inReach(p.pos())) {
            up = true;
            c.stopRiding();
            return Travel.Result.MOVING;
        }
        return super.reach(p);
    }

    /** Out of the water, with or without a catch. */
    private void reel() {
        if (spot != null) Claims.release(c.level(), spot, c.getUUID());
        spot = null;
        biting = 0;
        c.showBobber(null);
    }

    @Override
    public CoglingStatus tick() {
        if (delivering && c.isCarrying()) return deliver();
        delivering = false;
        if (work.isEmpty()) return CoglingStatus.NOTHING;
        ServerLevel level = (ServerLevel) c.level();
        if (isRod(c.tool())) up = false; // back to its seat
        if (spot != null) return fish(level);
        if (!allowed()) {
            delivering = c.isCarrying() && !deposits.isEmpty();
            return delivering ? deliver() : unreachableOr(CoglingStatus.WATCHING);
        }
        if (!isRod(c.tool())) return fetchRod();
        if (rest > 0) {
            rest--;
            return unreachableOr(dry ? CoglingStatus.DRY : CoglingStatus.FISHING);
        }
        WorkPoint p = work.get(mark % work.size());
        if (!usable(p.pos())) {
            mark++;
            rest = 20;
            return unreachableOr(CoglingStatus.NOTHING);
        }
        if (!c.isPassenger()) switch (c.travel().to(p.pos())) {
            case MOVING -> { return CoglingStatus.WALKING; }
            case FAILED -> { mark++; rest = 40; return CoglingStatus.UNREACHABLE; }
            case ARRIVED -> { }
        }
        BlockPos water = c.isAfloat() ? null : look(level);
        if (water == null) {
            tries += TRIES;
            if (tries < MOST_TRIES && !c.isAfloat()) return CoglingStatus.WORKING;
            tries = 0;
            if (!c.isPassenger() && !c.isAfloat() && c.knows(Talent.ICE_HOLE) && cutIce(level)) return CoglingStatus.WORKING;
            dry = true;
            mark++;
            rest = 100;
            return CoglingStatus.DRY;
        }
        cast(level, water);
        return CoglingStatus.FISHING;
    }

    // ------------------------------------------------------------------------------------------------ the water

    /** A random look around: open water in sight, with nobody else's float in it. */
    @Nullable
    private BlockPos look(ServerLevel level) {
        if (lucky != null && isWater(level, lucky) && hasRoom(level, lucky) && Claims.isFree(level, lucky, c.getUUID()) && lucky.distToCenterSqr(c.position()) < FAR * FAR) return lucky;
        lucky = null;
        RandomSource r = c.getRandom();
        int most = Mth.clamp(card.radius(), 3, FAR - 3);
        Vec3 eye = c.getEyePosition();
        for (int i = 0; i < TRIES; i++) {
            double way = 2 + r.nextDouble() * (most - 1.5), turn = r.nextDouble() * Mth.TWO_PI;
            BlockPos.MutableBlockPos p = BlockPos.containing(c.getX() + way * Math.cos(turn), c.getY() + 1, c.getZ() + way * Math.sin(turn)).mutable();
            if (!ticking(p)) continue;
            for (int down = 0; down < 8 && level.getBlockState(p).isAir(); down++) p.move(0, -1, 0);
            if (!isWater(level, p) || !hasRoom(level, p) || !Claims.isFree(level, p, c.getUUID()) || !level.mayInteract(c.hands(), p)) continue;
            if (isClear(level, eye, top(p)) || tries >= MOST_TRIES / 2 && isLobbed(level, eye, top(p))) return p.immutable();
        }
        return null;
    }

    private boolean isClear(ServerLevel level, Vec3 from, Vec3 to) {
        return level.clip(new ClipContext(from, to, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, c)).getType() == HitResult.Type.MISS;
    }

    /** In a high arc, over the railing and the edge of the deck. */
    private boolean isLobbed(ServerLevel level, Vec3 from, Vec3 to) {
        Vec3 up = from.add(0, 1.5, 0), over = new Vec3(Mth.lerp(0.75, from.x, to.x), up.y + 0.5, Mth.lerp(0.75, from.z, to.z));
        return isClear(level, from, up) && isClear(level, up, over) && isClear(level, over, to);
    }

    private static boolean isWater(ServerLevel level, BlockPos p) {
        BlockState s = level.getBlockState(p);
        return s.getFluidState().is(FluidTags.WATER) && s.getFluidState().isSource() && s.getCollisionShape(level, p).isEmpty() && level.getBlockState(p.above()).isAir();
    }

    /** A bucketful in a hole is no fishing water. */
    private boolean hasRoom(ServerLevel level, BlockPos p) {
        boolean ice = c.knows(Talent.ICE_HOLE); // the lake goes on under it
        int n = 0;
        for (BlockPos q : BlockPos.betweenClosed(p.offset(-1, -1, -1), p.offset(1, 0, 1))) if (level.getFluidState(q).is(FluidTags.WATER) || ice && level.getBlockState(q).is(Blocks.ICE)) n++;
        return n >= 12;
    }

    /** As the game itself has it: water all around and nothing above. Only there is treasure to be had. */
    private static boolean isOpen(ServerLevel level, BlockPos p) {
        for (BlockPos q : BlockPos.betweenClosed(p.offset(-2, -1, -2), p.offset(2, 2, 2))) {
            BlockState s = level.getBlockState(q);
            if (q.getY() <= p.getY() ? !s.getFluidState().is(FluidTags.WATER) || !s.getFluidState().isSource() || !s.getCollisionShape(level, q).isEmpty() : !s.isAir() && !s.is(net.minecraft.world.level.block.Blocks.LILY_PAD)) return false;
        }
        return true;
    }

    private static Vec3 top(BlockPos p) { return new Vec3(p.getX() + 0.5, p.getY() + 0.9, p.getZ() + 0.5); }

    // ------------------------------------------------------------------------------------------------ fishing

    private void cast(ServerLevel level, BlockPos water) {
        spot = water;
        dry = false;
        tries = 0;
        Claims.claim(level, water, c.getUUID());
        c.faceTo(top(water));
        c.fling();
        c.spend(CoglingsConfig.ACTION_COST.get());
        level.playSound(null, c.blockPosition(), SoundEvents.FISHING_BOBBER_THROW, SoundSource.NEUTRAL, 0.4F, 0.4F / (level.random.nextFloat() * 0.4F + 0.8F));
        c.showBobber(water);
        double time = 20 * CoglingsConfig.FISH_SECONDS.get() * (0.5 + level.random.nextDouble());
        time = Math.max(time / 2, time - 20 * EnchantmentHelper.getFishingTimeReduction(level, c.tool(), c.hands())); // Lure is made for shorter waits than these
        if (level.isRainingAt(water.above())) time *= 0.8;
        if (hasNet()) time *= NET_WAIT;
        if (isStirred(level, water)) {
            time *= STIRRED;
            level.sendParticles(ParticleTypes.FISHING, water.getX() + 0.5, water.getY() + 1, water.getZ() + 0.5, 10, 1.2, 0, 1.2, 0.05);
        }
        wait = Math.max(60, (int) time);
        if (left > 0) wait = Math.max(20, wait - (int) Math.min(wait, level.getGameTime() - left)); // the net has been fishing all the while
        left = 0;
        hot = water.equals(lucky);
        lucky = null;
    }

    /** CHUM: somebody has thrown bait into this water, and that helps everyone with a line in it. */
    private static boolean isStirred(ServerLevel level, BlockPos water) {
        return !level.getEntitiesOfClass(Cogling.class, new net.minecraft.world.phys.AABB(water).inflate(STIRS), o -> o.knows(Talent.CHUM) && o.shownJob() == Job.FISH && !o.isPaused()).isEmpty();
    }

    private CoglingStatus fish(ServerLevel level) {
        if (!isRod(c.tool()) || !isWater(level, spot) || c.distanceToSqr(top(spot)) > FAR * FAR || c.isAfloat()) { // its ship has moved on, or somebody has drained the pond
            reel();
            rest = 20;
            return CoglingStatus.FISHING;
        }
        Claims.claim(level, spot, c.getUUID());
        c.faceTo(top(spot));
        Vec3 at = top(spot);
        if (biting > 0) {
            if (--biting == 0) pull(level, at);
            return CoglingStatus.FISHING;
        }
        if (--wait <= 0) {
            biting = BITE;
            c.bite();
            level.playSound(null, spot, SoundEvents.FISHING_BOBBER_SPLASH, SoundSource.NEUTRAL, 0.2F, 1F + (level.random.nextFloat() - level.random.nextFloat()) * 0.4F);
            level.sendParticles(ParticleTypes.BUBBLE, at.x, at.y, at.z, 6, 0.15, 0, 0.15, 0.2);
            level.sendParticles(ParticleTypes.FISHING, at.x, at.y, at.z, 6, 0.15, 0, 0.15, 0.2);
        } else if (wait < 30) { // something comes nearer
            double turn = (spot.hashCode() + casts) * 2.4, way = wait * 0.1;
            level.sendParticles(ParticleTypes.FISHING, at.x + way * Math.cos(turn), at.y + 0.1, at.z + way * Math.sin(turn), 0, 0.01, 0.01, 0.01, 1);
        }
        return CoglingStatus.FISHING;
    }

    private void pull(ServerLevel level, Vec3 at) {
        BlockPos from = spot;
        c.fling();
        c.spend(CoglingsConfig.ACTION_COST.get());
        level.playSound(null, c.blockPosition(), SoundEvents.FISHING_BOBBER_RETRIEVE, SoundSource.NEUTRAL, 0.5F, 0.4F / (level.random.nextFloat() * 0.4F + 0.8F));
        if (hasNet() || level.random.nextDouble() < CoglingsConfig.FISH_CHANCE.get()) land(level, from, at);
        else level.sendParticles(ParticleTypes.SPLASH, at.x, at.y + 0.1, at.z, 5, 0.2, 0, 0.2, 0);
        reel();
        rest = 20 + level.random.nextInt(20);
        if (++casts % PATIENCE == 0) mark++; // with several marks it tries its luck at each
    }

    /** The hook as other mods expect to see it. It never gets into the world. */
    private static final class Hook extends FishingHook {
        private final boolean open;

        Hook(ServerLevel level, FakePlayer hands, Vec3 at, boolean open) {
            super(EntityType.FISHING_BOBBER, level);
            this.open = open;
            setOwner(hands);
            setPos(at);
        }

        @Override public boolean isOpenWaterFishing() { return open; }
    }

    // ------------------------------------------------------------------------------------------------ with something else on its line

    private static final double NET_WAIT = 1.5, TREASURE = 0.15, WARMER = 0.03, AGAIN = 0.2, STIRRED = 0.7;
    private static final int STIRS = 12, EXTRA_EVERY = 3;
    private static final TagKey<Item> IN_THE_NET = TagKey.create(net.minecraft.core.registries.Registries.ITEM, net.coglings.Coglings.id("in_the_net")), MAGNETIC = TagKey.create(net.minecraft.core.registries.Registries.ITEM, net.coglings.Coglings.id("magnetic"));
    /** How many pieces of junk since the last treasure, where that one came up, and when it left its net in the water. */
    private int junk;
    @Nullable private BlockPos lucky;
    private long left;
    private boolean hot;
    private static final int CHEST_ONE_IN = 100;
    private int hauls, extra;

    private void also(List<ItemStack> got, TagKey<Item> what, int n) { net.minecraft.core.registries.BuiltInRegistries.ITEM.getTag(what).flatMap(t -> t.getRandomElement(c.getRandom())).ifPresent(i -> got.add(new ItemStack(i, n))); }

    private boolean hasNet() { return c.is(Specialty.FISHING_NET); }
    private boolean hasHook() { return c.is(Specialty.SALVAGE_HOOK); }

    /** Worn-out boots and rods are only good for what they were made from. */
    private static List<ItemStack> apart(List<ItemStack> got) {
        List<ItemStack> l = new java.util.ArrayList<>();
        for (ItemStack s : got) {
            if (s.isEnchanted() || !s.is(Items.LEATHER_BOOTS) && !isRod(s)) { l.add(s); continue; }
            if (s.is(Items.LEATHER_BOOTS)) l.add(new ItemStack(Items.LEATHER));
            else {
                l.add(new ItemStack(Items.STICK, 2));
                l.add(new ItemStack(Items.STRING));
            }
        }
        return l;
    }

    /** Ice over water that is deep enough, near its mark. */
    @Nullable
    private BlockPos ice(ServerLevel level) {
        BlockPos.MutableBlockPos p = new BlockPos.MutableBlockPos();
        for (int i = 0; i < 2 * TRIES; i++) {
            p.set(c.getBlockX() + c.getRandom().nextInt(9) - 4, c.getBlockY() + 1, c.getBlockZ() + c.getRandom().nextInt(9) - 4);
            for (int down = 0; down < 5 && level.getBlockState(p).isAir(); down++) p.move(0, -1, 0);
            if (p.distManhattan(c.blockPosition()) < 3 || !level.getBlockState(p).is(Blocks.ICE) || !ticking(p) || !level.getFluidState(p.below()).isSource() || !level.getFluidState(p.below(2)).is(FluidTags.WATER) || !level.mayInteract(c.hands(), p)) continue;
            return p.immutable();
        }
        return null;
    }

    /** One block of it, and there is its fishing hole. */
    private boolean cutIce(ServerLevel level) {
        BlockPos p = ice(level);
        if (p == null) return false;
        com.simibubi.create.foundation.utility.BlockHelper.destroyBlockAs(level, p, c.hands(), ItemStack.EMPTY, 1F, s -> { });
        if (level.getBlockState(p).is(Blocks.ICE)) return false; // a protection mod said no
        level.setBlockAndUpdate(p, Blocks.WATER.defaultBlockState());
        c.act(p);
        return true;
    }

    private void land(ServerLevel level, BlockPos from, Vec3 at) {
        ItemStack rod = c.tool();
        FakePlayer hands = c.hands();
        int luck = EnchantmentHelper.getFishingLuckBonus(level, rod, hands), wear = 1;
        List<ItemStack> got = hasNet() || hasHook() ? null : Tide.fish(level, hands, rod, at, luck);
        boolean open = isOpen(level, from), chest = false;
        Hook hook = new Hook(level, hands, at, open);
        try {
            if (got == null) {
                LootParams with = new LootParams.Builder(level).withParameter(LootContextParams.ORIGIN, at).withParameter(LootContextParams.TOOL, rod).withParameter(LootContextParams.THIS_ENTITY, hook).withLuck(luck).create(LootContextParamSets.FISHING);
                var table = BuiltInLootTables.FISHING;
                if (hasNet()) table = BuiltInLootTables.FISHING_FISH;
                else if (hasHook()) {
                    double chance = TREASURE + 0.02 * luck + (c.knows(Talent.GETTING_WARMER) ? WARMER * junk : 0) + (hot ? AGAIN : 0);
                    boolean treasure = open && level.random.nextDouble() < chance;
                    table = treasure ? BuiltInLootTables.FISHING_TREASURE : BuiltInLootTables.FISHING_JUNK;
                    junk = treasure ? 0 : junk + (open ? 1 : 0);
                    if (treasure && c.knows(Talent.SAME_SPOT)) lucky = from;
                }
                got = new java.util.ArrayList<>(level.getServer().reloadableRegistries().getLootTable(table).getRandomItems(with));
                if (hasNet() && c.knows(Talent.FULL_NET) && hauls++ % 2 == 0) got.addAll(level.getServer().reloadableRegistries().getLootTable(table).getRandomItems(with));
                if (c.knows(Talent.FINE_MESH) && ++extra % EXTRA_EVERY == 0) also(got, IN_THE_NET, 1);
                if (c.knows(Talent.MAGNET) && ++extra % EXTRA_EVERY == 0) also(got, MAGNETIC, 1 + level.random.nextInt(3));
                if (hasHook() && open && c.knows(Talent.SUNKEN_CHEST) && level.random.nextInt(CHEST_ONE_IN) == 0) {
                    chest = true;
                    got = new java.util.ArrayList<>(level.getServer().reloadableRegistries().getLootTable(BuiltInLootTables.SHIPWRECK_SUPPLY).getRandomItems(new LootParams.Builder(level).withParameter(LootContextParams.ORIGIN, at).create(LootContextParamSets.CHEST)));
                }
                if (hasHook() && c.knows(Talent.TAKE_APART)) got = apart(got);
            }
            ItemFishedEvent e = new ItemFishedEvent(got, 1, hook);
            NeoForge.EVENT_BUS.post(e);
            wear = e.getRodDamage();
            if (e.isCanceled()) got = List.of();
        } catch (RuntimeException e) { // written for real players only
            net.coglings.Coglings.LOG.warn("Another mod doesn't like it when a Cogling fishes", e);
            if (got == null) got = List.of();
        } finally {
            hands.fishing = null;
            hook.discard();
        }
        boolean any = false;
        for (ItemStack s : got) {
            if (s.isEmpty()) continue;
            if (!any) c.toss(from, s, true);
            any = true;
            ItemStack left = deposits.isEmpty() ? s : c.pickUp(s.copy());
            if (!left.isEmpty()) c.spawnAtLocation(left);
        }
        rod.hurtAndBreak(wear, c, EquipmentSlot.MAINHAND);
        if (!any) return;
        if (hasNet()) c.award("step/net");
        if (hasHook()) {
            level.playSound(null, c.blockPosition(), SoundEvents.CHAIN_PLACE, SoundSource.NEUTRAL, 0.6F, 1.1F);
            c.award("step/salvage");
        }
        c.service().add(Job.FISH, 1);
        c.award("fisher");
        if (deposits.isEmpty() || !c.isCarrying()) return;
        boolean room = false; // most catches don't go on one pile
        for (ItemStack s : c.load().getItems()) room |= s.isEmpty();
        delivering = !room || c.isFull() || ++caught >= ENOUGH;
        if (delivering) caught = 0;
        if (delivering && c.knows(Talent.SET_NET)) left = level.getGameTime();
    }

    // ------------------------------------------------------------------------------------------------ the rod

    /** When its rod has broken, one that it has just fished out of the water will do, or one from where its catch goes. */
    private CoglingStatus fetchRod() {
        for (int i = 0; i < c.load().getContainerSize(); i++) if (isRod(c.load().getItem(i))) {
            take(c.load().removeItemNoUpdate(i));
            c.loadChanged();
            return CoglingStatus.WORKING;
        }
        boolean looks = rest <= 0;
        rest = looks ? 40 : rest - 1;
        if (looks) for (WorkPoint p : deposits) if (usable(p.pos()) && c.port(p) instanceof ItemPort port) for (int i = 0; i < port.slots(); i++) if (isRod(port.peek(i, 1))) {
            switch (reach(p)) {
                case MOVING -> { rest = 0; return CoglingStatus.WALKING; }
                case FAILED -> { rest = 100; return CoglingStatus.UNREACHABLE; }
                case ARRIVED -> { }
            }
            ItemStack got = port.take(i, 1);
            if (got.isEmpty()) continue;
            take(got);
            rest = 0;
            handle(p, got, true);
            return CoglingStatus.WORKING;
        }
        delivering = c.isCarrying() && !deposits.isEmpty();
        up = delivering;
        return unreachableOr(CoglingStatus.NO_ROD);
    }

    private void take(ItemStack rod) {
        ItemStack old = c.tool();
        c.setTool(rod);
        if (!old.isEmpty()) c.spawnAtLocation(old);
    }
}
