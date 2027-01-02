package net.coglings.entity;

import com.simibubi.create.AllSoundEvents;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import net.coglings.CoglingsConfig;
import net.coglings.ModRegistry;
import net.coglings.Upgrade;
import net.coglings.record.Mood;
import net.coglings.record.Records;
import net.minecraft.ChatFormatting;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import javax.annotation.Nullable;

/** The record in a Cogling's Pocket Jukebox, when it plays, and who keeps time with it. Server side; what clients hear follows from a few bits. */
final class PocketJukebox {
    static final int PLAYING = 1, IN_TIME = 2, MOOD = 2; // the mood is in the two bits from there on
    /** Ticks: how long a break may be, how often it looks around, and how long the beat stays in the legs. */
    private static final int BREAK = 200, LOOK = 40, LINGER = 60;
    private static final int APART = 16, CREW = 3;

    private final Cogling c;
    private int still, inTimeUntil;
    private Mood mood = Mood.LIVELY;
    /** Who plays what it hears: another tune with another mood has to wait until this one is over. */
    private int from = -1;

    PocketJukebox(Cogling c) { this.c = c; }

    /** Every tick, whatever it is doing. */
    void tick() {
        boolean plays = c.isPlaying();
        if (!c.has(Upgrade.JUKEBOX) || c.record().isEmpty()) plays = false;
        else {
            boolean look = (c.tickCount + c.getId()) % LOOK == 0;
            if (look) change();
            still = c.isBusy() || isAlarmed() || c.status() == CoglingStatus.FIGHTING ? 0 : isOff() ? BREAK : Math.min(BREAK, still + 1);
            if (still >= BREAK) plays = false;
            else if (look && (plays || still == 0)) plays = !isDrownedOut(plays);
            if (plays && look) {
                Mood m = Mood.of(c.registryAccess(), c.record());
                if (keepTime(c, m) >= CREW) {
                    c.award("music");
                    if (m == Mood.CALM) c.award("step/calm");
                }
            }
        }
        boolean inTime = c.tickCount < inTimeUntil;
        c.showMusic((plays ? PLAYING : 0) | (inTime ? IN_TIME | mood.ordinal() << MOOD : 0));
        c.stride().setMusic(inTime ? mood : null);
    }

    // ------------------------------------------------------------------------------------------------ the better one, with a record for each mood

    /** What is not in the player. At most one of each mood. */
    private final List<ItemStack> shelf = new ArrayList<>();
    private int alarmedUntil, changedAt = -HOLDS;
    private boolean tired;
    private static final int HOLDS = 400, AFTER = 200, LATELY = 100;
    private static final double LOW = 0.4, RESTED = 0.6;

    private boolean isAlarmed() { return c.tickCount < alarmedUntil && !c.isPaused() && c.tension() > 0; }
    private Mood moodOf(ItemStack s) { return Mood.of(c.registryAccess(), s); }

    /** The stirring one while anybody around fights, the calm one while the crew is low on winding, and the lively one for everything else. */
    private void change() {
        if (!c.has(Upgrade.PRECISION_JUKEBOX) || shelf.isEmpty()) {
            alarmedUntil = 0;
            return;
        }
        int r = CoglingsConfig.MUSIC_RANGE.get();
        double wound = 0;
        int n = 0;
        for (Cogling o : c.level().getEntities(ModRegistry.COGLING.get(), c.getBoundingBox().inflate(r), o -> o.isAlive() && isMate(c, o) && o.distanceToSqr(c) <= r * r)) {
            if (o.status() == CoglingStatus.FIGHTING || o.getLastHurtMob() != null && o.tickCount - o.getLastHurtMobTimestamp() < LATELY) alarmedUntil = c.tickCount + AFTER;
            if (!o.isBusy()) continue;
            wound += o.wound();
            n++;
        }
        if (c.getOwner() instanceof Player p && p.level() == c.level() && p.distanceToSqr(c) <= r * r && p.getLastHurtByMob() instanceof net.minecraft.world.entity.monster.Enemy && p.tickCount - p.getLastHurtByMobTimestamp() < LATELY) alarmedUntil = c.tickCount + AFTER;
        if (n > 0) tired = wound / n < (tired ? RESTED : LOW);
        Mood want = isAlarmed() ? Mood.STIRRING : tired ? Mood.CALM : Mood.LIVELY;
        if (c.tickCount - changedAt < HOLDS && want != Mood.STIRRING) return; // a song is not cut off after a few bars
        for (Mood m : new Mood[] {want, Mood.LIVELY, Mood.CALM}) {
            if (moodOf(c.record()) == m) return;
            for (int i = 0; i < shelf.size(); i++) if (moodOf(shelf.get(i)) == m) {
                ItemStack next = shelf.get(i);
                shelf.set(i, c.record());
                set(next);
                changedAt = c.tickCount;
                return;
            }
        }
    }

