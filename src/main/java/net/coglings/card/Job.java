package net.coglings.card;

import com.simibubi.create.api.stress.BlockStressValues;
import com.simibubi.create.AllBlocks;
import net.coglings.CoglingsConfig;
import io.netty.buffer.ByteBuf;
import java.util.function.IntFunction;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.util.ByIdMap;
import net.minecraft.util.StringRepresentable;

public enum Job implements StringRepresentable {
    HAUL("haul", true, Setting.NONE),
    CRANK("crank", false, Setting.DIRECTION),
    HARVEST("harvest", false, Setting.RADIUS),
    GATHER("gather", true, Setting.RADIUS),
    OPERATE("operate", false, Setting.INTERVAL),
    MAINTAIN("maintain", false, Setting.RADIUS),
    GUARD("guard", false, Setting.RADIUS),
    HERD("herd", true, Setting.RADIUS),
    ROUTE("route", true, Setting.INTERVAL),
    FISH("fish", false, Setting.RADIUS);

    public enum Setting { NONE, DIRECTION, RADIUS, INTERVAL }

    public static final StringRepresentable.EnumCodec<Job> CODEC = StringRepresentable.fromEnum(Job::values);
    public static final IntFunction<Job> BY_ID = ByIdMap.continuous(Job::ordinal, values(), ByIdMap.OutOfBoundsStrategy.ZERO);
    public static final StreamCodec<ByteBuf, Job> STREAM_CODEC = ByteBufCodecs.idMapper(BY_ID, Job::ordinal);

    private final String name;
    public final boolean usesFilter;
    public final Setting setting;

    Job(String name, boolean usesFilter, Setting setting) {
        this.name = name;
        this.usesFilter = usesFilter;
        this.setting = setting;
    }

    /** Jobs done from one place, so that a seat makes sense. */
    public boolean usesSeat() {
        return this == CRANK || this == OPERATE || this == ROUTE || this == FISH;
    }

    /** Jobs that put something away. */
    public boolean delivers() {
        return this == HAUL || this == HARVEST || this == GATHER || this == HERD || this == ROUTE || this == FISH;
    }

    /** Jobs for which an inventory is the place where it gets what it needs, and anything else what it looks after. */
    public boolean isSupplied() {
        return this == MAINTAIN || this == GUARD;
    }

    public boolean hasArea() {
        return setting == Setting.RADIUS;
    }

    @Override
    public String getSerializedName() {
        return name;
    }

    public MutableComponent title() {
        return Component.translatable("create_coglings.job." + name);
    }

    public MutableComponent description() {
        return this != CRANK ? Component.translatable("create_coglings.job." + name + ".description")
            : Component.translatable("create_coglings.job.crank.description", Math.round(32 * BlockStressValues.getCapacity(AllBlocks.HAND_CRANK.get()) * CoglingsConfig.get(CoglingsConfig.CRANK_OUTPUT)));
    }
}
