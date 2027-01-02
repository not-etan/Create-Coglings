package net.coglings.entity;

import com.simibubi.create.AllSoundEvents;
import com.simibubi.create.content.trains.entity.Carriage;
import com.simibubi.create.content.trains.entity.CarriageContraptionEntity;
import com.simibubi.create.content.trains.entity.Train;
import com.simibubi.create.content.trains.schedule.ScheduleRuntime;
import com.simibubi.create.content.trains.station.GlobalStation;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import net.coglings.Specialty;
import net.coglings.Talent;
import net.coglings.card.Job;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;

/** A conductor with a Railway Watch: holds the train for whoever comes running, and looks after those aboard. The schedule stays the master, and it all needs no winding. */
final class Railway {
    /** How far off somebody may be, and how long the train waits for them, at each station. */
    private static final double RUNS = 32, HEARD = 32, NEARLY = 120, BOARDS = 3;
    private static final int MOST = 300, EVERY = 5, COMFORT = 60, WINDS = 40;
    private final Cogling c;
    private final Passengers.Late late = new Passengers.Late();
    private Set<UUID> aboard = Set.of();
    private boolean went, known, told, said;
    private int held;

    Railway(Cogling c) { this.c = c; }

    /** Every tick. */
    void tick() {
        if (!(c.getVehicle() instanceof CarriageContraptionEntity e) || !c.is(Specialty.RAILWAY_WATCH) || c.isPaused() || e.getCarriage() == null || e.getCarriage().train == null) {
            known = false;
            return;
        }
        ServerLevel level = (ServerLevel) c.level();
        Train t = e.getCarriage().train;
        boolean goes = Math.abs(t.speed) > 0.001;
        if (!goes) holds(level, t, e);
        if (c.tickCount % EVERY != 0) return;
        List<LivingEntity> all = riders(t);
        Set<UUID> now = new HashSet<>();
        for (LivingEntity r : all) now.add(r.getUUID());
        if (known && !goes && c.knows(Talent.HOP_OFF)) for (UUID id : aboard) if (!now.contains(id) && level.getEntity(id) instanceof LivingEntity r && r.isAlive()) Passengers.hopsOff(level, r);
        aboard = now;
        if (known && goes != went) {
            c.mastery().learn(Job.ROUTE);
            if (goes) leaves(level, t, all);
            else said = false;
        }
        went = goes;
        known = true;
        if (goes) {
            if (c.knows(Talent.CALLS_OUT) && !said && t.navigation.destination != null && t.navigation.distanceToDestination < NEARLY && t.navigation.distanceToDestination > 0) {
                said = true;
                call(level, t, all, "arrives");
            }
            if (c.knows(Talent.SOFT_SEATS) && c.tickCount % COMFORT < EVERY) Passengers.comfort(level, all);
            if (c.knows(Talent.TURNING_WHEELS) && c.tickCount % 20 < EVERY) for (LivingEntity r : all) if (r instanceof Cogling o && o.tension() < 0.98 * o.maxTension()) {
                o.rewind(WINDS);
                o.showTurn();
            }
        } else if (c.knows(Talent.REPEL_BOARDERS) && c.tickCount % 20 < EVERY) for (Carriage k : t.carriages) k.forEachPresentEntity(x -> { if (x.level() == level) Storm.repel(c, x.getBoundingBox().inflate(BOARDS, 1, BOARDS), x.position(), 0, null); });
    }

    private void holds(ServerLevel level, Train t, Entity at) {
        if (went) {
            held = 0;
            told = false;
            late.forget();
        }
        if (c.tickCount % 10 == 0) late.look(level, at.position(), RUNS, aboard);
        if (t.runtime.state != ScheduleRuntime.State.PRE_TRANSIT || t.runtime.getSchedule() == null || t.runtime.paused || !late.comes() || held >= MOST) return;
        held++;
        t.runtime.startCooldown(); // as if it had only just got here
        if (told) return;
        told = true;
        c.swing(at.blockPosition());
        AllSoundEvents.WHISTLE_HIGH.playOnServer(level, c.blockPosition(), 0.5F, 1.2F);
    }

    private static List<LivingEntity> riders(Train t) {
        List<LivingEntity> l = new ArrayList<>();
        for (Carriage k : t.carriages) k.forEachPresentEntity(x -> { for (Entity r : x.getPassengers()) if (r instanceof LivingEntity v && v.isAlive()) l.add(v); });
        return l;
    }

    private void leaves(ServerLevel level, Train t, List<LivingEntity> all) {
        said = false;
        if (c.knows(Talent.CALLS_OUT)) call(level, t, all, "leaves");
    }

    /** Those aboard hear where it goes, those who wait there that it comes. */
    private void call(ServerLevel level, Train t, List<LivingEntity> all, String what) {
        GlobalStation to = t.navigation.destination;
        if (to == null) return;
        Component text = Component.translatable("create_coglings.train." + what, to.name);
        for (LivingEntity r : all) if (r instanceof Player p) p.displayClientMessage(text, true);
        BlockPos at = to.getBlockEntityPos();
        if (at == null || to.getBlockEntityDimension() != level.dimension()) return;
        Component comes = Component.translatable("create_coglings.train.comes." + what, t.name, to.name);
        for (Player p : level.players()) if (!aboard.contains(p.getUUID()) && p.position().distanceTo(Vec3.atCenterOf(at)) < HEARD) p.displayClientMessage(comes, true);
    }
}