    /** For when there is no more room for them. */
    void clearShelf(Player p) {
        for (ItemStack s : shelf) p.getInventory().placeItemBackInInventory(s);
        shelf.clear();
    }

    void save(CompoundTag t) {
        if (!c.record().isEmpty()) t.put("Record", c.record().save(c.registryAccess()));
        if (shelf.isEmpty()) return;
        ListTag l = new ListTag();
        for (ItemStack s : shelf) l.add(s.save(c.registryAccess()));
        t.put("Records", l);
    }

    void load(CompoundTag t) {
        set(ItemStack.parseOptional(c.registryAccess(), t.getCompound("Record")));
        shelf.clear();
        for (Tag s : t.getList("Records", Tag.TAG_COMPOUND)) if (ItemStack.parseOptional(c.registryAccess(), (CompoundTag) s) instanceof ItemStack r && !r.isEmpty()) shelf.add(r);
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

    /** All of its owner's Coglings that hear it work in time for the next few seconds, itself included. More music doesn't make it more, and the first one that is heard counts. Returns how many they are. */
    static int keepTime(Cogling from, Mood mood) {
        int r = CoglingsConfig.MUSIC_RANGE.get();
        if (r <= 0) return 0;
        var crew = from.level().getEntities(ModRegistry.COGLING.get(), from.getBoundingBox().inflate(r), o -> o.isAlive() && isMate(from, o) && o.distanceToSqr(from) <= r * r);
        for (Cogling o : crew) o.jukebox().hear(from, mood);
        return crew.size();
    }

    private void hear(Cogling by, Mood mood) {
        if (c.tickCount < inTimeUntil && from != by.getId() && by != c) return;
        from = by.getId();
        this.mood = mood;
        inTimeUntil = c.tickCount + LINGER;
    }

    @Nullable
    static Mood mood(int bits) { return (bits & IN_TIME) == 0 ? null : Mood.values()[Math.min(bits >> MOOD & 3, Mood.values().length - 1)]; }

    /** What is left to pay of a cost. */
    double save(double tension) { return c.mood() == Mood.CALM ? tension * (1 - CoglingsConfig.CALM_SAVING.get()) : tension; }

    /** A player hands it a record and gets the last one back. */
    void put(Player p, ItemStack held) {
        if (!c.has(Upgrade.JUKEBOX)) {
            AllSoundEvents.DENY.playOnServer(c.level(), c.blockPosition(), 0.6F, 1F);
            p.displayClientMessage(Component.translatable("create_coglings.cogling.needs_jukebox", c.getDisplayName(), Upgrade.JUKEBOX.item().getDescription()).withStyle(ChatFormatting.RED), true);
            return;
        }
        ItemStack old = c.record(), next = held.copyWithCount(1);
        held.consume(1, p);
        if (c.has(Upgrade.PRECISION_JUKEBOX) && !old.isEmpty() && moodOf(old) != moodOf(next)) { // that one stays, and only another of the same mood makes room
            ItemStack same = shelf.stream().filter(s -> moodOf(s) == moodOf(next)).findFirst().orElse(ItemStack.EMPTY);
            shelf.remove(same);
            shelf.add(old);
            old = same;
        }
        set(next);
        if (!old.isEmpty()) p.getInventory().placeItemBackInInventory(old);
        c.playSound(SoundEvents.ITEM_FRAME_ADD_ITEM, 0.8F, 1.3F);
        p.displayClientMessage(Component.translatable("create_coglings.cogling.new_record", c.getDisplayName(), Records.title(c.registryAccess(), next), Mood.of(c.registryAccess(), next).word()).withStyle(ChatFormatting.GREEN), true);
    }

    /** Back to the player. False when there is none. */
    boolean take(Player p) {
        ItemStack s = c.record();
        if (s.isEmpty()) return false;
        set(shelf.isEmpty() ? ItemStack.EMPTY : shelf.remove(0));
        p.getInventory().placeItemBackInInventory(s);
        c.playSound(SoundEvents.ITEM_FRAME_REMOVE_ITEM, 0.8F, 1.3F);
        return true;
    }

    /** Clients compare the records, and start the new one. */
    void set(ItemStack s) { c.showRecord(s); }
}
