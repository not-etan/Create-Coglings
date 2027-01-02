package net.coglings.entity;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.UUID;
import javax.annotation.Nullable;
import net.coglings.CoglingsConfig;
import net.coglings.ModRegistry;
import net.coglings.Upgrade;
import net.coglings.route.Cars;
import net.coglings.entity.job.GuardJob;
import net.coglings.entity.job.MaintainJob;
import net.coglings.entity.job.Tending;
import net.coglings.ships.Ships;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.vehicle.Boat;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.Vec3;

/**
 * The few that come along with a player who held a Lead out to them. They run when they fall behind, for no more than walking costs: picked up with a
 * wrench they would travel for nothing. What speaks for walking is that they carry, and lend a hand. They don't appear out of thin air: whoever loses them goes back for them.
 */
public final class Party {
    private static final double LOST = 56, NEAR = 6, CAMP = 8, LEAVE = 24;
    private static final int REST = 100;
    private final Cogling c;
    @Nullable private UUID leader;
    private boolean running, told, rests, lost, alarmed;
    private final Tending tending;
    private final Footsteps steps;
    private final Squire squire;
    private final Stove stove;
    private final Trail trail;
    private List<Cogling> mates = List.of();
    /** Where the player stood still last, and since when. */
    private Vec3 spot = Vec3.ZERO;
    private long stood;
    /** Where the player was last time a way was looked for, and when it may look again after one that led nowhere. */
    @Nullable private BlockPos aim;
    private long again;
    private int failures, gone;
    /** The middle of where the player potters about, and since when. */
    @Nullable private Vec3 camp;
    private long since;
    @Nullable private WindingLine line;

    Party(Cogling c) {
        this.c = c;
        tending = new Tending(c);
        steps = new Footsteps(c);
        squire = new Squire(c);
        stove = new Stove(c);
        trail = new Trail(c);
    }

    public boolean isIn() { return leader != null; }
    public boolean isLedBy(Player p) { return p.getUUID().equals(leader); }
    /** The others that come along with the same player. */
    List<Cogling> mates() { return mates; }
    Trail trail() { return trail; }

    // ------------------------------------------------------------------------------------------------ coming and going

    /** A Lead held out to one of their own. What it has to do waits until it stays somewhere again. Sneaking ties the rope on as always. Asked on both sides. */
    boolean isAskedAlong(Player p, InteractionHand hand) {
        return hand == InteractionHand.MAIN_HAND && p.getItemInHand(hand).is(Items.LEAD) && !p.isShiftKeyDown() && !p.isFakePlayer() && !c.isLeashed() && Cogling.isFriend(c.level(), c.getOwnerUUID(), p) && CoglingsConfig.get(CoglingsConfig.PORTER);
    }

    /** True when it comes along now. */
    boolean ask(Player p) {
        if (isLedBy(p)) {
            leave();
            if (c.hasCard() && c.isCarrying()) c.handOver(p); // its arms free for its own work
            c.changeForTheRoad(false);
            c.tell(p, c.hasCard() ? "back_to_work" : "stays_here");
            return false;
        }
        if (c.isAtHelm()) {
            c.tell(p, "under_way");
            return false;
        }
        int most = CoglingsConfig.PARTY_SIZE.get();
        if (size(p.getUUID()) >= most) {
            p.displayClientMessage(Component.translatable("create_coglings.cogling.party_full", most).withStyle(ChatFormatting.RED), true);
            return false;
        }
        c.halt();
        c.quitBoard();
        c.changeForTheRoad(true);
        join(p.getUUID());
        c.ride().free();
        if (c.isPassenger()) c.stopRiding();
        c.salute();
        greet(p);
        return true;
    }

    private void greet(Player p) {
        c.tell(p, c.isPaused() ? "comes_along_paused" : isBodyguard() ? c.has(Upgrade.PLATING) ? "comes_along_guard" : "comes_along_unfit" : c.isMechanic() ? "comes_along_mechanic" : "comes_along");
    }

    private boolean isBodyguard() { return c.workJob() instanceof GuardJob; }

    private void join(UUID player) {
        leave();
        c.offShift().end();
        leader = player;
        c.travel().forget();
        c.getNavigation().stop();
    }

    void leave() {
        if (alarmed) c.setAt(Component.empty());
        leader = null;
        aim = null;
        camp = null;
        running = told = rests = lost = alarmed = false;
        tending.stop();
        steps.forget();
        squire.forget();
        stove.forget();
        trail.forget();
        failures = gone = 0;
        endLine();
    }

