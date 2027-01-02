package net.coglings.entity.job;

import java.util.ArrayList;
import java.util.List;
import javax.annotation.Nullable;
import net.coglings.Specialty;
import net.coglings.Talent;
import net.coglings.entity.Cogling;
import net.coglings.machine.Touch;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.ai.behavior.BlockPosTracker;
import net.minecraft.world.entity.ai.memory.MemoryModuleType;
import net.minecraft.world.entity.ai.memory.WalkTarget;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.level.block.entity.SignBlockEntity;
import net.minecraft.world.phys.Vec3;

/** A Guide's Flag: whoever stands beside it when it leaves a stop is its guest until the next one, and it waits for those who fall behind. Nobody has to follow, and without a guest it walks its route like any other. */
final class Tour {
    private static final int BESIDE = 4, BEHIND = 10, CLOSE = 5, GONE = 32, PATIENCE = 20 * 30, LONG_PATIENCE = 20 * 300, WAVE = 60, HEARS = 8, SIGN = 4, HEADS = 2, CALL = 20;
    private final Cogling c;
    private final List<ServerPlayer> guests = new ArrayList<>();
    private final List<Villager> villagers = new ArrayList<>();
    private int waited;
    private boolean waits;

    Tour(Cogling c) { this.c = c; }

    private ServerLevel level() { return (ServerLevel) c.level(); }
    private boolean isOn() { return c.is(Specialty.GUIDES_FLAG); }

    void forget() {
        guests.clear();
        letGo();
        waits = false;
        waited = 0;
    }

    /** It sets out. @param to the number of the stop it goes to; @param first whether its route begins here */
    void leave(int to, int of, boolean first) {
        guests.clear();
        waits = false;
        waited = 0;
        if (!isOn()) {
            letGo();
            return;
        }
        for (ServerPlayer p : level().players()) if (p.isAlive() && !p.isSpectator() && p.distanceToSqr(c) <= BESIDE * BESIDE) {
            guests.add(p);
            p.displayClientMessage(Component.translatable("create_coglings.guide.follow", c.getDisplayName(), to, of), true);
        }
        if (first && c.knows(Talent.TOUR_GROUP)) for (Villager v : level().getEntitiesOfClass(Villager.class, c.getBoundingBox().inflate(BESIDE + 1), v -> !v.isBaby() && !v.isSleeping() && !v.isTrading() && !v.isLeashed() && !v.isPassenger()))
            if (villagers.size() < HEADS && !villagers.contains(v) && Touch.allowed(v, c.hands(), false)) villagers.add(v);
        if (!guests.isEmpty() || !villagers.isEmpty()) c.salute();
    }

    /** It is there. @param last whether its route ends here */
    void arrive(int at, int of, boolean last) {
        if (!isOn()) return;
        for (ServerPlayer p : guests) if (p.distanceToSqr(c) < GONE * GONE) p.displayClientMessage(Component.translatable("create_coglings.guide.here", c.getDisplayName(), at, of), true);
        if (c.knows(Talent.TEA_BREAK)) for (ServerPlayer p : guests) if (p.distanceToSqr(c) < BEHIND * BEHIND) {
            c.toss(p.blockPosition(), com.simibubi.create.AllItems.BUILDERS_TEA.asStack(), false);
            p.addEffect(new net.minecraft.world.effect.MobEffectInstance(net.minecraft.world.effect.MobEffects.REGENERATION, 150, 1, true, false, true)); // six beats: three hearts
        }
        if (!guests.isEmpty()) c.award("guide");
        if (c.knows(Talent.STORYTELLER)) readAloud();
        if (last) letGo();
        waits = false;
    }

    private void letGo() {
        for (Villager v : villagers) if (v.isAlive()) v.getBrain().eraseMemory(MemoryModuleType.WALK_TARGET);
        villagers.clear();
    }

    /** What the sign at the stop says, for everyone near. */
    private void readAloud() {
        BlockPos here = c.blockPosition();
        SignBlockEntity near = null;
        for (BlockPos p : BlockPos.betweenClosed(here.offset(-SIGN, -1, -SIGN), here.offset(SIGN, 3, SIGN)))
            if (level().getBlockEntity(p) instanceof SignBlockEntity s && !text(s).isEmpty() && (near == null || p.distSqr(here) < near.getBlockPos().distSqr(here))) near = s;
        if (near == null) return;
        for (ServerPlayer p : level().players()) if (p.distanceToSqr(c) < HEARS * HEARS) p.sendSystemMessage(Component.translatable("create_coglings.guide.says", c.getDisplayName(), text(near)));
    }

    private static String text(SignBlockEntity s) {
        StringBuilder all = new StringBuilder();
        for (boolean front : new boolean[]{true, false}) for (Component line : s.getText(front).getMessages(false)) if (!line.getString().isBlank()) all.append(all.isEmpty() ? "" : " ").append(line.getString().trim());
        return all.toString();
    }

    /** Every tick on its way: whether it stands and waits for someone. */
    boolean waits() {
        if (!isOn()) {
            if (!villagers.isEmpty() || !guests.isEmpty()) forget();
            return false;
        }
        if (!villagers.isEmpty() && c.tickCount % CALL == 0) call();
        guests.removeIf(p -> p.isRemoved() || !p.isAlive() || p.isSpectator() || p.level() != c.level() || p.distanceToSqr(c) > GONE * GONE);
        if (c.tickCount % CALL == 0) {
            for (ServerPlayer p : guests) net.coglings.entity.Pace.share(c, p);
            for (Villager v : villagers) net.coglings.entity.Pace.share(c, v);
        }
        double farthest = 0;
        Vec3 who = null;
        for (ServerPlayer p : guests) if (p.distanceToSqr(c) > farthest) {
            farthest = p.distanceToSqr(c);
            who = p.position();
        }
        for (Villager v : villagers) if (v.distanceToSqr(c) > farthest) {
            farthest = v.distanceToSqr(c);
            who = v.position();
        }
        double most = waits ? CLOSE : BEHIND;
        if (who == null || farthest <= most * most) {
            waits = false;
            waited = Math.max(0, waited - 1); // whoever keeps up is forgiven
            return false;
        }
        waits = true;
        if (waited++ >= (c.knows(Talent.PATIENT) ? LONG_PATIENCE : PATIENCE)) { // they have other plans
            for (ServerPlayer p : guests) p.displayClientMessage(Component.translatable("create_coglings.guide.goes_on", c.getDisplayName()), true);
            guests.clear();
            letGo();
            waits = false;
            waited = 0;
            return false;
        }
        c.faceTo(who);
        if (waited % WAVE == 1) c.salute();
        return true;
    }

    /** Villagers have plans of their own, so they are reminded every second. */
    private void call() {
        villagers.removeIf(v -> !v.isAlive() || v.level() != c.level() || v.distanceToSqr(c) > GONE * GONE || v.isSleeping());
        for (Villager v : villagers) {
            if (v.isTrading()) continue;
            if (v.distanceToSqr(c) < 2.5 * 2.5) v.getBrain().eraseMemory(MemoryModuleType.WALK_TARGET);
            else v.getBrain().setMemory(MemoryModuleType.WALK_TARGET, new WalkTarget(new BlockPosTracker(c.blockPosition()), 0.7F, 1));
        }
    }

    @Nullable Component goggles() { return !waits ? null : Component.translatable("create_coglings.goggles.waits_for_guests"); }
}
