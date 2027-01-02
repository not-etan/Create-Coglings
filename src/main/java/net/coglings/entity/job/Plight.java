package net.coglings.entity.job;

import java.util.HashMap;
import java.util.Map;
import net.coglings.Coglings;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.FlyingMob;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.control.FlyingMoveControl;
import net.minecraft.world.entity.monster.Blaze;
import net.minecraft.world.entity.monster.Creeper;
import net.minecraft.world.entity.monster.Vex;
import net.neoforged.neoforge.event.level.ExplosionEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

/**
 * What state a foe is in: stuck in glue, stunned, or glowing. One specialist brings it about, and another makes use of it, whoever that is. That is how their talents add up, without any list of pairs.
 * However many states there are, nobody takes more than half as much damage again for them.
 */
public final class Plight {
    private Plight() {}

    /** Until when, on the foe. */
    private static final String STUCK = Coglings.ID + ":stuck", FREE = Coglings.ID + ":free", SOFT = Coglings.ID + ":soft", GUMMED = Coglings.ID + ":gummed", STUNNED = Coglings.ID + ":stunned";
    private static final int STUN = 30, FREE_FOR = 80;
    private static final float SOFTER = 1.25F, CLEAR = 1.35F, MOST = 1.5F;
    /** Those to be held down or to see stars, on the server's thread only. */
    private static final Map<Mob, Long> DOWN = new HashMap<>();
    private static final Map<LivingEntity, Long> DIZZY = new HashMap<>();

    private static long now(LivingEntity e) { return e.level().getGameTime(); }
    private static boolean has(LivingEntity e, String what) { return e.getPersistentData().getLong(what) > now(e); }

    public static boolean isStuck(LivingEntity e) { return has(e, STUCK); }
    public static boolean isStunned(LivingEntity e) { return has(e, STUNNED); }
    /** An easy one for a clear shot. */
    static boolean isMarked(LivingEntity e) { return isStuck(e) || isStunned(e) || e.hasEffect(MobEffects.GLOWING); }
    /** Neither stuck already nor just come loose. */
    static boolean canStick(LivingEntity e) { return !has(e, FREE); }

    /** How much harder a blow or a shot hits it in this state. */
    static float softer(LivingEntity e, boolean clear) { return Math.min(MOST, (has(e, SOFT) ? SOFTER : 1) * (clear && isMarked(e) ? CLEAR : 1)); }

    /** Thrown off its feet: for a moment it can't strike, and hardly walk. */
    public static void stun(LivingEntity e) {
        if (!(e.level() instanceof ServerLevel s) || !e.isAlive()) return;
        e.getPersistentData().putLong(STUNNED, s.getGameTime() + STUN);
        e.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, STUN, 3, false, false));
        e.stopUsingItem(); // an archer has to draw again
        DIZZY.put(e, s.getGameTime() + STUN);
    }

    /** It can't take a step for a while. After that the same one can't be glued again at once, or a few pots would hold anybody for good. */
    static void glue(ServerLevel s, LivingEntity v, int ticks, boolean soft, boolean gums, boolean grounds) {
        if (!canStick(v)) return;
        long until = s.getGameTime() + ticks;
        v.getPersistentData().putLong(STUCK, until);
        v.getPersistentData().putLong(FREE, until + FREE_FOR);
        if (soft) v.getPersistentData().putLong(SOFT, until);
        if (gums && v instanceof Creeper) v.getPersistentData().putLong(GUMMED, until);
        if (grounds && v instanceof Mob m && flies(m)) DOWN.put(m, until);
        v.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, ticks, 6, false, false));
        v.setDeltaMovement(0, Math.min(0, v.getDeltaMovement().y), 0);
        s.sendParticles(ParticleTypes.ITEM_SLIME, v.getX(), v.getY() + 0.1, v.getZ(), 20, v.getBbWidth() / 2, 0.05, v.getBbWidth() / 2, 0.02);
        s.playSound(null, v.blockPosition(), SoundEvents.SLIME_ATTACK, SoundSource.NEUTRAL, 0.7F, 0.8F);
    }

    private static boolean flies(Mob m) { return m instanceof FlyingMob || m instanceof Vex || m instanceof Blaze || m.getMoveControl() instanceof FlyingMoveControl || m.isNoGravity(); }

    public static void tick(ServerTickEvent.Post e) {
        if (!DOWN.isEmpty()) DOWN.entrySet().removeIf(d -> {
            Mob m = d.getKey();
            if (!m.isAlive() || m.isRemoved() || now(m) >= d.getValue()) return true;
            m.setDeltaMovement(m.getDeltaMovement().multiply(0.3, 0, 0.3).add(0, m.onGround() ? -0.1 : -0.7, 0));
            m.hurtMarked = true;
            return false;
        });
        if (!DIZZY.isEmpty()) DIZZY.entrySet().removeIf(d -> {
            LivingEntity v = d.getKey();
            if (!v.isAlive() || v.isRemoved() || now(v) >= d.getValue()) return true;
            double a = now(v) * 0.5;
            if (now(v) % 2 == 0) ((ServerLevel) v.level()).sendParticles(ParticleTypes.ELECTRIC_SPARK, v.getX() + 0.45 * Math.cos(a), v.getY() + v.getBbHeight() + 0.25, v.getZ() + 0.45 * Math.sin(a), 1, 0, 0, 0, 0);
            return false;
        });
    }

    /** A creeper with glue all over it only fizzles out. */
    public static void explodes(ExplosionEvent.Start e) {
        if (!(e.getExplosion().getDirectSourceEntity() instanceof Creeper c) || !has(c, GUMMED) || !(e.getLevel() instanceof ServerLevel s)) return;
        e.setCanceled(true);
        s.sendParticles(ParticleTypes.ITEM_SLIME, c.getX(), c.getY() + 0.8, c.getZ(), 40, 0.4, 0.6, 0.4, 0.1);
        s.sendParticles(ParticleTypes.POOF, c.getX(), c.getY() + 0.8, c.getZ(), 10, 0.3, 0.5, 0.3, 0.02);
        s.playSound(null, c.blockPosition(), SoundEvents.SLIME_BLOCK_BREAK, SoundSource.HOSTILE, 1, 0.6F);
    }
}
