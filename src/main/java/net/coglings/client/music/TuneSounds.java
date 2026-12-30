package net.coglings.client.music;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;
import javax.annotation.Nullable;
import net.coglings.Coglings;
import net.coglings.entity.Cogling;
import net.coglings.music.Barrel;
import net.coglings.music.WorkTunes;
import net.coglings.record.Pressed;
import net.coglings.record.Records;
import net.coglings.record.Tunes;
import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.AbstractSoundInstance;
import net.minecraft.client.resources.sounds.AbstractTickableSoundInstance;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.client.sounds.AudioStream;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.JukeboxSong;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.network.PacketDistributor;

/** All music of this mod on the client: who plays, where its notes come from, and what turns them into sound. */
public final class TuneSounds {
    private static final int HEARD = 32, LOST = 44, MOST = 4, GAP = 50, AT_ONCE = 60, KEPT = 24;
    /** Samples handed to the sound card so far; for tests. */
    public static volatile long played;
    /** With the usual 16 blocks of a sound this makes 24. */
    private static final float VOLUME = 1.5F;

    private TuneSounds() {}

    public static void init() {
        Cogling.heard = TuneSounds::hear;
        Tunes.arrived = TuneSounds::arrived;
        NeoForge.EVENT_BUS.addListener((ClientTickEvent.Post e) -> tidy());
        NeoForge.EVENT_BUS.addListener((ClientPlayerNetworkEvent.LoggingOut e) -> forget());
    }

    // ------------------------------------------------------------------------------------------------ where the sound comes from

    /** Knows which melody it plays, so nobody has to look what lies in a jukebox there. */
    private interface Melodious { @Nullable ResourceLocation melody(); }

    /** On a ship, Sable puts its own sound around each other one and tells where it is in the world. The jukebox stands in the ship's own space, and only the sound inside knows that place. */
    private static SoundInstance unwrap(SoundInstance s) {
        if (!s.getClass().getName().equals("dev.ryanhcode.sable.sound.MovingSoundInstanceDelegate")) return s;
        try {
            return s.getClass().getField("instance").get(s) instanceof SoundInstance in ? in : s;
        } catch (ReflectiveOperationException | LinkageError e) {
            return s;
        }
    }

    /** The sound of one of our songs, wherever it plays: also in a Jukebox of the game or another mod. Null for all others. */
    @Nullable
    public static CompletableFuture<AudioStream> stream(SoundInstance s) {
        ResourceLocation l = s.getLocation();
        if (!l.getNamespace().equals(Coglings.ID) || !l.getPath().startsWith(Records.SOUND)) return null;
        if (l.getPath().equals(Records.RIBBITS)) return CompletableFuture.supplyAsync(RibbitBand::open, Util.ioPool());
        if (l.getPath().equals(Records.MELODIES)) {
            SoundInstance in = unwrap(s);
            ResourceLocation id = in instanceof Melodious m ? m.melody() : null;
            return id != null ? melody(id) : ask(new Tunes.Ask(Optional.empty(), Optional.of(BlockPos.containing(in.getX(), in.getY(), in.getZ()))));
        }
        var tune = WorkTunes.ALL.get(l.getPath().substring(Records.SOUND.length()));
        return tune == null ? null : CompletableFuture.<AudioStream>supplyAsync(() -> new OrganSound(tune.get()), Util.backgroundExecutor()).exceptionally(e -> {
            Coglings.LOG.error("The street organ can't play {}", l, e);
            return OrganSound.SILENCE;
        });
    }

    private static final Map<ResourceLocation, Barrel> KNOWN = new LinkedHashMap<>(16, 0.75F, true) {
        @Override protected boolean removeEldestEntry(Map.Entry<ResourceLocation, Barrel> e) { return size() > KEPT; }
    };
    private static final Map<Tunes.Ask, List<CompletableFuture<AudioStream>>> ASKED = new HashMap<>();

    private static CompletableFuture<AudioStream> melody(ResourceLocation id) {
        Barrel b = KNOWN.get(id);
        return b != null ? CompletableFuture.completedFuture(new OrganSound(b)) : ask(new Tunes.Ask(Optional.of(id), Optional.empty()));
    }

    /** Without an answer it stays silent, and the channel is free again. */
    private static CompletableFuture<AudioStream> ask(Tunes.Ask a) {
        CompletableFuture<AudioStream> f = new CompletableFuture<>();
        if (ASKED.computeIfAbsent(a, k -> new ArrayList<>()).isEmpty()) PacketDistributor.sendToServer(a);
        ASKED.get(a).add(f);
        CompletableFuture.delayedExecutor(10, TimeUnit.SECONDS, Minecraft.getInstance()).execute(() -> {
            if (!f.complete(OrganSound.SILENCE)) return;
            List<CompletableFuture<AudioStream>> l = ASKED.get(a);
            if (l != null && l.remove(f) && l.isEmpty()) ASKED.remove(a);
        });
        return f;
    }

