package net.coglings.entity;

import com.simibubi.create.AllSoundEvents;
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
    // with Create's sounds
    WORK(() -> AllSoundEvents.CRAFTER_CLICK, 0.3F, 1.5F),
    SWING(() -> AllSoundEvents.CRAFTER_CLICK, 0.25F, 1.2F),
    SALUTE(() -> AllSoundEvents.CRAFTER_CLICK, 0.2F, 1.9F),
    SHIFT(() -> AllSoundEvents.CLIPBOARD_CHECKMARK, 0.4F, 1F),
    DOCK(() -> AllSoundEvents.CONTRAPTION_ASSEMBLE, 0.3F, 1.6F),
    // our own: how loud, how many blocks far, and for how many ticks another one in earshot has to keep the same noise to itself
    WIND("wind", 0.6F, 12, 0),
    /** The same, by a Winding Dock. That takes a while, so it is only for those who stand beside it. */
    DOCK_WIND("dock_wind", 0.2F, 7, 8),
    WOUND("wound", 0.55F, 12, 0),
    TICK("tick", 0.22F, 6, 0),
    TOCK("tock", 0.22F, 6, 0),
    RUN_DOWN("run_down", 0.6F, 16, 10),
    NEW_JOB("new_job", 0.7F, 16, 0),
    PUZZLED("puzzled", 0.6F, 14, 40),
    DONE("done", 0.55F, 14, 200),
    IDLE("idle", 0.25F, 8, 600),
    NAMED("named", 0.6F, 16, 0);

    private static final int FIRST_EVENT = 80;
    private static final Noise[] VALUES = values();
    private static final DeferredRegister<SoundEvent> SOUNDS = DeferredRegister.create(Registries.SOUND_EVENT, Coglings.ID);

    /** Create's sound, or null for one of our own. */
    @Nullable public final Supplier<AllSoundEvents.SoundEntry> create;
    @Nullable private final String name;
    private Supplier<SoundEvent> own;
    public final float volume, pitch;
    public final int reach, gap;

    Noise(Supplier<AllSoundEvents.SoundEntry> create, float volume, float pitch) {
        this.create = create;
        this.volume = volume;
        this.pitch = pitch;
        name = null;
        reach = 16;
        gap = 0;
    }

    Noise(String name, float volume, int reach, int gap) {
        this.name = name;
        this.volume = volume;
        this.reach = reach;
        this.gap = gap;
        create = null;
        pitch = 1;
    }

    public static void register(IEventBus bus) {
        for (Noise n : VALUES) if (n.name != null) n.own = SOUNDS.register("cogling." + n.name, SoundEvent::createVariableRangeEvent);
        SOUNDS.register(bus);
    }

    /** Only for our own. */
    public SoundEvent sound() { return own.get(); }

    byte event() { return (byte) (FIRST_EVENT + ordinal()); }
    @Nullable static Noise byEvent(byte id) { return id >= FIRST_EVENT && id < FIRST_EVENT + VALUES.length ? VALUES[id - FIRST_EVENT] : null; }

    /** Set by the client. */
    public interface Ear {
        void hear(Cogling c, Noise n);
        /** This tick its spring is low and running. */
        void ticks(Cogling c);
    }

    public static Ear ear = new Ear() {
        @Override public void hear(Cogling c, Noise n) {}
        @Override public void ticks(Cogling c) {}
    };
}
