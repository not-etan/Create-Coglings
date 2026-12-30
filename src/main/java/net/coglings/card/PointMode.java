package net.coglings.card;

import io.netty.buffer.ByteBuf;
import java.util.function.IntFunction;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.util.ByIdMap;
import net.minecraft.util.StringRepresentable;

public enum PointMode implements StringRepresentable {
    /** Colours of the first two match Create's Mechanical Arm. */
    TAKE("take", 0x7FCDE0),
    DEPOSIT("deposit", 0xDDC166),
    WORK("work", 0x9CCB5A),
    /** What an Operate card reacts to. */
    WATCH("watch", 0xE07A5F),
    /** A seat to work from. */
    POST("post", 0xB48EDE);

    public static final StringRepresentable.EnumCodec<PointMode> CODEC = StringRepresentable.fromEnum(PointMode::values);
    public static final IntFunction<PointMode> BY_ID = ByIdMap.continuous(PointMode::ordinal, values(), ByIdMap.OutOfBoundsStrategy.ZERO);
    public static final StreamCodec<ByteBuf, PointMode> STREAM_CODEC = ByteBufCodecs.idMapper(BY_ID, PointMode::ordinal);

    private final String name;
    public final int color;

    PointMode(String name, int color) {
        this.name = name;
        this.color = color;
    }

    @Override
    public String getSerializedName() {
        return name;
    }

    public Component title() {
        return Component.translatable("create_coglings.point." + name);
    }
}
