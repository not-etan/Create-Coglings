package net.coglings.entity.job;

import com.simibubi.create.AllBlocks;
import com.simibubi.create.AllItems;
import java.util.List;
import java.util.Objects;
import javax.annotation.Nullable;
import net.coglings.Specialty;
import net.coglings.Talent;
import net.coglings.card.Job;
import net.coglings.card.WorkPoint;
import net.coglings.entity.Cogling;
import net.coglings.entity.CoglingStatus;
import net.coglings.entity.ItemPort;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.ExperienceOrb;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.EnchantmentEffectComponents;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.world.phys.Vec3;

/** A sweeper with a Nugget Jar: experience that nobody picks up goes into the jar, and comes out as Create's experience nuggets. */
final class Gleaner {
    /** What a nugget is worth in Create, how many make a block, and how long an orb lies around before it counts as litter. */
    static final int POINTS = 3, BLOCK = 9;
    private static final int LITTER = 100, FILL = 20, ASK = 100;
    private static final double PULL = 4, CLOSE = 1.3, NEAR = 8, MATES = 16;
    private final Cogling c;
    private final GatherJob job;
    private int jar, swing, ask;
    @Nullable private WorkPoint bottles;

    Gleaner(Cogling c, GatherJob job) {
        this.c = c;
        this.job = job;
    }

    boolean isWorn() { return c.is(Specialty.NUGGET_JAR); }

    void save(CompoundTag t) { if (jar > 0) t.putInt("Jar", jar); }
    void load(CompoundTag t) { jar = t.getInt("Jar"); }

    static ItemStack nugget() { return new ItemStack(AllItems.EXP_NUGGET.get()); }

    /** Long enough on the ground that nobody is waiting for it. */
    boolean isLitter(ExperienceOrb o) { return isWorn() && o.tickCount >= LITTER; }

    /** An orb may stand for several that have run together, and only its save data says for how many. */
    private static int points(ExperienceOrb o) {
        CompoundTag t = new CompoundTag();
        o.addAdditionalSaveData(t);
        return o.getValue() * Math.max(1, t.getInt("Count"));
    }

    void sweep(ExperienceOrb o) {
        int n = points(o);
        o.discard();
        c.level().playSound(null, c.blockPosition(), SoundEvents.EXPERIENCE_ORB_PICKUP, SoundSource.NEUTRAL, 0.15F, 0.9F + 0.4F * c.getRandom().nextFloat());
        if (c.knows(Talent.MENDS_TOOLS)) n = mend(n);
        jar += n;
        pour();
    }

    /** Full nuggets out of the jar. What is left over stays in it. */
    private void pour() {
        int n = Math.min(jar / POINTS, c.roomFor(nugget()));
        if (n <= 0) return;
        c.pickUp(nugget().copyWithCount(n));
        jar -= n * POINTS;
        c.service().add(Job.GATHER, n);
        if (!c.knows(Talent.NEAT_BLOCKS)) return;
        ItemStack block = AllBlocks.EXPERIENCE_BLOCK.asStack();
        while (count(c) >= BLOCK && job.findDeposit(block, null) != null) {
            use(BLOCK);
            ItemStack over = c.pickUp(block.copy());
            if (!over.isEmpty()) c.spawnAtLocation(over);
            c.level().playSound(null, c.blockPosition(), SoundEvents.AMETHYST_BLOCK_PLACE, SoundSource.NEUTRAL, 0.6F, 1.2F);
        }
    }

    private static int count(Cogling c) { return c.load().countItem(AllItems.EXP_NUGGET.get()); }

    private void use(int n) {
        c.load().removeItemType(AllItems.EXP_NUGGET.get(), n);
        c.loadChanged();
    }

    /** Mates' tools first. One with Mending gets twice as much out of it, as with a player. */
    private int mend(int points) {
        if (!(c.level() instanceof ServerLevel level)) return points;
        for (Cogling m : level.getEntitiesOfClass(Cogling.class, c.getBoundingBox().inflate(MATES, MATES / 2, MATES), m -> m.isAlive() && Objects.equals(m.getOwnerUUID(), c.getOwnerUUID()) && m.tool().isDamaged())) {
            if (points <= 0) break;
            ItemStack t = m.tool();
            int each = EnchantmentHelper.has(t, EnchantmentEffectComponents.REPAIR_WITH_XP) ? 2 : 1, used = Math.min(points, (t.getDamageValue() + each - 1) / each);
            t.setDamageValue(Math.max(0, t.getDamageValue() - used * each));
            points -= used;
            stream(level, m.position().add(0, 0.6, 0));
        }
        return points;
    }

