package net.coglings.entity;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import javax.annotation.Nullable;
import net.coglings.Specialty;
import net.coglings.Talent;
import net.coglings.card.Trade;
import net.coglings.entity.job.Ring;
import net.coglings.ships.Ships;
import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.animal.WaterAnimal;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.Vec3;

/** A deckhand with a life ring watches who is on deck. Whoever falls off while the ship goes on is pulled back to where they last stood. Sneaking says no. */
final class SafetyLine {
    private static final int EVERY = 5, SOULS_EVERY = 20, LONG = 200, COST = 400, REST = 200;
    private static final double FAR = 64, FELL = 4, LEFT = 12, DRIFTS = 1;
    /** On whoever was pulled back: until when nobody does it again. */
    private static final String CAUGHT = "create_coglings:caught";
    private final Cogling c;
    /** Where somebody last stood on deck, on the ship, and when. */
    private record Place(Vec3 at, long when) {}
    private final Map<UUID, Place> crew = new HashMap<>();
    @Nullable private UUID ship;
    @Nullable private Vec3 was;
    private boolean sails;

    SafetyLine(Cogling c) { this.c = c; }

    /** Every tick, whatever it is doing. */
    void tick() {
        if (c.tickCount % EVERY != 0) return;
        UUID on = c.trade() == Trade.DECKHAND && c.is(Specialty.LIFE_RING) && c.isAwake() ? c.aboard().ship() : null;
        if (on == null || !on.equals(ship)) {
            crew.clear();
            was = null;
            sails = false;
            ship = on;
            if (on == null) return;
        }
        Ring.fish(c);
        ServerLevel level = (ServerLevel) c.level();
        long now = level.getGameTime();
        if (c.tickCount % SOULS_EVERY == 0) {
            Vec3 is = Ships.place(level, ship);
            sails = was != null && is != null && is.distanceTo(was) > DRIFTS;
            was = is;
            if (c.knows(Talent.EVERY_SOUL)) for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, c.getBoundingBox().inflate(16), e -> !(e instanceof Player) && !(e instanceof Cogling) && !(e instanceof Enemy) && !(e instanceof WaterAnimal))) look(level, e, now);
        }
        for (Player p : level.players()) if (!p.isSpectator() && !p.isCreative()) look(level, p, now);
        if (crew.isEmpty()) return;
        for (Map.Entry<UUID, Place> m : Map.copyOf(crew).entrySet()) {
            if (!(level.getEntity(m.getKey()) instanceof LivingEntity e) || !e.isAlive() || now - m.getValue().when > LONG) crew.remove(m.getKey());
            else if (m.getValue().when < now && !ship.equals(Ships.under(e))) watch(level, e, m.getValue(), now);
        }
    }

    private void look(ServerLevel level, LivingEntity e, long now) {
        if (!e.onGround() || !ship.equals(Ships.under(e)) || Ships.tilt(level, ship) > 30) return;
        Vec3 at = Ships.aboard(level, ship, e.position());
        if (at != null) crew.put(e.getUUID(), new Place(at, now));
    }

    private void watch(ServerLevel level, LivingEntity e, Place last, long now) {
        boolean flies = e.isFallFlying() || e.hasEffect(MobEffects.SLOW_FALLING) || e.hasEffect(MobEffects.LEVITATION) || e.getItemBySlot(EquipmentSlot.CHEST).is(Items.ELYTRA) || e instanceof Player p && p.getAbilities().flying;
        if (e.onGround() || e.isPassenger() || e.isShiftKeyDown() || flies) { // ashore, or on purpose
            crew.remove(e.getUUID());
            return;
        }
        Vec3 deck = Ships.ashore(level, ship, last.at);
        if (deck == null) return;
        double far = deck.distanceTo(e.position());
        if (far > (c.knows(Talent.LONG_LINE) ? 2 * FAR : FAR) || !(e.fallDistance > FELL || e.isInWater() && (sails || far > LEFT)) || e.getPersistentData().getLong(CAUGHT) > now) return;
        if (!Ring.mayTake(c, e)) {
            crew.remove(e.getUUID());
            return;
        }
        Vec3 to = level.noCollision(e, e.getDimensions(e.getPose()).makeBoundingBox(deck.add(0, 0.1, 0))) ? deck : c.position();
        Toss.show(c, e.blockPosition(), Items.LEAD.getDefaultInstance(), true);
        level.playSound(null, e.blockPosition(), SoundEvents.CHAIN_PLACE, SoundSource.NEUTRAL, 1, 0.8F);
        e.getPersistentData().putLong(CAUGHT, now + REST);
        e.stopRiding();
        e.teleportTo(to.x, to.y + 0.1, to.z);
        e.setDeltaMovement(Vec3.ZERO);
        e.hurtMarked = true;
        level.playSound(null, e.blockPosition(), SoundEvents.CHAIN_PLACE, SoundSource.NEUTRAL, 1, 0.9F);
        level.sendParticles(ParticleTypes.POOF, e.getX(), e.getY() + 0.3, e.getZ(), 8, 0.3, 0.3, 0.3, 0.02);
        Ring.saved(c, e, COST);
        crew.put(e.getUUID(), new Place(last.at, now));
        if (e instanceof Player p) p.displayClientMessage(Component.translatable("create_coglings.cogling.caught", c.getDisplayName()).withStyle(ChatFormatting.GREEN), true);
    }
}
