package net.coglings.entity.job;

import com.simibubi.create.content.equipment.potatoCannon.PotatoProjectileEntity;
import net.coglings.Coglings;
import net.coglings.CoglingsConfig;
import net.coglings.Talent;
import net.coglings.entity.Cogling;
import net.coglings.record.Mood;
import net.minecraft.server.level.ServerLevel;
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

    static final int SHARP = 1, GLUE = 2, SKEWER = 4, SPLASH = 8, THICK = 16, EASY = 32, OPENING = 64, CLEAR = 128, CLOSE = 256, GUMS = 512, GROUNDS = 1024;
    private static final String SHOT = Coglings.ID + ":shot";
    private static final int HOLDS = 60, HOLDS_LONG = 100;
    private static final double SHARP_DAMAGE = 2.5, GLUE_DAMAGE = 0.5, OPENING_DAMAGE = 1.5, CLOSEST = 1.5, BEHIND = 8, GLANCES = 0.5;

    static void mark(PotatoProjectileEntity shot, int bits) { if (bits != 0) shot.getPersistentData().putInt(SHOT, bits); }

    public static void hurt(LivingIncomingDamageEvent e) {
        LivingEntity v = e.getEntity();
        if (!(v.level() instanceof ServerLevel s)) return;
        if (e.getSource().getEntity() instanceof LivingEntity by && e.getSource().getDirectEntity() == by && Plight.isStunned(by)) { // it can't lift a hand
            e.setCanceled(true);
            return;
        }
        if (v instanceof Cogling c && c.workJob() instanceof GuardJob g && g.isSpinning() && c.knows(Talent.HARD_TO_HIT)) e.setAmount((float) (e.getAmount() * GLANCES));
        if (v instanceof Cogling c && c.mood() == Mood.STIRRING && e.getSource().getEntity() instanceof LivingEntity) e.setAmount((float) (e.getAmount() * (1 - CoglingsConfig.STIRRING_GUARD.get())));
        if (e.getSource().getEntity() instanceof Cogling c && c.mood() == Mood.STIRRING) e.setAmount((float) (e.getAmount() * CoglingsConfig.STIRRING_BLOWS.get()));
        int shot = e.getSource().getDirectEntity() instanceof PotatoProjectileEntity p ? p.getPersistentData().getInt(SHOT) : 0;
        if ((shot & GLUE) == 0) e.setAmount(e.getAmount() * Plight.softer(v, (shot & CLEAR) != 0));
        if (shot == 0) return;
        if ((shot & SHARP) != 0) e.setAmount((float) (e.getAmount() * SHARP_DAMAGE));
        if ((shot & OPENING) != 0 && v.getHealth() >= v.getMaxHealth()) e.setAmount((float) (e.getAmount() * OPENING_DAMAGE));
        Cogling c = e.getSource().getEntity() instanceof Cogling o ? o : null;
        if (c == null) return;
        if ((shot & CLOSE) != 0) e.setAmount((float) (e.getAmount() * Math.clamp(CLOSEST + 0.1 * (1.5 - c.distanceTo(v)), 1, CLOSEST)));
        if ((shot & GLUE) != 0) {
            e.setAmount((float) (e.getAmount() * GLUE_DAMAGE));
            glue(s, v, shot);
            if ((shot & SPLASH) != 0) for (Mob m : s.getEntities(EntityTypeTest.forClass(Mob.class), v.getBoundingBox().inflate(2, 1, 2), m -> m != v && GuardJob.isFoe(c, m))) glue(s, m, shot);
        }
        if ((shot & SKEWER) != 0) skewer(s, c, v, (PotatoProjectileEntity) e.getSource().getDirectEntity(), shot & ~SKEWER);
    }

    private static void glue(ServerLevel s, LivingEntity v, int shot) { Plight.glue(s, v, (shot & THICK) != 0 ? HOLDS_LONG : HOLDS, (shot & EASY) != 0, (shot & GUMS) != 0, (shot & GROUNDS) != 0); }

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
