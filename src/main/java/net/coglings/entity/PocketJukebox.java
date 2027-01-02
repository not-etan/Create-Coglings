package net.coglings.entity;

import com.simibubi.create.AllSoundEvents;
import java.util.Objects;
import net.coglings.Coglings;
import net.coglings.CoglingsConfig;
import net.coglings.ModRegistry;
import net.coglings.Upgrade;
import net.coglings.record.Records;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;

/** The record in a Cogling's Pocket Jukebox, when it plays, and who keeps time with it. Server side; what clients hear follows from two bits. */
final class PocketJukebox {
    static final int PLAYING = 1, IN_TIME = 2;
    /** Ticks: how long a break may be, how often it looks around, and how long the beat stays in the legs. */
    private static final int BREAK = 200, LOOK = 40, LINGER = 60;
    private static final int APART = 16, CREW = 3;
    private static final ResourceLocation STEP = Coglings.id("music");

    private final Cogling c;
    private int still, inTimeUntil;

    PocketJukebox(Cogling c) { this.c = c; }

    /** Every tick, whatever it is doing. */
    void tick() {
        boolean plays = c.isPlaying();
        if (!c.has(Upgrade.JUKEBOX) || c.record().isEmpty()) plays = false;
        else {
            boolean look = (c.tickCount + c.getId()) % LOOK == 0;
            still = c.isBusy() || c.status() == CoglingStatus.FIGHTING ? 0 : isOff() ? BREAK : Math.min(BREAK, still + 1);
            if (still >= BREAK) plays = false;
            else if (look && (plays || still == 0)) plays = !isDrownedOut(plays);
            if (plays && look && keepTime(c) >= CREW) c.award("music");
        }
        boolean inTime = c.tickCount < inTimeUntil;
        c.showMusic((plays ? PLAYING : 0) | (inTime ? IN_TIME : 0));
        if (inTime || c.tickCount % 20 == 0) quicken(inTime);
    }

    /** No short break, but the end of its work for now. */
    private boolean isOff() {
        return c.isPaused() || c.isCalledOff() || switch (c.status()) { case UNWOUND, PAUSED, DOCKED, IDLE, AT_EASE, OFF_SHIFT, AT_THE_POOL, ROLL_CALL, FORBIDDEN, ADRIFT, WAITING, BRACED -> true; default -> false; };
    }

    /** One song at a time: whoever plays goes on, and of two that began together the older one does. */
    private boolean isDrownedOut(boolean plays) {
        return !c.level().getEntities(ModRegistry.COGLING.get(), c.getBoundingBox().inflate(APART), o -> o != c && o.isAlive() && o.isPlaying() && (!plays || o.getId() < c.getId()) && isMate(c, o) && o.distanceToSqr(c) <= APART * APART).isEmpty();
    }

    private static boolean isMate(Cogling a, Cogling b) { return Objects.equals(a.getOwnerUUID(), b.getOwnerUUID()); }

    /** All of its owner's Coglings that hear it work in time for the next few seconds, itself included. More music doesn't make it more. Returns how many they are. */
    static int keepTime(Cogling from) {
        int r = CoglingsConfig.MUSIC_RANGE.get();
        if (r <= 0) return 0;
        var crew = from.level().getEntities(ModRegistry.COGLING.get(), from.getBoundingBox().inflate(r), o -> o.isAlive() && isMate(from, o) && o.distanceToSqr(from) <= r * r);
        for (Cogling o : crew) o.jukebox().inTimeUntil = o.tickCount + LINGER;
        return crew.size();
    }

    private void quicken(boolean on) {
        var speed = c.getAttribute(Attributes.MOVEMENT_SPEED);
        if (speed == null) return;
        double more = on ? Math.sqrt(CoglingsConfig.MUSIC_SPEED.get()) - 1 : 0; // a mob's real speed goes with the square of this
        AttributeModifier now = speed.getModifier(STEP);
        if (more <= 0 ? now == null : now != null && now.amount() == more) return;
        speed.removeModifier(STEP);
        if (more > 0) speed.addTransientModifier(new AttributeModifier(STEP, more, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));
    }

    /** What is left to pay of a cost. */
    double save(double tension) { return c.isInTime() ? tension * (1 - CoglingsConfig.MUSIC_SAVING.get()) : tension; }

    /** A player hands it a record and gets the last one back. */
    void put(Player p, ItemStack held) {
        if (!c.has(Upgrade.JUKEBOX)) {
            AllSoundEvents.DENY.playOnServer(c.level(), c.blockPosition(), 0.6F, 1F);
            p.displayClientMessage(Component.translatable("create_coglings.cogling.needs_jukebox", c.getDisplayName(), Upgrade.JUKEBOX.item().getDescription()).withStyle(ChatFormatting.RED), true);
            return;
        }
        ItemStack old = c.record(), next = held.copyWithCount(1);
        held.consume(1, p);
        set(next);
        if (!old.isEmpty()) p.getInventory().placeItemBackInInventory(old);
        c.playSound(SoundEvents.ITEM_FRAME_ADD_ITEM, 0.8F, 1.3F);
        p.displayClientMessage(Component.translatable("create_coglings.cogling.new_record", c.getDisplayName(), Records.title(c.registryAccess(), next)).withStyle(ChatFormatting.GREEN), true);
    }

    /** Back to the player. False when there is none. */
    boolean take(Player p) {
        ItemStack s = c.record();
        if (s.isEmpty()) return false;
        set(ItemStack.EMPTY);
        p.getInventory().placeItemBackInInventory(s);
        c.playSound(SoundEvents.ITEM_FRAME_REMOVE_ITEM, 0.8F, 1.3F);
        return true;
    }

    /** Clients compare the records, and start the new one. */
    void set(ItemStack s) { c.showRecord(s); }
}
