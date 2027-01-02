package net.coglings.entity.job;

import com.simibubi.create.content.equipment.potatoCannon.PotatoProjectileEntity;
import net.coglings.Coglings;
import net.coglings.entity.Cogling;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.projectile.ProjectileUtil;
import net.minecraft.world.level.entity.EntityTypeTest;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;

/** What happens when a shot of a specialist hits, and who gets the credit for a monster. A shot carries what it is for in a few bits. */
public final class Blows {
    private Blows() {}

    static final int SHARP = 1, GLUE = 2, SKEWER = 4, SPLASH = 8, THICK = 16, EASY = 32;
    private static final String SHOT = Coglings.ID + ":shot", STUCK = Coglings.ID + ":stuck", SOFT = Coglings.ID + ":soft";
    private static final int HOLDS = 60, HOLDS_LONG = 100, FREE = 80;
    private static final double SHARP_DAMAGE = 2.5, GLUE_DAMAGE = 0.5, SOFT_DAMAGE = 1.25, BEHIND = 8;

    static void mark(PotatoProjectileEntity shot, int bits) { if (bits != 0) shot.getPersistentData().putByte(SHOT, (byte) bits); }

    public static void hurt(LivingIncomingDamageEvent e) {
        LivingEntity v = e.getEntity();
        if (!(v.level() instanceof ServerLevel s)) return;
        int shot = e.getSource().getDirectEntity() instanceof PotatoProjectileEntity p ? p.getPersistentData().getByte(SHOT) : 0;
        if ((shot & GLUE) == 0 && v.hasEffect(MobEffects.MOVEMENT_SLOWDOWN) && v.getPersistentData().getLong(SOFT) > s.getGameTime()) e.setAmount((float) (e.getAmount() * SOFT_DAMAGE));
        if (shot == 0) return;
        if ((shot & SHARP) != 0) e.setAmount((float) (e.getAmount() * SHARP_DAMAGE));
        Cogling c = e.getSource().getEntity() instanceof Cogling o ? o : null;
        if (c == null) return;
        if ((shot & GLUE) != 0) {
            e.setAmount((float) (e.getAmount() * GLUE_DAMAGE));
            glue(s, v, shot);
            if ((shot & SPLASH) != 0) for (Mob m : s.getEntities(EntityTypeTest.forClass(Mob.class), v.getBoundingBox().inflate(2, 1, 2), m -> m != v && GuardJob.isFoe(c, m))) glue(s, m, shot);
        }
        if ((shot & SKEWER) != 0) skewer(s, c, v, (PotatoProjectileEntity) e.getSource().getDirectEntity(), shot & ~SKEWER);
    }

    /** It can't take a step for a while. After that the same one can't be glued again at once, or a few pots would hold anybody for good. */
    private static void glue(ServerLevel s, LivingEntity v, int shot) {
        if (!canStick(v)) return;
        int ticks = (shot & THICK) != 0 ? HOLDS_LONG : HOLDS;
        CompoundTag t = v.getPersistentData();
        t.putLong(STUCK, s.getGameTime() + ticks + FREE);
        if ((shot & EASY) != 0) t.putLong(SOFT, s.getGameTime() + ticks);
        v.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, ticks, 6, false, false));
        v.setDeltaMovement(0, Math.min(0, v.getDeltaMovement().y), 0);
        s.sendParticles(ParticleTypes.ITEM_SLIME, v.getX(), v.getY() + 0.1, v.getZ(), 20, v.getBbWidth() / 2, 0.05, v.getBbWidth() / 2, 0.02);
        s.playSound(null, v.blockPosition(), SoundEvents.SLIME_ATTACK, SoundSource.NEUTRAL, 0.7F, 0.8F);
    }

    /** Neither stuck already nor just come loose. */
    static boolean canStick(LivingEntity e) { return e.getPersistentData().getLong(STUCK) <= e.level().getGameTime(); }

    /** Out on the other side, if another foe stands there and nobody else before it. */
    private static void skewer(ServerLevel s, Cogling c, LivingEntity v, PotatoProjectileEntity shot, int bits) {
        Vec3 way = shot.getDeltaMovement(), from = v.getBoundingBox().getCenter(), on = way.normalize();
        Vec3 start = from.add(on.scale(v.getBbWidth() * 0.75 + 0.4)), end = from.add(on.scale(BEHIND));
        var next = ProjectileUtil.getEntityHitResult(s, shot, start, end, new AABB(start, end).inflate(1), x -> x != v && x instanceof LivingEntity && x.isAlive() && !x.isSpectator(), 0.3F);
        if (next == null || !(next.getEntity() instanceof LivingEntity foe) || !GuardJob.isFoe(c, foe)) return;
        var more = com.simibubi.create.AllEntityTypes.POTATO_PROJECTILE.create(s);
        if (more == null) return;
        more.setItem(shot.getItem().copyWithCount(1));
        more.setPos(start.x, start.y, start.z);
        more.setDeltaMovement(foe.getBoundingBox().getCenter().subtract(start).normalize().scale(way.length()));
        more.setOwner(c);
        mark(more, bits);
        s.addFreshEntity(more);
    }

    /** Whoever struck it down, by hand or from afar. */
    public static void killed(LivingDeathEvent e) {
        if (e.getSource().getEntity() instanceof Cogling c && !c.level().isClientSide && c.workJob() instanceof GuardJob) c.fought();
    }
}
