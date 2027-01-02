package net.coglings.entity.job;

import com.simibubi.create.AllDataComponents;
import com.simibubi.create.content.equipment.armor.BacktankBlockEntity;
import com.simibubi.create.content.equipment.armor.BacktankItem;
import com.simibubi.create.content.equipment.armor.BacktankUtil;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import javax.annotation.Nullable;
import net.coglings.CoglingsConfig;
import net.coglings.Specialty;
import net.coglings.Talent;
import net.coglings.card.WorkPoint;
import net.coglings.entity.Cogling;
import net.coglings.entity.CoglingStatus;
import net.coglings.ships.Ships;
import net.minecraft.core.BlockPos;
import net.minecraft.core.SectionPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.phys.AABB;

/**
 * Brings air to divers. A swimming mechanic takes some along from a Backtank that stands in its area, and hurries to any player there who is running out of breath, or whose own Backtank is less than half full.
 */
final class Breath {
    /** A full breath lasts as long as this much air from a tank. */
    private static final int BREATH = 15, SOME = 60, CARRY = 300, LOOK_EVERY = 10, TANKS_EVERY = 100, MISSED = 200, PATIENCE = 600;
    private static final double REACH = 3, SHORT = 0.6;
    private final Cogling c;
    private final WorkJob job;
    private final List<WorkPoint> work;
    private final int radius;
    private final Approach approach;
    private final Map<UUID, Long> missed = new HashMap<>();
    private final AirBell bell;
    private final Ring ring;
    @Nullable private LivingEntity who;
    @Nullable private BlockPos tank;
    private long tanksAt;
    private int age;
    /** What it has with it, in the same units as a Backtank. */
    int air;

    Breath(Cogling c, WorkJob job, List<WorkPoint> work, int radius) {
        this.c = c;
        this.job = job;
        this.work = work;
        this.radius = radius;
        approach = new Approach(c);
        bell = new AirBell(c, this);
        ring = new Ring(c);
    }

    void interrupt() {
        who = null;
        age = 0;
        approach.stop();
        ring.let();
    }

    private int carries() { return c.knows(Talent.SPARE_AIR) ? 2 * CARRY : CARRY; }

    static boolean gasps(LivingEntity p) { return p.isEyeInFluid(FluidTags.WATER) && p.getAirSupply() < p.getMaxAirSupply() * SHORT; }

    private static ItemStack tank(Player p) {
        ItemStack s = p.getItemBySlot(EquipmentSlot.CHEST);
        return s.getItem() instanceof BacktankItem ? s : ItemStack.EMPTY;
    }

    private static boolean runsLow(Player p) { return !tank(p).isEmpty() && BacktankUtil.getAir(tank(p)) < BacktankUtil.maxAir(tank(p)) / 2; }

    private static boolean isDiver(Player p) { return p.isAlive() && !p.isCreative() && !p.isSpectator(); }

    /** Whether it has to go to them: a bell to everybody under water, a ring only to those who are running out of air. */
    private boolean wants(LivingEntity e) {
        if (c.is(Specialty.DIVING_BELL)) return e instanceof Player p && isDiver(p) && p.isEyeInFluid(FluidTags.WATER);
        if (c.is(Specialty.LIFE_RING)) return ring.wants(e) || ring.pulls() && e == who && Ring.isInNeed(c, e) || e instanceof Player p && isDiver(p) && runsLow(p) && air > 0;
        return e instanceof Player p && isDiver(p) && (gasps(p) || runsLow(p));
    }

    /** Someone needs it, and it has something to bring. Everything else can wait then. */
    boolean calls(ServerLevel level) {
        if (!CoglingsConfig.BREATH.get() || !c.swims()) {
            who = null;
            return false;
        }
        if (who != null && !(wants(who) && who.level() == level)) interrupt();
        if (who == null && c.tickCount % LOOK_EVERY == 0) {
            missed.values().removeIf(t -> t < level.getGameTime());
            for (WorkPoint p : work) {
                if (!job.usable(p.pos())) continue;
                AABB area = AABB.ofSize(Ships.centre(level, p.pos()), 2 * radius + 1, 2 * radius + 1, 2 * radius + 1);
                for (LivingEntity q : c.knows(Talent.EVERY_SOUL) ? level.getEntitiesOfClass(LivingEntity.class, area, q -> wants(q) && !missed.containsKey(q.getUUID())) : level.getEntitiesOfClass(Player.class, area, q -> wants(q) && !missed.containsKey(q.getUUID()))) if (who == null || worse(q, who)) who = q;
            }
            if (who != null && air <= 0 && !c.is(Specialty.LIFE_RING) && find(level) == null) who = null;
        }
        return who != null;
    }

    private boolean worse(LivingEntity a, LivingEntity b) { return gasps(a) != gasps(b) ? gasps(a) : c.distanceToSqr(a) < c.distanceToSqr(b); }

    /** On the road with its player: a bell works there, too, and fills itself wherever there is air. */
    void along(ServerLevel level) {
        if (c.is(Specialty.DIVING_BELL) && c.tickCount % LOOK_EVERY == 0) bell.along(level, carries());
    }

    private void giveUp(ServerLevel level) {
        if (who != null) missed.put(who.getUUID(), level.getGameTime() + MISSED);
        interrupt();
    }

