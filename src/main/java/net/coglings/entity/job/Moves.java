package net.coglings.entity.job;

import java.util.HashSet;
import java.util.List;
import java.util.Set;
import net.coglings.Specialty;
import net.coglings.Talent;
import net.coglings.entity.Cogling;
import net.coglings.ships.Ships;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.control.MoveControl;
import net.minecraft.world.entity.monster.Creeper;
import net.minecraft.world.entity.monster.Drowned;
import net.minecraft.world.entity.monster.RangedAttackMob;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.entity.EntityTypeTest;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** What guards with a specialty do otherwise than the plain one: hide behind a shield, run at somebody, spin like a top. Nothing of it is saved, a fight is soon over. */
public final class Moves {
    private static final int TURNED = 6, TURN_COST = 5, SLAM_COST = 100, SLAM_REST = 160;
    private static final int RUN_FROM = 5, RUN_TO = 16, RUN_LONG = 24, RUN_REST = 60, RUN_MOST = 100;
    private static final int SPIN = 30, SPIN_COST = 140;
    private static final int PAID_MOST = 4, GIVES_BACK = 12, TURN = 10, TURNS_MOST = 60, SLIP_FAR = 7;
    private static final double RUN_PACE = 1.45, SLIP_PACE = 1.3;

    private final Cogling c;
    /** The game time at which it can slam, or run, again. */
    private long slams, runs;
    private int running, spinning;
    /** Blows that its shield has stopped since its last own one, what a spin has given back, by how much it has grown, and until when it keeps away. */
    private int paid, back, more;
    private long slips;
    private final Set<Integer> bowled = new HashSet<>();

    Moves(Cogling c) { this.c = c; }

    private long now() { return c.level().getGameTime(); }
    private List<Mob> foes(double r, double up) { return c.level().getEntities(EntityTypeTest.forClass(Mob.class), c.getBoundingBox().inflate(r, up, r), m -> m != c && GuardJob.isFoe(c, m)); }

    void stop() {
        running = spinning = paid = 0;
        slips = 0;
        bowled.clear();
    }

    /** Ticks from one blow to the next. */
    int pause() { return (int) Math.round((c.is(Specialty.BULWARK) ? 30 : 20) / c.stride().spring()); }

    // ------------------------------------------------------------------------------------------------ once a second

    /** What it does about those around its place that nobody asked it to fight yet. */
    void look(AABB area) {
        if (c.knows(Talent.WATCHFUL)) for (Mob m : c.level().getEntities(EntityTypeTest.forClass(Mob.class), area, m -> m != c && GuardJob.isFoe(c, m))) m.addEffect(new MobEffectInstance(MobEffects.GLOWING, 50, 0, true, false));
    }

    /** Whoever is after somebody else of its crew turns to the one with the shield. Creepers never do. */
    void challenge() {
        if (!c.is(Specialty.BULWARK)) return;
        int n = 0;
        for (Mob m : foes(8, 4)) {
            if (n >= TURNED) return;
            if (m instanceof Creeper || m.getTarget() == c || m.getTarget() instanceof Cogling o && o.is(Specialty.BULWARK) || !GuardJob.threatens(c, m) || !c.hasLineOfSight(m)) continue;
            m.setTarget(c);
            c.spend(TURN_COST);
            n++;
        }
    }

    // ------------------------------------------------------------------------------------------------ the shield

    /** With three of them around it, a master throws them all back. True if it just did. */
    boolean slam() {
        if (!c.knows(Talent.SHIELD_SLAM) || now() < slams) return false;
        List<Mob> near = foes(2.5, 1);
        if (near.size() < 3) return false;
        slams = now() + SLAM_REST;
        for (Mob m : near) {
            throwBack(m, 1.4);
            Plight.stun(m);
        }
        c.swing(c.blockPosition());
        c.spend(SLAM_COST);
        c.playSound(SoundEvents.ANVIL_LAND, 0.5F, 0.7F);
        if (c.level() instanceof ServerLevel s) for (int i = 0; i < 10; i++) s.sendParticles(ParticleTypes.SWEEP_ATTACK, c.getX() + 2 * Math.cos(i * 0.628), c.getY() + 0.4, c.getZ() + 2 * Math.sin(i * 0.628), 1, 0, 0, 0, 0);
        return true;
    }

    public void blocked() { paid = Math.min(PAID_MOST, paid + 1); }

    /** How hard its next blow is: what the shield has stopped goes into it. */
    double payBack() {
        if (!c.knows(Talent.COUNTERBLOW) || paid == 0) return 1;
        double d = 1 + (double) paid / PAID_MOST;
        if (c.level() instanceof ServerLevel s) s.sendParticles(ParticleTypes.ENCHANTED_HIT, c.getX(), c.getY() + 0.6, c.getZ(), 4 * paid, 0.3, 0.3, 0.3, 0.3);
        paid = 0;
        return d;
    }

    private void throwBack(LivingEntity e, double strength) { e.knockback(strength, c.getX() - e.getX(), c.getZ() - e.getZ()); }

    // ------------------------------------------------------------------------------------------------ the run

    static boolean isArcher(LivingEntity e) { return e instanceof RangedAttackMob && !(e instanceof Drowned d && !d.getMainHandItem().is(Items.TRIDENT)); }

