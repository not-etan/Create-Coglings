package net.coglings.entity;

import java.util.function.Supplier;
import javax.annotation.Nullable;
import net.coglings.Coglings;
import net.minecraft.core.registries.Registries;
import net.minecraft.sounds.SoundEvent;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredRegister;

/**
 * What can be heard of a Cogling. The server only says which noise it is; each client plays it by itself, as loud as its own settings say.
 * The sound files are made by tools/sounds. How far each one carries is also in sounds.json, as attenuation_distance.
 */
public enum Noise {
    // how loud, how many blocks far, and for how many ticks another one in earshot has to keep the same noise to itself
    WORK("work", 0.16F, 10, 8),
    SWING("swing", 0.14F, 10, 8),
    SALUTE("salute", 0.25F, 10, 20),
    SHIFT("shift", 0.16F, 8, 20),
    DOCK("dock", 0.25F, 10, 20),
    WIND("wind", 0.28F, 12, 0),
    /** The same, by a Winding Dock. That takes a while, so it is only for those who stand beside it. */
    DOCK_WIND("dock_wind", 0.14F, 7, 8),
    WOUND("wound", 0.4F, 12, 0),
    TICK("tick", 0.08F, 6, 0),
    TOCK("tock", 0.08F, 6, 0),
    RUN_DOWN("run_down", 0.4F, 16, 10),
    NEW_JOB("new_job", 0.53F, 16, 0),
    PUZZLED("puzzled", 0.5F, 14, 40),
    DONE("done", 0.5F, 14, 200),
    IDLE("idle", 0.18F, 8, 600),
    NAMED("named", 0.6F, 16, 0),
    HURT("hurt", 0.63F, 16, 4),
    DEATH("death", 0.56F, 16, 4),
    /** A foot comes down. Only from the nearest few, see Noises. */
    STEP("step", 0.1F, 6, 0),
    /** It turns its head to something. */
    LOOK("look", 0.1F, 6, 40),
    /** A blow in a fight: the same swoop as the swing of a tool, and louder. */
    BLOW("blow", 0.32F, 16, 4);

    private static final int FIRST_EVENT = 80;
    private static final Noise[] VALUES = values();
    private static final DeferredRegister<SoundEvent> SOUNDS = DeferredRegister.create(Registries.SOUND_EVENT, Coglings.ID);

    private final String name;
    private Supplier<SoundEvent> sound;
    public final float volume;
    public final int reach, gap;

    Noise(String name, float volume, int reach, int gap) {
        this.name = name;
        this.volume = volume;
        this.reach = reach;
        this.gap = gap;
    }

    public static void register(IEventBus bus) {
        for (Noise n : VALUES) n.sound = SOUNDS.register("cogling." + n.name, SoundEvent::createVariableRangeEvent);
        SOUNDS.register(bus);
    }

    public SoundEvent sound() { return sound.get(); }

    byte event() { return (byte) (FIRST_EVENT + ordinal()); }
    @Nullable static Noise byEvent(byte id) { return id >= FIRST_EVENT && id < FIRST_EVENT + VALUES.length ? VALUES[id - FIRST_EVENT] : null; }

    /** Set by the client. */
    public interface Ear {
        void hear(Cogling c, Noise n);
        /** This tick its spring is low and running. */
        void ticks(Cogling c);
        /** This tick it is walking, and maybe a foot has just come down. */
        void walks(Cogling c, boolean step);
    }

    public static Ear ear = new Ear() {
        @Override public void hear(Cogling c, Noise n) {}
        @Override public void ticks(Cogling c) {}
        @Override public void walks(Cogling c, boolean step) {}
    };
}