    CoglingStatus hurry(ServerLevel level) {
        if (c.is(Specialty.LIFE_RING) && (ring.pulls() || gasps(who))) {
            CoglingStatus s = ring.tick(level, who, approach);
            if (s != null) {
                if (!gasps(who) && !ring.pulls()) interrupt();
                return s;
            }
            ring.let(); // they don't want to, or there is a roof over them: then it brings them air, like any other tide watcher
        }
        if (c.is(Specialty.DIVING_BELL) && air > 0) return bell.stay(level, who, approach);
        if (++age > PATIENCE) {
            giveUp(level);
            return CoglingStatus.WORKING;
        }
        if (air <= 0) {
            CoglingStatus s = fill(level);
            if (s == null || s == CoglingStatus.UNREACHABLE) giveUp(level);
            return s == null ? CoglingStatus.WORKING : s;
        }
        switch (approach.to(who, REACH)) {
            case MOVING -> { return CoglingStatus.WALKING; }
            case FAILED -> { giveUp(level); return CoglingStatus.UNREACHABLE; }
            case ARRIVED -> { }
        }
        if (!(who instanceof Player p)) {
            giveUp(level);
            return CoglingStatus.WORKING;
        }
        interrupt();
        c.lookAt(p, 90, 60);
        if (gasps(p)) {
            p.setAirSupply(p.getMaxAirSupply());
            air = Math.max(0, air - BREATH);
        }
        ItemStack s = tank(p);
        if (!s.isEmpty()) {
            int has = BacktankUtil.getAir(s), more = Math.min(air, BacktankUtil.maxAir(s) - has);
            s.set(AllDataComponents.BACKTANK_AIR, has + more);
            air -= more;
        }
        c.act(Ships.blockAt(p));
        level.playSound(null, p.blockPosition(), SoundEvents.BUBBLE_COLUMN_UPWARDS_INSIDE, SoundSource.NEUTRAL, 0.6F, 1.2F);
        level.sendParticles(ParticleTypes.BUBBLE, p.getX(), p.getEyeY(), p.getZ(), 20, 0.3, 0.3, 0.3, 0.05);
        c.service().add(net.coglings.card.Job.MAINTAIN, 1);
        c.award("job/air");
        return CoglingStatus.WORKING;
    }

    /** With nothing else to do it fills up, to be ready when it has to be quick. Null when it has enough, or there is nothing to have. */
    @Nullable
    CoglingStatus prepare(ServerLevel level) {
        return !CoglingsConfig.BREATH.get() || !c.swims() || air >= carries() / 3 ? null : fill(level);
    }

    @Nullable
    private CoglingStatus fill(ServerLevel level) {
        BacktankBlockEntity t = find(level);
        if (t == null) return null;
        switch (c.travel().to(tank)) {
            case MOVING -> { return CoglingStatus.WALKING; }
            case FAILED -> {
                tank = null;
                tanksAt = level.getGameTime() + MISSED;
                return CoglingStatus.UNREACHABLE;
            }
            case ARRIVED -> { }
        }
        int got = Math.min(t.getAirLevel(), carries() - air);
        t.setAirLevel(t.getAirLevel() - got);
        t.notifyUpdate();
        air += got;
        c.act(tank);
        level.playSound(null, tank, SoundEvents.BUBBLE_COLUMN_UPWARDS_AMBIENT, SoundSource.BLOCKS, 0.6F, 1.4F);
        tank = null;
        return CoglingStatus.WORKING;
    }

    /** The nearest Backtank in its area with some air in it. */
    @Nullable
    private BacktankBlockEntity find(ServerLevel level) {
        if (tank != null && at(level, tank) instanceof BacktankBlockEntity t) return t;
        tank = null;
        if (level.getGameTime() < tanksAt) return null;
        tanksAt = level.getGameTime() + TANKS_EVERY;
        double least = Double.MAX_VALUE;
        for (WorkPoint w : work) {
            BlockPos m = w.pos();
            if (!job.usable(m)) continue;
            for (int x = SectionPos.blockToSectionCoord(m.getX() - radius); x <= SectionPos.blockToSectionCoord(m.getX() + radius); x++) for (int z = SectionPos.blockToSectionCoord(m.getZ() - radius); z <= SectionPos.blockToSectionCoord(m.getZ() + radius); z++) {
                if (!level.hasChunk(x, z)) continue;
                for (BlockEntity e : level.getChunk(x, z).getBlockEntities().values()) {
                    BlockPos p = e.getBlockPos();
                    if (Math.abs(p.getX() - m.getX()) > radius || Math.abs(p.getZ() - m.getZ()) > radius || Math.abs(p.getY() - m.getY()) > radius || at(level, p) == null || !net.coglings.machine.Touch.allowed(level, p, net.minecraft.core.Direction.UP, c.hands())) continue;
                    double d = p.distToCenterSqr(c.travel().seenFrom(p));
                    if (d < least) {
                        least = d;
                        tank = p.immutable();
                    }
                }
            }
        }
        return tank == null ? null : at(level, tank);
    }

    @Nullable
    private BacktankBlockEntity at(ServerLevel level, BlockPos p) { return level.isLoaded(p) && level.getBlockEntity(p) instanceof BacktankBlockEntity t && t.getAirLevel() >= SOME && job.usable(p) && level.mayInteract(c.hands(), p) ? t : null; }
}