    /** On the way to somebody far enough away, on level ground: faster and faster. Called after the way has been set for this tick. */
    void hurry(LivingEntity e) {
        if (!c.is(Specialty.RAM_PLATE)) return;
        if (running == 0) {
            double d = c.distanceToSqr(e), far = c.knows(Talent.LONG_RUN) ? RUN_LONG : RUN_TO;
            if (now() < runs || d < RUN_FROM * RUN_FROM || d > far * far || Math.abs(e.getY() - c.getY()) > 1.5 || !c.onGround() || c.isInWater() || Ships.under(c) != null || !c.hasLineOfSight(e)) return;
            bowled.clear();
            c.playSound(SoundEvents.RAVAGER_STEP, 0.7F, 1.6F);
        }
        if (++running > RUN_MOST || c.isInWater() || Ships.under(c) != null) {
            endRun();
            return;
        }
        double pace = Math.max(1, RUN_PACE / Math.sqrt(c.stride().extra())); // a wheel or a spring helps on the way, not in the run
        c.getNavigation().setSpeedModifier(pace);
        MoveControl to = c.getMoveControl();
        if (c.getNavigation().isDone() && to.hasWanted()) to.setWantedPosition(to.getWantedX(), to.getWantedY(), to.getWantedZ(), pace);
        c.spend(2);
        if (c.level() instanceof ServerLevel s && running % 2 == 0) s.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, c.getBlockStateOn()), c.getX(), c.getY() + 0.1, c.getZ(), 4, 0.2, 0, 0.2, 0.1);
        strike(e, 1.2);
    }

    /** A master bowls over whoever else is that close, each of them once a run. */
    private void strike(LivingEntity but, double r) {
        if (!c.knows(Talent.STRIKE)) return;
        for (Mob m : foes(r, 0.5)) if (m != but && bowled.add(m.getId())) {
            c.hit(m, 1, true);
            throwBack(m, 1);
            Plight.stun(m);
        }
    }

    public boolean isCharging() { return running > 0; }

    /** It has got there. True if that was a run: then the first blow is one to remember. */
    boolean crash(LivingEntity e) {
        if (running == 0) return false;
        endRun();
        c.strike(e, 2);
        throwBack(e, 1.5);
        Plight.stun(e);
        strike(e, 2.5);
        c.playSound(SoundEvents.IRON_GOLEM_ATTACK, 0.8F, 1.2F);
        if (c.knows(Talent.LIGHT_FEET)) slips = runs;
        return true;
    }

    /** After a crash it keeps its distance until it can run again. True while it does. */
    boolean slips(LivingEntity e) {
        if (now() >= slips) return false;
        double d = c.distanceTo(e);
        if (d >= SLIP_FAR) c.getNavigation().stop();
        else if (c.getNavigation().isDone()) {
            Vec3 away = c.position().subtract(e.position()).multiply(1, 0, 1).normalize();
            boolean goes = false;
            for (int i = 0; i < 5 && !goes; i++) {
                Vec3 to = c.position().add(away.yRot((i + 1) / 2 * (i % 2 == 0 ? 0.7F : -0.7F)).scale(SLIP_FAR + 1 - d + 1));
                goes = c.getNavigation().moveTo(to.x, to.y, to.z, SLIP_PACE);
            }
            if (!goes) { // with its back to the wall it fights on
                slips = 0;
                return false;
            }
        }
        return true;
    }

    private void endRun() {
        running = 0;
        runs = now() + (c.knows(Talent.SECOND_WIND) ? RUN_REST / 2 : RUN_REST);
        c.getNavigation().setSpeedModifier(1);
    }

    // ------------------------------------------------------------------------------------------------ the spin

    boolean isSpinning() { return spinning > 0; }

    /** Starts to spin, if that is how it fights. */
    boolean whirl() {
        if (!c.is(Specialty.WHIRLIGIG)) return false;
        spinning = SPIN;
        back = more = 0;
        c.travel().stop();
        c.spend(SPIN_COST);
        c.swing(c.blockPosition());
        return true;
    }

    /** One tick of it. Returns how long it is dizzy after the last one, otherwise 0. */
    int spin() {
        c.faceYaw(c.getYRot() + 40);
        double r = c.knows(Talent.LONG_FINS) ? 3.5 : 2.5;
        if (spinning % 10 == 0) for (Mob m : foes(r, 1)) {
            if (!c.hasLineOfSight(m)) continue;
            c.hit(m, 0.5, spinning == SPIN && more == 0);
            if (c.knows(Talent.FREE_WHEEL) && back < SPIN_COST) {
                back += GIVES_BACK;
                c.rewind(GIVES_BACK);
            }
            if (!m.isAlive() && more < TURNS_MOST && c.knows(Talent.ONE_MORE_TURN)) {
                more += TURN;
                spinning += TURN;
            }
            Vec3 v = m.getDeltaMovement();
            if (!(m instanceof Creeper)) m.setDeltaMovement(v.x * 0.25, v.y, v.z * 0.25); // they stay where it can reach them
        }
        if (c.level() instanceof ServerLevel s && spinning % 3 == 0) {
            double a = Math.toRadians(c.getYRot());
            s.sendParticles(ParticleTypes.SWEEP_ATTACK, c.getX() + (r - 1) * Math.cos(a), c.getY() + 0.5, c.getZ() + (r - 1) * Math.sin(a), 1, 0, 0, 0, 0);
        }
        if (spinning % 10 == 0) c.playSound(SoundEvents.PLAYER_ATTACK_SWEEP, 0.5F, 1.4F);
        return --spinning > 0 ? 0 : 30;
    }
}
