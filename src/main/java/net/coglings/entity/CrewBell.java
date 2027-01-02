package net.coglings.entity;

import java.util.List;
import java.util.Objects;
import java.util.UUID;
import javax.annotation.Nullable;
import net.coglings.CoglingsConfig;
import net.coglings.ModRegistry;
import net.coglings.ships.Ships;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.level.block.BellBlock;
import net.minecraft.world.level.block.entity.BellBlockEntity;
import net.minecraft.world.level.gameevent.GameEvent;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.event.VanillaGameEvent;

/** The ship's bell: ring it and the whole crew drops its work and holds on, ring it again and everyone goes back. On the ground it reaches the Coglings around it. */
public final class CrewBell {
    private CrewBell() {}

    public static void heard(VanillaGameEvent e) {
        if (!e.getVanillaEvent().is(GameEvent.BLOCK_CHANGE) || !(e.getLevel() instanceof ServerLevel level)) return;
        BlockPos pos = BlockPos.containing(e.getEventPosition());
        if (!(level.getBlockState(pos).getBlock() instanceof BellBlock)) return;
        if (e.getCause() instanceof LivingEntity who && !(who instanceof Player)) return; // villagers ring to warn each other
        if (e.getCause() instanceof ServerPlayer p && !p.isFakePlayer()) {
            if (level.getBlockEntity(pos) instanceof BellBlockEntity b && !p.getUUID().equals(lastRinger(level, pos))) {
                b.getPersistentData().putUUID(RINGER, p.getUUID());
                b.setChanged();
            }
            heard(level, pos, p);
        } else ring(level, pos, e.getCause() instanceof Player p ? p.getUUID() : lastRinger(level, pos), team(level, pos));
    }

    private static final String RINGER = "create_coglings:ringer";

    // ------------------------------------------------------------------------------------------------ paint is the team

    private static final String TEAM = "create_coglings:team";

    /** The colour rubbed onto this bell or Steam Whistle: only Coglings painted like it listen. Null calls everyone. */
    @Nullable
    private static DyeColor team(ServerLevel level, BlockPos pos) {
        net.minecraft.world.level.block.entity.BlockEntity b = level.getBlockEntity(pos);
        return b != null && b.getPersistentData().contains(TEAM) && CoglingsConfig.TEAMS.get() ? DyeColor.byId(b.getPersistentData().getInt(TEAM)) : null;
    }

    /** Without a colour on the bell, a dye in the caller's hand picks the team for this one call. */
    @Nullable
    private static DyeColor team(ServerLevel level, BlockPos pos, ServerPlayer p) {
        DyeColor team = team(level, pos);
        if (team != null || !CoglingsConfig.TEAMS.get()) return team;
        for (net.minecraft.world.InteractionHand h : net.minecraft.world.InteractionHand.values()) if (p.getItemInHand(h).getItem() instanceof net.minecraft.world.item.DyeItem d) return d.getDyeColor();
        return null;
    }

    private static boolean isCaller(net.minecraft.world.level.block.state.BlockState state) {
        return state.getBlock() instanceof BellBlock || state.getBlock() instanceof com.simibubi.create.content.decoration.steamWhistle.WhistleBlock;
    }

    /** A dye rubbed onto a bell or a Steam Whistle makes it call one colour. The same dye again and it calls everyone. The dye is not used up. */
    public static void painted(net.neoforged.neoforge.event.entity.player.PlayerInteractEvent.RightClickBlock e) {
        if (!(e.getItemStack().getItem() instanceof net.minecraft.world.item.DyeItem dye) || !isCaller(e.getLevel().getBlockState(e.getPos())) || !CoglingsConfig.get(CoglingsConfig.TEAMS)) return;
        e.setCanceled(true);
        e.setCancellationResult(net.minecraft.world.InteractionResult.sidedSuccess(e.getLevel().isClientSide));
        if (!(e.getLevel() instanceof ServerLevel level) || !(e.getEntity() instanceof ServerPlayer p)) return;
        net.minecraft.world.level.block.entity.BlockEntity b = level.getBlockEntity(e.getPos());
        if (b == null) return;
        boolean same = dye.getDyeColor() == team(level, e.getPos());
        if (same) b.getPersistentData().remove(TEAM);
        else b.getPersistentData().putInt(TEAM, dye.getDyeColor().getId());
        if (!p.getUUID().equals(ringer(b))) b.getPersistentData().putUUID(RINGER, p.getUUID());
        b.setChanged();
        p.displayClientMessage(same ? Component.translatable("create_coglings.team.everyone") : Component.translatable("create_coglings.team.only", name(dye.getDyeColor())), true);
        if (!same) puff(level, e.getPos(), dye.getDyeColor());
    }

    public static Component name(DyeColor c) { return Component.translatable("color.minecraft." + c.getName()).withColor(Cogling.dyeColor(c)); }

    /** A little cloud in the team's colour, so a call shows whom it is for. Seen, not heard. */
    private static void puff(ServerLevel level, BlockPos pos, DyeColor c) {
        Vec3 at = Ships.centre(level, pos);
        level.sendParticles(new net.minecraft.core.particles.DustParticleOptions(net.minecraft.world.phys.Vec3.fromRGB24(Cogling.dyeColor(c)).toVector3f(), 1.2f), at.x, at.y + 0.3, at.z, 10, 0.3, 0.3, 0.3, 0);
    }

    // ------------------------------------------------------------------------------------------------ the Steam Whistle

