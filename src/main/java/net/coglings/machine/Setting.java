package net.coglings.machine;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;

/**
 * Where a machine is set to, as two plain numbers. "value" is what the machine shows: a signal strength, degrees, 0 or 1, or the column of a Create value box.
 * "row" is the line of the value box (0 to 255), plus 256 times the number of the box. Box 0 is the machine's own control (lever, wheel, door), 1 and up are its value boxes.
 */
public record Setting(int row, int value) {
    public static final Setting OFF = new Setting(0, 0), ON = new Setting(0, 1);

    public static final Codec<Setting> CODEC = RecordCodecBuilder.create(i -> i.group(
        Codec.INT.optionalFieldOf("row", 0).forGetter(Setting::row),
        Codec.INT.fieldOf("value").forGetter(Setting::value)).apply(i, Setting::new));
    public static final StreamCodec<ByteBuf, Setting> STREAM_CODEC = StreamCodec.composite(ByteBufCodecs.VAR_INT, Setting::row, ByteBufCodecs.VAR_INT, Setting::value, Setting::new);

    public static Setting of(int value) { return new Setting(0, value); }
    public static Setting of(boolean on) { return on ? ON : OFF; }
    public static Setting inBox(int box, int line, int value) { return new Setting(box << 8 | line & 255, value); }

    public int box() { return row >>> 8; }
    public int line() { return row & 255; }
    public boolean on() { return value != 0; }
    public Setting withValue(int v) { return new Setting(row, v); }
}