    /** Green sparks from the jar to somebody. */
    private void stream(ServerLevel level, Vec3 to) {
        Vec3 from = c.position().add(0, 0.5, 0), way = to.subtract(from);
        int n = Math.clamp((int) (way.length() * 2), 2, 24);
        for (int i = 1; i <= n; i++) level.sendParticles(ParticleTypes.HAPPY_VILLAGER, from.x + way.x * i / n, from.y + way.y * i / n, from.z + way.z * i / n, 1, 0.05, 0.05, 0.05, 0);
    }

    /** Every tick: what lies near it slides along, and its owner gets the experience. */
    void tick() {
        if (!isWorn() || !(c.level() instanceof ServerLevel level) || c.tension() <= 0) return;
        if (c.knows(Talent.FOR_YOU) && c.tickCount % 20 == 0 && jar + count(c) * POINTS > 0 && c.getOwner() instanceof ServerPlayer p && !p.isSpectator() && p.isAlive() && p.level() == level && p.distanceToSqr(c) < NEAR * NEAR) {
            int n = count(c), points = jar + n * POINTS;
            use(n);
            jar = 0;
            stream(level, p.position().add(0, 1, 0));
            ExperienceOrb.award(level, p.position(), points);
        }
        if (!c.knows(Talent.DRAWS_IN) || c.isFull() || c.isAtDock() || c.tickCount % 2 != 0) return;
        List<Entity> near = level.getEntities(c, c.getBoundingBox().inflate(PULL, 1.5, PULL), e -> job.wanted(e) && job.isInArea(e));
        for (Entity e : near) {
            Vec3 way = c.position().add(0, 0.3, 0).subtract(e.position());
            double d = way.length();
            if (d > PULL) continue;
            if (d < CLOSE) {
                if (job.wanted(e)) job.take(e);
            } else if (e.getDeltaMovement().lengthSqr() < 0.16) {
                e.setDeltaMovement(way.scale(0.22 / d).add(0, e.onGround() ? 0.06 : 0, 0));
                e.hasImpulse = true;
            }
        }
    }

    /** With nothing to sweep it fills Glass Bottles from the nuggets in the same inventory. Null when there are none. */
    @Nullable
    CoglingStatus idle() {
        if (!c.knows(Talent.BOTTLES)) return null;
        if (bottles == null) {
            if (ask-- > 0) return null;
            ask = ASK;
            for (WorkPoint p : job.deposits) if (job.usable(p.pos()) && c.port(p) instanceof ItemPort port && has(port, Items.GLASS_BOTTLE.getDefaultInstance(), 1) && has(port, nugget(), POINTS) && port.insert(new ItemStack(Items.EXPERIENCE_BOTTLE), true).isEmpty()) bottles = p;
            if (bottles == null) return null;
            swing = 0;
        }
        switch (c.travel().to(bottles.pos())) {
            case MOVING -> { return CoglingStatus.WALKING; }
            case FAILED -> { bottles = null; return CoglingStatus.UNREACHABLE; }
            case ARRIVED -> { }
        }
        if (++swing % FILL != 0) return CoglingStatus.WORKING;
        if (!(c.port(bottles) instanceof ItemPort port) || !has(port, Items.GLASS_BOTTLE.getDefaultInstance(), 1) || !has(port, nugget(), POINTS) || !port.insert(new ItemStack(Items.EXPERIENCE_BOTTLE), true).isEmpty()) {
            bottles = null;
            return CoglingStatus.WORKING;
        }
        take(port, Items.GLASS_BOTTLE.getDefaultInstance(), 1);
        take(port, nugget(), POINTS);
        ItemStack over = port.insert(new ItemStack(Items.EXPERIENCE_BOTTLE), false);
        if (!over.isEmpty()) c.spawnAtLocation(over);
        c.act(bottles.pos());
        c.level().playSound(null, c.blockPosition(), SoundEvents.BOTTLE_FILL, SoundSource.NEUTRAL, 0.6F, 1.2F);
        return CoglingStatus.WORKING;
    }

    void forget() { bottles = null; }

    private static boolean has(ItemPort port, ItemStack what, int n) { return WorkJob.count(port, what, n) >= n; }

    private static void take(ItemPort port, ItemStack what, int n) {
        for (int k = 0; k < port.slots() && n > 0; k++) if (ItemStack.isSameItemSameComponents(port.peek(k, 1), what)) n -= port.take(k, n).getCount();
    }
}
