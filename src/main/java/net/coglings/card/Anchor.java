package net.coglings.card;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.netty.buffer.ByteBuf;
import java.util.Optional;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.UUIDUtil;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;

/** A dock or bell near the marked blocks, as it was when they were marked. When it turns up somewhere else, the marks have moved with it. */
public record Anchor(UUID id, BlockPos pos, Direction facing, Optional<UUID> ship) {
    public static final Codec<Anchor> CODEC = RecordCodecBuilder.create(i -> i.group(
        UUIDUtil.CODEC.fieldOf("id").forGetter(Anchor::id),
        BlockPos.CODEC.fieldOf("pos").forGetter(Anchor::pos),
        Direction.CODEC.fieldOf("facing").forGetter(Anchor::facing),
        UUIDUtil.CODEC.optionalFieldOf("ship").forGetter(Anchor::ship)).apply(i, Anchor::new));
    public static final StreamCodec<ByteBuf, Anchor> STREAM_CODEC = StreamCodec.composite(
        UUIDUtil.STREAM_CODEC, Anchor::id, BlockPos.STREAM_CODEC, Anchor::pos, Direction.STREAM_CODEC, Anchor::facing, ByteBufCodecs.optional(UUIDUtil.STREAM_CODEC), Anchor::ship, Anchor::new);
}