    /** Put down by the player it came along with before it was picked up: it knows them still. */
    void comeBack(Player p) {
        if (leader == null) return;
        if (!isLedBy(p) || size(leader) > CoglingsConfig.PARTY_SIZE.get() || !CoglingsConfig.get(CoglingsConfig.PORTER)) leave();
        else {
            c.changeForTheRoad(true);
            greet(p);
        }
    }

    private int size(UUID player) { return ((ServerLevel) c.level()).getEntities(ModRegistry.COGLING.get(), o -> o.isAlive() && player.equals(o.party().leader)).size(); }

    void save(CompoundTag t) {
        if (leader == null) return;
        t.putUUID("Leader", leader);
        if (told) t.putBoolean("LeaderTold", true);
        trail.save(t);
    }

    void load(CompoundTag t) {
        leave();
        if (!t.hasUUID("Leader")) return;
        leader = t.getUUID("Leader");
        told = t.getBoolean("LeaderTold");
        trail.load(t);
    }

    // ------------------------------------------------------------------------------------------------ on the way

    @Nullable
    private Player player() {
        Player p = leader == null ? null : c.level().getPlayerByUUID(leader);
        return p != null && p.isAlive() && !p.isSpectator() && p.distanceToSqr(c) <= LOST * LOST ? p : null;
    }

    /** Once every tick, before anything else: whether the player stays around here for a while. */
    void look() {
        boolean fought = alarmed;
        running = alarmed = false;
        lookAround();
        if (fought && !alarmed) c.setAt(Component.empty()); // the name of who it fought
    }

    private void lookAround() {
        if (leader == null) return;
        Player p = player();
        lost = p == null;
        if (lost) {
            camp = null;
            rests = false;
            if (++gone >= 40) tellLost(); // whatever it is doing, and also when its spring has run down
            return;
        }
        gone = 0;
        steps.watch(p);
        long now = c.level().getGameTime();
        if (camp == null || camp.distanceToSqr(p.position()) > CAMP * CAMP) {
            camp = p.position();
            since = now;
        }
        rests = now - since >= REST && p.distanceToSqr(c) < LEAVE * LEAVE;
        if (spot.distanceToSqr(p.position()) > 1.5 * 1.5) {
            spot = p.position();
            stood = now;
        }
        if (c.tickCount % 20 == 0) trail.watch(p, rests);
        if (c.tickCount % 20 == 0) mates = c.level().getEntitiesOfClass(Cogling.class, p.getBoundingBox().inflate(24), o -> o.isAlive() && o.party().isLedBy(p));
        alarmed = c.tension() > 0 && !c.isPaused() && c.workJob() instanceof GuardJob g && g.watchOver(p, mates);
    }

    /** Both came along with the same player. */
    boolean isWith(Cogling o) { return leader != null && leader.equals(o.party().leader); }

    /** Two at a door at once would wedge each other in it for good, so they slip past each other. Once they stand, they make room. */
    boolean isHurryingWith(Cogling o) { return leader != null && leader.equals(o.party().leader) && (c.status() == CoglingStatus.WALKING || o.status() == CoglingStatus.WALKING); }

    /** No time for a dock: its player is on the move. */
    boolean isOnTheMove() { return leader != null && !lost && (!rests || alarmed || trail.isLeading()); }
    boolean isTending() { return tending.isBusy(); }
    boolean isResting() { return leader != null && (rests || lost); }

    /** On top of its own speed, so that it is as fast as set, with Quickstep Gears or without. A mob's real speed goes with the square of this. */
    private double pace() { return Math.max(1, Math.sqrt(CoglingsConfig.PARTY_PACE.get() / c.stride().haste())); }

