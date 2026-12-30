package net.coglings.machine;

import com.drmangotea.tfmg.content.engines.engine_controller.EngineControllerBlockEntity;
import com.drmangotea.tfmg.content.engines.upgrades.TransmissionUpgrade.TransmissionState;
import net.coglings.api.CoglingControl;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;

/** TFMG's Engine Controller as one control: running or not, and the gear. Only the block's own public methods, the same that its packets call. No pedals: they only act while they are held down. */
record EngineControls(EngineControllerBlockEntity be) implements CoglingControl {
    @Override public int get() { return be.shift.ordinal() << 1 | (be.engineStarted ? 1 : 0); }
    @Override public boolean isHeld() { return be.hasUser(); }
    @Override public boolean set(int value, ServerPlayer hands) {
        int gear = Math.clamp(value >> 1, 0, TransmissionState.values().length - 1), was = get();
        for (int i = 0; i < 16 && be.shift.ordinal() != gear; i++) if (be.shift.ordinal() < gear) be.shiftForward(); else be.shiftBack();
        if (be.engineStarted != ((value & 1) != 0)) be.toggleEngine();
        be.notifyUpdate();
        return get() != was;
    }
    @Override public Component describe(int value) { return Component.translatable((value & 1) != 0 ? "create_coglings.setting.on" : "create_coglings.setting.off").append(", " + TransmissionState.values()[Math.clamp(value >> 1, 0, TransmissionState.values().length - 1)].name().toLowerCase(java.util.Locale.ROOT).replace('_', ' ')); }
}
