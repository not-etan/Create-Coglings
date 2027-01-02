package net.coglings.entity;

import javax.annotation.Nullable;
import net.coglings.CoglingsConfig;
import net.coglings.Specialty;
import net.coglings.Talent;
import net.coglings.Training;
import net.coglings.card.Job;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.server.level.ServerPlayer;
import net.coglings.card.WorkCard;
import net.coglings.entity.job.GatherJob;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.player.Player;
import net.neoforged.neoforge.fluids.capability.IFluidHandler.FluidAction;

/** The talents for its crew that any trade can have. Looked at once a second, and only for specialists that have one. */
final class CrewTalents {
    private static final double CLOSE = 4, FLIGHT = 32, WATCHED = 16, SPLASHED = 8;
    private static final int SPLASH = 250;
    private final Cogling c;

    CrewTalents(Cogling c) { this.c = c; }

    /** Once a second, on the server. */
    void look() {
        Specialty s = c.specialist();
        Training t = c.training();
        if (s == null) return;
        if (c.knows(Talent.TINKERER) && c.workCard().job() != Job.GUARD && c.getHealth() < c.getMaxHealth() && c.tickCount - c.getLastHurtByMobTimestamp() > 100) c.heal(0.25F); // fighters see to that in their own time
        if (t.pick(4) == 0) return;
        switch (s.talent(4, t.pick(4))) {
            case HELPING_HAND -> helpingHand();
            case AIR_RESCUE -> airRescue();
            case WATCHFUL -> watchful();
            case FIRE_BUCKET -> fireBucket();
            case SPEAKS_UP -> speaksUp();
            default -> {} // those of fighters are looked at in job/Moves, a teacher's by whoever learns, an alarm is blown by the Whistle, and TIDY is asked when there is nothing else to do
        }
    }

    /** A little of its own winding for a run-down mate nearby, enough for the way to a dock. */
    private void helpingHand() {
        int gives = CoglingsConfig.gift();
        if (c.tension() < 2 * gives || c.isAtDock()) return;
        for (Cogling o : crew(CLOSE)) if (o.hasRunDown() || o.party().isIn() && !o.isPaused() && o.tension() <= 0) {
            if (!c.hasLineOfSight(o)) continue;
            c.pass(gives);
            o.rewind(gives);
            o.showTurn();
            c.act(o.blockPosition());
            return;
        }
    }

    /** Whom its glider is on the way to, when it gets there, and what it brings. */
    @javax.annotation.Nullable private Cogling waits;
    private long lands;
    private int brings;
    /** Until when somebody's glider is on the way to this one. */
    private long expects;

    /** The same by air, for whoever stands under open sky. */
    private void airRescue() {
        long now = c.level().getGameTime();
        if (waits != null) {
            if (now < lands) return;
            if (waits.isAlive() && waits.level() == c.level()) {
                waits.rewind(brings);
                waits.showTurn();
            }
            waits = null;
            return;
        }
        int gives = CoglingsConfig.gift();
        if (c.tension() < 2 * gives || c.isAtDock() || !isOutdoors(c)) return;
        for (Cogling o : crew(c.knows(net.coglings.Talent.LONG_FLIGHT) ? 2 * FLIGHT : FLIGHT)) if (o.hasRunDown() && isOutdoors(o) && now >= o.crewTalents().expects) {
            int time = 10 + (int) c.distanceTo(o);
            c.pass(gives);
            waits = o;
            brings = gives;
            lands = now + time;
            o.crewTalents().expects = lands + 40;
            c.faceTo(o.position());
            c.act(o.blockPosition());
            Glide.show((ServerLevel) c.level(), c.position().add(0, 1, 0), o.position().add(0, 1, 0), null, time);
            c.level().playSound(null, c.blockPosition(), SoundEvents.PHANTOM_FLAP, SoundSource.NEUTRAL, 0.4F, 1.6F);
            return;
        }
    }

    private static boolean isOutdoors(Cogling o) { return o.level().canSeeSky(BlockPos.containing(o.position().add(0, 1, 0))); }

    private java.util.List<Cogling> crew(double within) { return c.level().getEntitiesOfClass(Cogling.class, c.getBoundingBox().inflate(within), o -> o != c && o.isAlive() && java.util.Objects.equals(o.getOwnerUUID(), c.getOwnerUUID())); }

