package net.coglings.machine;

import java.util.Map;
import javax.annotation.Nullable;
import moth.boxxed.panels.api.module.IExternalUpdatable;
import moth.boxxed.panels.api.module.Module;
import moth.boxxed.panels.api.panel.AbstractPanelBlockEntity;
import moth.boxxed.panels.content.modules.SwitchModule;
import moth.boxxed.panels.content.modules.control_lever.ControlLeverModule;
import moth.boxxed.panels.content.modules.knob.KnobModule;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.common.util.FakePlayer;

/**
 * One switch, lever or knob on a control panel of the mod Dash Panels. The line of the setting is its place on the panel.
 * A plain click would press whatever the owner of the Cogling looked at last. Only {@link Dials} may name this class.
 */
final class PanelDial implements Dial {
    @Nullable
    private static AbstractPanelBlockEntity panel(Level level, BlockPos pos) { return level.getBlockEntity(pos) instanceof AbstractPanelBlockEntity p ? p : null; }

    private static int line(Module m) { return (m.getPos().y & 15) << 4 | m.getPos().x & 15; }

    private static boolean works(@Nullable Module m) { return m instanceof SwitchModule || m instanceof ControlLeverModule || m instanceof KnobModule; }

    @Nullable
    private static Module module(Level level, BlockPos pos, int line) {
        AbstractPanelBlockEntity p = panel(level, pos);
        if (p != null) for (Map.Entry<String, Module> e : p.getModules().entrySet()) if (works(e.getValue()) && line(e.getValue()) == line) return e.getValue();
        return null;
    }

    private static int value(Module m) { return m instanceof KnobModule k ? k.getAngle() : m instanceof ControlLeverModule l ? l.getAnalog() : isOn(m) ? 1 : 0; }

    /** An inverted switch gives its signal while it is off, so the signal alone doesn't tell. */
    private static boolean isOn(Module m) {
        CompoundTag t = new CompoundTag();
        m.saveData(t, m.parentBlockEntity.getLevel().registryAccess());
        return t.getBoolean("state");
    }

    @Override
    public boolean handles(Level level, BlockPos pos, BlockState state, @Nullable BlockEntity be) { return be instanceof AbstractPanelBlockEntity; }

    /** The one that this player points at. */
    @Override
    @Nullable
    public Setting show(Level level, BlockPos pos, Direction side, Player player) {
        AbstractPanelBlockEntity p = panel(level, pos);
        String name = p == null ? null : p.getSelectedModule(player);
        Module m = name == null ? null : p.getModule(name);
        return works(m) ? new Setting(line(m), value(m)) : null;
    }

    @Override
    @Nullable
    public Setting read(Level level, BlockPos pos, Direction side) { return null; } // there is no such thing as "the" setting of a panel

    @Override
    @Nullable
    public Setting read(Level level, BlockPos pos, Direction side, Setting like) {
        Module m = module(level, pos, like.line());
        return m == null ? null : like.withValue(value(m));
    }

    private static int clamp(Module m, int v) {
        var r = m instanceof ControlLeverModule l ? l.outputRange.get() : m instanceof KnobModule k ? k.angleRange.get() : null;
        return r == null ? v : Math.clamp(v, r.getMinimum(), r.getMaximum());
    }

    @Override
    public boolean isAt(Level level, BlockPos pos, Direction side, Setting s) {
        Module m = module(level, pos, s.line());
        return m != null && value(m) == clamp(m, s.value());
    }

    @Override
    public boolean write(ServerLevel level, BlockPos pos, Direction side, Setting s, FakePlayer hands) {
        Module m = module(level, pos, s.line());
        if (m == null || isAt(level, pos, side, s) || !Touch.allowed(level, pos, side, hands)) return false;
        if (m instanceof IExternalUpdatable u) {
            CompoundTag t = new CompoundTag();
            t.putInt(m instanceof KnobModule ? "angle" : "signal", clamp(m, s.value()));
            u.update(hands, t, level.registryAccess());
        } else m.onUse(level, hands);
        panel(level, pos).blockChanged();
        return true;
    }

    @Override
    public boolean slides(Level level, BlockPos pos, Direction side, Setting s) { return !(module(level, pos, s.line()) instanceof SwitchModule); }

    @Override
    public Component describe(Level level, BlockPos pos, Direction side, Setting s) {
        Module m = module(level, pos, s.line());
        return m instanceof SwitchModule ? SwitchDial.onOff(s.on()) : m instanceof KnobModule ? Component.literal(s.value() + "\u00b0") : describe(s);
    }

    @Override
    public Component name(Level level, BlockPos pos, Direction side, Setting s) {
        Module m = module(level, pos, s.line());
        return m == null || m.getName() == null || m.getName().isBlank() ? Dial.super.name(level, pos, side, s) : Component.literal(m.getName());
    }
}