    private static void arrived(Tunes.Notes n) {
        List<CompletableFuture<AudioStream>> waiting = ASKED.remove(n.to());
        Barrel b = null;
        if (n.notes().length > 0 && n.melody().isPresent()) try {
            b = Barrel.unpack(n.notes());
            KNOWN.put(n.melody().get().id(), b);
        } catch (java.io.IOException | RuntimeException e) {
            Coglings.LOG.warn("Can't read the notes of {}", n.melody().get().id(), e);
        }
        if (waiting == null) return;
        for (CompletableFuture<AudioStream> f : waiting) f.complete(b == null ? OrganSound.SILENCE : new OrganSound(b));
        if (b != null && n.to().at().isPresent()) Minecraft.getInstance().gui.setNowPlaying(Component.literal(n.melody().map(Pressed::title).orElse("")));
    }

    // ------------------------------------------------------------------------------------------------ Coglings that play

    private static final Map<Integer, Song> SONGS = new HashMap<>();

    /** Every tick from each one that plays, as far as it is loaded here. */
    private static void hear(Cogling c) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level != c.level() || mc.player == null) return;
        if (c.getRandom().nextInt(24) == 0) c.level().addParticle(ParticleTypes.NOTE, c.getX(), c.getY() + 1.25, c.getZ(), c.getRandom().nextInt(25) / 24.0, 0, 0);
        Song s = SONGS.get(c.getId());
        int now = mc.gui.getGuiTicks();
        if (s != null) {
            if (s.fits(c) && !s.isStopped()) {
                if (mc.getSoundManager().isActive(s)) return;
                if (s.over == 0) s.over = now;
                if (now - s.over < (s.over - s.began < AT_ONCE ? 4 * GAP : GAP)) return; // over at once: there was nothing to hear, which won't change soon
            }
            mc.getSoundManager().stop(s);
            SONGS.remove(c.getId());
        }
        if (distance(mc, c) > HEARD || SONGS.size() >= MOST) return;
        JukeboxSong song = Records.song(c.registryAccess(), c.record());
        if (song == null) return;
        s = new Song(c, song);
        SONGS.put(c.getId(), s);
        mc.getSoundManager().play(s);
    }

    private static double distance(Minecraft mc, Cogling c) { return Math.sqrt(mc.gameRenderer.getMainCamera().getPosition().distanceToSqr(c.position())); }

    /** Whoever is gone, or has stopped, leaves no sound behind. */
    private static void tidy() {
        Minecraft mc = Minecraft.getInstance();
        if (SONGS.isEmpty()) return;
        SONGS.values().removeIf(s -> {
            if (mc.level != null && s.goesOn()) return false;
            mc.getSoundManager().stop(s);
            return true;
        });
    }

    private static void forget() {
        SONGS.values().forEach(Minecraft.getInstance().getSoundManager()::stop);
        SONGS.clear();
        KNOWN.clear();
        ASKED.values().forEach(l -> l.forEach(f -> f.complete(OrganSound.SILENCE)));
        ASKED.clear();
    }

    /** How many Coglings can be heard; for tests. */
    public static int playing() { return (int) SONGS.values().stream().filter(Minecraft.getInstance().getSoundManager()::isActive).count(); }

    private static final class Song extends AbstractTickableSoundInstance implements Melodious {
        private final Cogling c;
        private final ItemStack record;
        private final int began = Minecraft.getInstance().gui.getGuiTicks();
        /** When it had come to its end, 0 while it plays. */
        private int over;

        Song(Cogling c, JukeboxSong song) {
            super(song.soundEvent().value(), SoundSource.RECORDS, SoundInstance.createUnseededRandom());
            this.c = c;
            record = c.record();
            volume = VOLUME;
            follow();
        }

        boolean fits(Cogling other) { return other == c && Records.isSame(record, c.record()); }
        boolean goesOn() { return !c.isRemoved() && c.isPlaying() && fits(c) && c.level() == Minecraft.getInstance().level && distance(Minecraft.getInstance(), c) < LOST; }

        private void follow() {
            x = c.getX();
            y = c.getY() + 0.7;
            z = c.getZ();
        }

        @Override
        public void tick() {
            if (goesOn()) follow();
            else stop();
        }

        @Override public boolean canStartSilent() { return true; }
        @Override public ResourceLocation melody() { return TuneSounds.melodyOf(record); }
    }

    @Nullable
    private static ResourceLocation melodyOf(ItemStack record) {
        Pressed p = record.get(Records.MELODY.get());
        return p == null ? null : p.id();
    }

    // ------------------------------------------------------------------------------------------------ listening before pressing

    /** Close to the ear, from nowhere in the world. */
    static final class Sample extends AbstractSoundInstance implements Melodious {
        @Nullable private final ResourceLocation melody;

        Sample(ResourceLocation sound, @Nullable ResourceLocation melody) {
            super(sound, SoundSource.RECORDS, SoundInstance.createUnseededRandom());
            this.melody = melody;
            volume = 0.8F;
            relative = true;
            attenuation = SoundInstance.Attenuation.NONE;
        }

        @Override public ResourceLocation melody() { return melody; }
    }
}