    /** At the heels of its player. */
    CoglingStatus follow() {
        Player p = player();
        if (p == null) {
            c.getNavigation().stop();
            aim = null;
            return CoglingStatus.LEFT_BEHIND;
        }
        if (told) { // found again
            told = false;
            c.salute();
        }
        if (c.tickCount % 100 == 0 && size(leader) > CoglingsConfig.PARTY_SIZE.get()) { // some were left behind while others joined: the last ones to come stay where they are
            leave();
            c.tell(p, "stays_here");
            return CoglingStatus.IDLE;
        }
        if (c.isPorter() && !c.hasWorkOnTheRoad() && (c.tickCount + c.getId()) % 10 == 0) gather(p);
        if (c.trade() == net.coglings.card.Trade.PORTER && p instanceof ServerPlayer s) attend(s);
        if (alarmed && c.workJob() instanceof GuardJob g) {
            aim = null;
            return g.defend();
        }
        if (!steps.isWith(p)) return changeSides(p);
        if (trail.isLeading() && !c.isPassenger() && p instanceof ServerPlayer s) {
            aim = null;
            return trail.lead(s);
        }
        if (c.hasWorkOnTheRoad() && c.workJob() instanceof MaintainJob m && m.along(p, mates.stream().noneMatch(o -> o.party().alarmed)) instanceof CoglingStatus s) {
            aim = null;
            return s;
        }
        if (c.isMechanic() && !c.isPassenger() && c.level().getGameTime() - stood >= 20 && p.distanceToSqr(c) < CAMP * CAMP && mates.stream().noneMatch(o -> o.party().alarmed)) {
            CoglingStatus s = tending.tick(mates);
            if (s != null) {
                aim = null;
                return s;
            }
        } else tending.stop();
        double far = Math.sqrt(p.distanceToSqr(c)), heel = 2.5 + c.getId() % 4 * 0.5; // not all in one spot
        if (c.isPassenger()) {
            if (Ride.isSeat(c.getVehicle()) && !p.isPassenger() && far > NEAR) c.stopRiding();
            return CoglingStatus.FOLLOWING;
        }
        if (far <= NEAR && c.tickCount % 10 == 0 && p.getVehicle() instanceof Entity v && (v instanceof Boat || Cars.isCar(v)) && c.startRiding(v)) return CoglingStatus.RIDING; // there is a place beside its player
        if (far <= heel) {
            if (aim != null && (c.getNavigation().isDone() || far <= 2)) {
                c.travel().stop();
                aim = null;
            }
            failures = 0;
            c.getLookControl().setLookAt(p, 30F, 30F);
            return aim == null ? CoglingStatus.FOLLOWING : CoglingStatus.WALKING;
        }
        long now = c.level().getGameTime();
        if (now < again) return CoglingStatus.LEFT_BEHIND;
        BlockPos at = Ships.blockAt(p);
        if (aim == null || !c.travel().lift().isBusy() && (p.onGround() || p.isInWater() || p.isPassenger()) && aim.distSqr(at) > Math.max(2, far * far / 16)) { // where a jump ends is where it goes, and far away a few steps make no difference
            if (!Objects.equals(Ships.under(p), c.travel().side())) return CoglingStatus.WALKING; // just stepping over
            aim = at;
        }
        return walk(Math.min(heel, 3) - 0.5, far);
    }

    /** What someone who comes along does on the side, each by its specialty. Coming along is its work, so it also learns from that. */
    private void attend(ServerPlayer p) {
        if (c.is(net.coglings.Specialty.TOOL_ROLL)) squire.tick(p);
        stove.tick(p, rests && p.distanceToSqr(c) < CAMP * CAMP);
        if (c.tickCount % 20 == 0) trail.light();
        if (c.tickCount % 100 == 0 && !rests) c.mastery().learn(net.coglings.card.Job.HAUL);
    }

    /** Aboard a ship its player has left, or the other way round. */
    private CoglingStatus changeSides(Player p) {
        tending.stop();
        long now = c.level().getGameTime();
        if (c.isPassenger() && (p.isPassenger() || !Ride.isSeat(c.getVehicle()))) return CoglingStatus.FOLLOWING;
        BlockPos edge = steps.edge();
        boolean stuck = edge == null || now < again;
        if ((c.tickCount + c.getId() * 3) % 10 == 0 && !c.travel().lift().isBusy() && steps.cross(p, stuck)) { // one after the other, not all in the same moment
            aim = null;
            failures = 0;
            again = 0;
            return CoglingStatus.WALKING;
        }
        if (stuck) {
            c.travel().stop();
            return CoglingStatus.LEFT_BEHIND;
        }
        if (c.isPassenger()) c.stopRiding();
        aim = edge;
        return walk(1.5, Math.sqrt(p.distanceToSqr(c)));
    }

    private CoglingStatus walk(double range, double far) {
        long now = c.level().getGameTime();
        switch (c.travel().near(aim, range)) {
            case FAILED -> {
                aim = null;
                again = now + Math.min(200, 20L << Math.min(4, failures++));
                return CoglingStatus.LEFT_BEHIND;
            }
            case ARRIVED -> {
                aim = null;
                return CoglingStatus.FOLLOWING;
            }
            case MOVING -> { }
        }
        failures = 0;
        running = far > NEAR && !c.travel().chain().isOn() && !c.travel().lift().isBusy();
        c.getNavigation().setSpeedModifier(running ? pace() : 1);
        return CoglingStatus.WALKING;
    }

