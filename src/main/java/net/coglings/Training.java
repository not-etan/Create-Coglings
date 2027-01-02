package net.coglings;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;

/**
 * How far a specialist has come: for how many seconds it has worked as one, and which talents it has picked, two bits for each rank.
 * It belongs to the equipment. The Cogling keeps it while that is built in, and the item when it is not.
 */
public record Training(int worked, int picks) {
    public static final Training NONE = new Training(0, 0);
    public static final int RANKS = 5;
    /** When each rank begins, as shares of the whole way. */
    private static final double[] AT = {0, 1 / 30.0, 4 / 30.0, 12 / 30.0, 1};
    public static final Codec<Training> CODEC = RecordCodecBuilder.create(i -> i.group(Codec.INT.optionalFieldOf("worked", 0).forGetter(Training::worked), Codec.INT.optionalFieldOf("talents", 0).forGetter(Training::picks)).apply(i, Training::new));
    public static final StreamCodec<io.netty.buffer.ByteBuf, Training> STREAM_CODEC = StreamCodec.composite(ByteBufCodecs.VAR_INT, Training::worked, ByteBufCodecs.VAR_INT, Training::picks, Training::new);

    public Training {
        worked = Math.max(0, worked);
        picks &= 0x3F;
    }

    private static int whole() { return 60 * CoglingsConfig.get(CoglingsConfig.MASTERY); }
    /** Seconds of work until a rank from 1 to 5 begins. */
    public static int until(int rank) { return (int) Math.round(AT[Math.clamp(rank, 1, RANKS) - 1] * whole()); }

    /** From 1 to 5. */
    public int rank() {
        int r = 1;
        while (r < RANKS && worked >= until(r + 1)) r++;
        return r;
    }

    /** How much of the way to the next rank is behind it, 0 to 1. */
    public float progress() {
        int r = rank(), from = until(r);
        return r == RANKS ? 1 : Math.clamp((worked - from) / (float) Math.max(1, until(r + 1) - from), 0, 1);
    }

    public Training plus(int seconds) { return new Training((int) Math.max(worked, Math.min((long) worked + seconds, whole())), picks); }

    /** The talent picked on a rank from 2 to 4: 1 or 2, or 0 for none yet. */
    public int pick(int rank) { return rank < 2 || rank >= RANKS ? 0 : picks >> 2 * (rank - 2) & 3; }
    public Training with(int rank, int side) {
        int at = 2 * (rank - 2);
        return new Training(worked, picks & ~(3 << at) | side << at);
    }

    /** The first rank that still has a talent to pick, or 0. */
    public int waiting() {
        for (int r = 2; r <= Math.min(rank(), RANKS - 1); r++) if (pick(r) == 0) return r;
        return 0;
    }

    /** What is left once it has been taken off. The talents of the ranks that are lost are forgotten. */
    public Training loosened() {
        Training t = new Training((int) (worked * CoglingsConfig.get(CoglingsConfig.KEPT)), picks);
        for (int r = t.rank() + 1; r < RANKS; r++) t = t.with(r, 0);
        return t;
    }

    /** Less than a few minutes isn't worth a word. */
    public boolean matters() { return worked - loosened().worked >= 120; }
    /** What taking it off would do, as the rest of a sentence. */
    public Component loss() {
        int before = rank(), after = loosened().rank();
        if (before > after) return Component.translatable("create_coglings.training.falls", numeral(before), numeral(after));
        long lost = Math.round(100 - 100 * CoglingsConfig.get(CoglingsConfig.KEPT));
        return lost == 50 ? Component.translatable("create_coglings.training.forgets") : Component.translatable("create_coglings.training.forgets.some", lost);
    }

    /** So many seconds of work, in minutes or hours. */
    public static Component time(int seconds) {
        return seconds < 5400 ? Component.translatable("create_coglings.screen.upgrades.minutes", Math.max(2, Math.ceilDiv(seconds, 60))) : Component.translatable("create_coglings.screen.upgrades.hours", Math.round(seconds / 3600F));
    }

    public Training untaught() { return new Training(worked, 0); }

    public static MutableComponent numeral(int rank) { return Component.translatable("create_coglings.rank." + Math.clamp(rank, 1, RANKS)); }

    // ------------------------------------------------------------------------------------------------ in one number, and in a save

    public long bits() { return (long) picks << 32 | worked; }
    public static Training of(long bits) { return bits == 0 ? NONE : new Training((int) bits, (int) (bits >> 32)); }

    public void save(CompoundTag t) {
        if (equals(NONE)) return;
        CompoundTag to = new CompoundTag();
        to.putInt("Worked", worked);
        if (picks != 0) to.putInt("Talents", picks);
        t.put("Training", to);
    }

    public static Training load(CompoundTag t) {
        CompoundTag from = t.getCompound("Training");
        return new Training(from.getInt("Worked"), from.getInt("Talents"));
    }
}