    /** Monsters near it glow. A guard sees to that itself, all around its place. */
    private void watchful() {
        if (c.trade() != null && c.trade().job == net.coglings.card.Job.GUARD) return;
        for (Mob m : c.level().getEntitiesOfClass(Mob.class, c.getBoundingBox().inflate(WATCHED, WATCHED / 2, WATCHED), m -> net.coglings.entity.job.GuardJob.isFoe(c, m))) m.addEffect(new MobEffectInstance(MobEffects.GLOWING, 50, 0, true, false));
    }

    /** With water or milk in its tank it puts out whoever burns. */
    private void fireBucket() {
        var tank = c.packs().tank();
        if (!tank.getFluid().is(FluidTags.WATER) && !tank.getFluid().is(net.neoforged.neoforge.common.Tags.Fluids.MILK) || tank.getFluidAmount() < SPLASH) return;
        for (LivingEntity e : c.level().getEntitiesOfClass(LivingEntity.class, c.getBoundingBox().inflate(SPLASHED), e -> e != c && e.isOnFire() && (e instanceof Player p ? !p.isSpectator() && Cogling.isFriend(c.level(), c.getOwnerUUID(), p) : e instanceof Cogling o && java.util.Objects.equals(o.getOwnerUUID(), c.getOwnerUUID())))) {
            if (tank.getFluidAmount() < SPLASH || e.isInLava() || !c.hasLineOfSight(e)) continue;
            tank.drain(SPLASH, FluidAction.EXECUTE);
            e.clearFire();
            c.act(e.blockPosition());
            ((ServerLevel) c.level()).sendParticles(ParticleTypes.SPLASH, e.getX(), e.getY() + 1, e.getZ(), 30, 0.3, 0.5, 0.3, 0.1);
            c.level().playSound(null, e.blockPosition(), SoundEvents.GENERIC_EXTINGUISH_FIRE, SoundSource.NEUTRAL, 0.6F, 1.3F);
        }
    }

    // ------------------------------------------------------------------------------------------------ TIDY: it takes along what lies around, if its card has a place for that

    @Nullable private GatherJob gather;
    @Nullable private WorkCard of;
    private boolean tidying;

    /** Instead of its work, for as long as it is on its way with something from the ground. Null when it isn't. */
    @Nullable
    CoglingStatus tidying() {
        if (!tidying) return null;
        if (!c.knows(Talent.TIDY) || c.workCard() != of) {
            tidying = false;
            return null;
        }
        CoglingStatus s = gather.tick();
        boolean goes = s == CoglingStatus.WALKING || s == CoglingStatus.WORKING;
        tidying = goes && gather.isBusy();
        return goes ? s : null;
    }

    /** Its work is done for now, so it has a look. */
    void rest() {
        if (!c.knows(Talent.TIDY) || c.isCarrying() || c.isPassenger()) return;
        if (of != c.workCard()) {
            of = c.workCard();
            gather = GatherJob.beside(c, of);
        }
        gather.tick();
        tidying = gather.isBusy();
    }

    /** It tells its owner when something has kept it from working for a while. */
    private void speaksUp() {
        boolean stands = switch (c.status()) { case BLOCKED, UNREACHABLE, STUCK, GONE, UNFIT, DRY, NO_ROD, WAITING, FORBIDDEN -> true; case NOTHING -> !c.at().getString().isEmpty(); default -> false; }; // nothing to do, and for a reason: the chest it fills is full, say
        idle = stands ? idle + 1 : 0;
        long now = c.level().getGameTime();
        if (idle < PATIENCE || now < quiet || c.getOwnerUUID() == null || c.level().getServer() == null || !(c.level().getServer().getPlayerList().getPlayer(c.getOwnerUUID()) instanceof ServerPlayer p)) return;
        quiet = now + SILENCE;
        MutableComponent why = c.status().text();
        if (!c.at().getString().isEmpty()) why = Component.translatable("create_coglings.speaks_up.about", why, c.at());
        p.sendSystemMessage(Component.translatable("create_coglings.speaks_up", c.getDisplayName(), c.calling(), why, c.blockPosition().getX(), c.blockPosition().getY(), c.blockPosition().getZ()));
        c.say(Noise.WORK);
    }

    private static final int PATIENCE = 60, SILENCE = 20 * 600;
    private int idle;
    private long quiet;
}