    /** What the player walks over and has no room for goes into its crate. What they threw away stays away. */
    private void gather(Player p) {
        if (p.isCreative() || p.getInventory().getFreeSlot() >= 0 || p.distanceToSqr(c) > CAMP * CAMP) return;
        int reach = c.has(net.coglings.Upgrade.MAGNET) ? net.coglings.entity.job.Magnet.range(c) : 1;
        for (ItemEntity e : c.level().getEntitiesOfClass(ItemEntity.class, p.getBoundingBox().inflate(reach, reach > 1 ? 2 : 0.5, reach), e -> e.isAlive() && !e.hasPickUpDelay() && e.getOwner() != p)) {
            ItemStack s = e.getItem().copy();
            int before = s.getCount();
            if (p.getInventory().getSlotWithRemainingSpace(s) >= 0 || !Squire.takes(c, s) || !c.carryFor(s)) continue;
            p.take(e, before - s.getCount());
            if (s.isEmpty()) e.discard();
            else e.setItem(s);
        }
    }

    /** One word to the player, and where to look. */
    private void tellLost() {
        if (told || leader == null || c.level().getServer() == null || !(c.level().getServer().getPlayerList().getPlayer(leader) instanceof ServerPlayer p) || !p.isAlive()) return;
        told = true;
        p.sendSystemMessage(Component.translatable("create_coglings.cogling." + (c.tension() > 0 ? "lost_you" : "lost_wound_down"), c.getDisplayName(), c.getBlockX(), c.getBlockY(), c.getBlockZ()).withStyle(ChatFormatting.GOLD));
    }

    /** The place it stands in goes to sleep. */
    void asleep() { if (leader != null && player() == null) tellLost(); }

    /** Into the boat its player sits in, and into no other. */
    boolean mayRide(Entity vehicle) { return leader == null || Ride.isSeat(vehicle) || vehicle.getPassengers().stream().anyMatch(this::isLeader); }
    /** Its player has got out of the boat or cart they shared. */
    boolean wantsOut() { return leader != null && player() instanceof Player p && !p.isPassenger(); }
    private boolean isLeader(Entity e) { return e.getUUID().equals(leader); }

    // ------------------------------------------------------------------------------------------------ one key for all

    /**
     * The player turns the key of one, and it passes the turning on to the next. Each further one makes every turn worth a little less to each of them: it takes longer than winding one,
     * and much less long than winding them one by one. False when there is nobody else to wind, or nothing to do.
     */
    boolean windAll(Player p) {
        double reach = CoglingsConfig.PARTY_WIND_RANGE.get();
        if (!isLedBy(p) || reach <= 0) return false;
        List<Cogling> all = new ArrayList<>(c.level().getEntitiesOfClass(Cogling.class, c.getBoundingBox().inflate(reach), o -> o != c && o.isAlive() && o.party().isLedBy(p) && !o.isPassenger() && o.distanceToSqr(c) <= reach * reach && Objects.equals(Ships.under(o), Ships.under(c))));
        if (all.isEmpty()) return false;
        all.add(0, c);
        List<Cogling> needy = all.stream().filter(o -> o.tension() < o.maxTension()).toList();
        if (needy.isEmpty()) return false;
        int turn = Math.max(1, (int) Math.round(CoglingsConfig.HAND_WIND.get() / (1 + CoglingsConfig.PARTY_WIND_MORE.get() * (needy.size() - 1))));
        for (Cogling o : needy) {
            o.rewind(turn);
            o.showTurn();
        }
        p.causeFoodExhaustion(CoglingsConfig.HAND_EXHAUSTION.get().floatValue());
        if (line == null || line.isOver()) line = WindingLine.of(all, p);
        line.turned();
        for (Cogling o : line.members()) o.party().line = line;
        boolean done = needy.stream().allMatch(o -> o.tension() >= o.maxTension());
        c.say(done ? Noise.WOUND : Noise.WIND);
        if (done) for (Cogling o : all) o.cheer();
        float least = all.stream().map(Cogling::wound).min(Float::compare).orElse(1F);
        p.displayClientMessage(Component.translatable("create_coglings.cogling.party_wound", all.size(), Math.round(least * 100)), true);
        return true;
    }

    /** What it does while it stands in the line, or null. */
    @Nullable
    CoglingStatus inLine() {
        if (line == null) return null;
        if (alarmed || line.isOver() || c.isPaused() || c.isPassenger()) {
            endLine();
            return null;
        }
        return line.tick(c);
    }

    private void endLine() {
        if (line != null) c.setAhead(null);
        line = null;
    }
}
