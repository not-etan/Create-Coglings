package net.coglings.entity;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Objects;
import javax.annotation.Nullable;
import net.coglings.CoglingsConfig;
import net.coglings.ModRegistry;
import net.minecraft.core.Holder;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.NoteBlock;

/** A short tune that a few Coglings hum together while they work. The one who started it keeps the time. */
final class WorkSong {
    static final int LEAST = 3;
    private static final int ASK_EVERY = 200, ODDS = 10, CLOSE = 10, HEARD = 24;
    private static final int REST_LEAST = 20 * 120, REST_MORE = 20 * 240;
    private static final float VOLUME = 0.3F;

    /** Notes as on a Note Block, 0 to 24, with -1 for a pause: one line each for the lead, the second voice and the bass. */
    private record Tune(int beat, int[][] parts) {}

    private static Tune tune(int beat, String... parts) {
        int[][] all = new int[parts.length][];
        for (int i = 0; i < parts.length; i++) all[i] = java.util.Arrays.stream(parts[i].trim().split("\\s+")).mapToInt(s -> s.equals(".") ? -1 : Integer.parseInt(s)).toArray();
        return new Tune(beat, all);
    }

    private static final Tune[] TUNES = {
        // a steady walk up and down
        tune(5, "13 . 15 17 20 . 17 .  18 17 15 . 13 . . .",
                "8 . 12 13 17 . 13 .  15 13 12 . 8 . . .",
                "1 . . . 8 . . .  6 . 8 . 1 . . ."),
        // heave and answer, in a minor key
        tune(4, "10 10 . 13 17 . . .  15 . 13 12 10 . . .",
                ". . 5 . . 10 13 10  . . 8 . 5 5 . .",
                "10 . . . 5 . . .  8 . 8 . 10 . . ."),
        // a turning wheel, three steps to the round
        tune(4, "12 16 19 . 16 .  17 21 19 16 . .  14 17 16 . 12 .",
                "7 . 12 . 12 .  12 . 12 12 . .  11 . 11 . 7 .",
                "0 . . 7 . .  5 . . 0 . .  7 . . 0 . ."),
        // short and cheeky
        tune(3, "15 . 15 18 . 15 22 .  20 18 . 15 . . . .",
                "10 . . 15 . 10 15 .  15 15 . 10 . . . .",
                "3 . . . 10 . . .  8 . 10 3 . . . ."),
        // slow, for the end of the day
        tune(6, "9 . 13 14 16 . 21 .  18 . 16 13 14 . 9 .",
                "4 . 9 9 13 . 13 .  14 . 13 9 11 . 4 .",
                "9 . . . 9 . . .  2 . . . 4 . 9 .")
    };

    private record Voice(Holder<SoundEvent> sound, float volume) {}
    private static final Voice[] VOICES = {new Voice(SoundEvents.NOTE_BLOCK_FLUTE, 1), new Voice(SoundEvents.NOTE_BLOCK_IRON_XYLOPHONE, 0.6F), new Voice(SoundEvents.NOTE_BLOCK_BASS, 1), new Voice(SoundEvents.NOTE_BLOCK_HAT, 0.4F)};

    private final List<Cogling> singers;
    private final Tune tune;
    private final int start;

    private WorkSong(List<Cogling> singers, Tune tune, int start) {
        this.singers = singers;
        this.tune = tune;
        this.start = start;
    }

    /** Once in ten seconds for each worker, and most of the time that is all there is to it. */
    static void maybe(Cogling c) {
        if ((c.tickCount + c.getId()) % ASK_EVERY != 0 || !CoglingsConfig.SONGS.get() || !c.isBusy() || c.tickCount < c.quietUntil || c.isInTime() || c.getRandom().nextInt(ODDS) != 0) return;
        if (c.level().hasNearbyAlivePlayer(c.getX(), c.getY(), c.getZ(), HEARD)) c.sing(begin(c));
    }

    @Nullable
    static WorkSong begin(Cogling c) {
        List<Cogling> crew = new ArrayList<>(c.level().getEntities(ModRegistry.COGLING.get(), c.getBoundingBox().inflate(CLOSE), o -> o.isAlive() && o.isBusy() && Objects.equals(o.getOwnerUUID(), c.getOwnerUUID()) && o.distanceToSqr(c) <= CLOSE * CLOSE));
        if (crew.size() < LEAST || crew.stream().anyMatch(o -> o.tickCount < o.quietUntil)) return null;
        crew.sort(Comparator.comparingDouble(o -> o.distanceToSqr(c)));
        RandomSource r = c.getRandom();
        int rest = REST_LEAST + r.nextInt(REST_MORE);
        for (Cogling o : crew) o.quietUntil = Math.max(o.quietUntil, o.tickCount + rest); // the listeners too, or a big crew would never be quiet
        return new WorkSong(List.copyOf(crew.subList(0, Math.min(VOICES.length, crew.size()))), TUNES[r.nextInt(TUNES.length)], c.tickCount);
    }

    /** False when it is over. Whoever stops working in the middle falls silent. */
    boolean tick(Cogling lead) {
        int t = lead.tickCount - start;
        if (t % 40 == 0) PocketJukebox.keepTime(lead, net.coglings.record.Mood.LIVELY);
        if (t % tune.beat != 0) return true;
        int at = t / tune.beat;
        if (at >= tune.parts[0].length) return false;
        if (singers.stream().anyMatch(Cogling::isPlaying)) return false;
        ServerLevel level = (ServerLevel) lead.level();
        for (int i = 0; i < singers.size(); i++) {
            Cogling c = singers.get(i);
            int note = i < tune.parts.length ? tune.parts[i][at] : at % 4 == 2 ? 12 : -1;
            if (note < 0 || !c.isAlive() || c.level() != level || !c.isBusy()) continue;
            // the same volume as real Note Blocks, so that one slider turns down both
            level.playSound(null, c.getX(), c.getY() + 0.7, c.getZ(), VOICES[i].sound.value(), SoundSource.RECORDS, VOLUME * VOICES[i].volume, NoteBlock.getPitchFromNote(note));
            level.sendParticles(ParticleTypes.NOTE, c.getX(), c.getY() + 1.25, c.getZ(), 0, note / 24.0, 0, 0, 1);
        }
        return true;
    }
}