    /** Whoever places a Steam Whistle, or tunes it, is the one in whose name it calls. */
    public static void placed(net.neoforged.neoforge.event.level.BlockEvent.EntityPlaceEvent e) {
        if (e.getEntity() instanceof ServerPlayer p && e.getLevel() instanceof ServerLevel level && e.getPlacedBlock().getBlock() instanceof com.simibubi.create.content.decoration.steamWhistle.WhistleBlock) own(level, e.getPos(), p);
    }

    public static void tuned(net.neoforged.neoforge.event.entity.player.PlayerInteractEvent.RightClickBlock e) {
        if (e.getEntity() instanceof ServerPlayer p && !p.isFakePlayer() && e.getLevel() instanceof ServerLevel level && level.getBlockState(e.getPos()).getBlock() instanceof com.simibubi.create.content.decoration.steamWhistle.WhistleBlock) own(level, e.getPos(), p);
    }

    private static void own(ServerLevel level, BlockPos pos, ServerPlayer p) {
        if (level.getBlockEntity(pos) instanceof com.simibubi.create.content.decoration.steamWhistle.WhistleBlockEntity w && !p.getUUID().equals(ringer(w))) {
            w.getPersistentData().putUUID(RINGER, p.getUUID());
            w.setChanged();
        }
    }

    @Nullable
    private static UUID ringer(net.minecraft.world.level.block.entity.BlockEntity b) { return b.getPersistentData().hasUUID(RINGER) ? b.getPersistentData().getUUID(RINGER) : null; }

    /** A whistle got a signal. It only calls when it really blows: on a boiler that is hot. */
    public static void blown(ServerLevel level, BlockPos pos) {
        if (!CoglingsConfig.WHISTLE_BELL.get() || !(level.getBlockEntity(pos) instanceof com.simibubi.create.content.decoration.steamWhistle.WhistleBlockEntity w)) return;
        var tank = w.getTank();
        if (tank == null || tank.boiler == null || tank.boiler.activeHeat <= 0 && !tank.boiler.passiveHeat) return;
        ring(level, pos, ringer(w));
    }

    /** Redstone rings in the name of whoever last rang the bell by hand. Otherwise anybody could call off a neighbour's workshop with a bell and a clock. */
    @Nullable
    private static UUID lastRinger(ServerLevel level, BlockPos pos) {
        return level.getBlockEntity(pos) instanceof BellBlockEntity b && b.getPersistentData().hasUUID(RINGER) ? b.getPersistentData().getUUID(RINGER) : null;
    }

    /** A Signal Whistle in a player's hand does what a bell does, wherever they are. */
    public static void whistle(ServerLevel level, ServerPlayer p) { heard(level, Ships.blockAt(p), p); }

    /** While they stand in line, the bell sends them back to what they did. Otherwise a sneaking player has them line up. */
    private static void heard(ServerLevel level, BlockPos pos, ServerPlayer p) {
        DyeColor team = team(level, pos, p);
        List<? extends Cogling> crew = crew(level, pos, p.getUUID(), team), lined = crew.stream().filter(c -> c.member() != null && !c.member().isLeaving()).toList();
        if (!lined.isEmpty()) {
            lined.forEach(c -> c.member().dismiss());
            p.displayClientMessage(Component.translatable("create_coglings.cogling.bell_dismissed"), true);
        } else if (!p.isShiftKeyDown()) ring(level, pos, p.getUUID(), team);
        else if (!crew.isEmpty()) RollCall.hold(level, pos, crew, p);
    }

    /** Aboard, the bell is meant for everyone. In a village it may be meant for someone else entirely, so there only the ringer's own Coglings listen. */
    private static List<? extends Cogling> crew(ServerLevel level, BlockPos bell, @Nullable UUID ringer, @Nullable DyeColor team) {
        int paint = team == null ? 0 : Cogling.dyeColor(team);
        UUID ship = Ships.of(level, bell);
        int range = CoglingsConfig.BELL_RANGE.get();
        if (ship == null && range == 0) return List.of();
        Vec3 from = Ships.centre(level, bell);
        // someone whose own card has them ring this bell doesn't take it as an order
        // and whoever is on the road with a player has left the workshop
        return level.getEntities(ModRegistry.COGLING.get(), c -> c.isAlive() && !c.party().isIn() && (team == null || c.paint() == paint) && Objects.equals(Ships.under(c), ship)
            && (ship != null || c.getOwnerUUID() == null || c.getOwnerUUID().equals(ringer)) && (ship != null || c.position().distanceToSqr(from) <= range * range) && c.firstCard().pointAt(bell) == null && (c.spareCard() == null || c.spareCard().pointAt(bell) == null));
    }

    static void ring(ServerLevel level, BlockPos bell, @Nullable UUID ringer) { ring(level, bell, ringer, team(level, bell)); }

    static void ring(ServerLevel level, BlockPos bell, @Nullable UUID ringer, @Nullable DyeColor team) {
        List<? extends Cogling> crew = crew(level, bell, ringer, team);
        if (crew.isEmpty()) return;
        UUID ship = Ships.of(level, bell);
        int range = CoglingsConfig.BELL_RANGE.get();
        Vec3 from = Ships.centre(level, bell);
        boolean off = crew.stream().noneMatch(Cogling::isCalledOff); // a mixed crew comes back to work together
        crew.forEach(c -> c.callOff(off));
        Component text = Component.translatable("create_coglings.cogling." + (!off ? "bell_resume" : ship != null ? "bell_brace" : "bell_rest"));
        if (team != null) {
            text = Component.translatable("create_coglings.team.called", text, name(team));
            puff(level, bell, team);
        }
        double heard = ship != null ? 64 : range;
        for (ServerPlayer p : level.players()) if (p.position().distanceToSqr(from) <= heard * heard) p.displayClientMessage(text, true);
    }
}
