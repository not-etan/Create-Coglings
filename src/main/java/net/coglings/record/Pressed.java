package net.coglings.record;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.resources.ResourceLocation;

/** The melody of another mod that was pressed onto a record. Only its name: the notes stay with that mod and are looked up when it plays. */
public record Pressed(ResourceLocation id, String title) {
    static final int LONGEST_TITLE = 80;
    public static final Codec<Pressed> CODEC = RecordCodecBuilder.create(i -> i.group(ResourceLocation.CODEC.fieldOf("id").forGetter(Pressed::id), Codec.STRING.fieldOf("title").forGetter(Pressed::title)).apply(i, Pressed::new));
    public static final StreamCodec<ByteBuf, Pressed> STREAM_CODEC = StreamCodec.composite(ResourceLocation.STREAM_CODEC, Pressed::id, ByteBufCodecs.STRING_UTF8, Pressed::title, Pressed::new);

    static String shorten(String title) { return title.length() <= LONGEST_TITLE ? title : title.substring(0, LONGEST_TITLE - 3) + "..."; }
}
