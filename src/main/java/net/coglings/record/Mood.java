package net.coglings.record;

import net.coglings.Coglings;
import net.coglings.CoglingsConfig;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.JukeboxSong;
import javax.annotation.Nullable;

/** What the music of a record does to a crew. Two tags on the songs say which are calm and which are stirring; everything else, and everything unknown, is lively. */
public enum Mood {
    /** They walk faster. */
    LIVELY("lively", 0xFFC94A),
    /** They need less winding. */
    CALM("calm", 0x7FD1E0),
    /** They hit harder and take less harm. */
    STIRRING("stirring", 0xF0806A);

    private final String id;
    private final int colour;
    private final TagKey<JukeboxSong> songs;

    Mood(String id, int colour) {
        this.id = id;
        this.colour = colour;
        songs = TagKey.create(Registries.JUKEBOX_SONG, Coglings.id(id));
    }

    public static Mood of(@Nullable HolderLookup.Provider lookup, ItemStack record) {
        var song = lookup == null || record.isEmpty() ? null : JukeboxSong.fromStack(lookup, record).orElse(null);
        return song == null ? LIVELY : song.is(CALM.songs) ? CALM : song.is(STIRRING.songs) ? STIRRING : LIVELY;
    }

    /** One word, in its color. */
    public MutableComponent word() { return Component.translatable("create_coglings.mood." + id).withColor(colour); }

    /** The word, and what it does in numbers. */
    public MutableComponent effect() {
        String key = "create_coglings.mood." + id + ".effect";
        return (switch (this) {
            case LIVELY -> Component.translatable(key, more(CoglingsConfig.get(CoglingsConfig.LIVELY_SPEED)));
            case CALM -> Component.translatable(key, Math.round(100 * CoglingsConfig.get(CoglingsConfig.CALM_SAVING)));
            case STIRRING -> Component.translatable(key, more(CoglingsConfig.get(CoglingsConfig.STIRRING_BLOWS)), Math.round(100 * CoglingsConfig.get(CoglingsConfig.STIRRING_GUARD)));
        }).withColor(colour);
    }

    private static long more(double times) { return Math.round(100 * times - 100); }
}
