package net.coglings.machine;

import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Proxy;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Supplier;
import net.coglings.Coglings;
import net.minecraft.network.chat.Component;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.neoforged.fml.ModList;
import javax.annotation.Nullable;

/** Finds the dial for a block. Value boxes come last, because a wheel or a door can have one next to its own handle. */
public final class Dials {
    /** A machine as it stands: how to set it, and where it is set to. */
    public record Found(Dial dial, Setting setting) {}

    private static final java.util.Set<String> WARNED = java.util.concurrent.ConcurrentHashMap.newKeySet();
    private static final Dial VALUE = guarded(new ValueDial(), "a machine's value box", false);
    private static final Dial STATE = guarded(new StateDial(), "a block with a setting", false);
    private static final List<Dial> OWN = own();

    private Dials() {}

    /** Whether this Cogling holds down keys there right now. */
    public static boolean isHeldBy(Level level, BlockPos pos, java.util.UUID worker) { return HeldKeys.isBy(level, pos, worker); }

    /** Client only: see {@link Dial#grips}. */
    @Nullable
    public static Vec3[] grips(Level level, BlockPos pos, float partialTick) {
        BlockState state = level.getBlockState(pos);
        BlockEntity be = level.getBlockEntity(pos);
        for (Dial d : OWN) if (d.handles(level, pos, state, be)) return d.grips(level, pos, partialTick);
        return null;
    }

    /** Another version of a mod only shows when one of its classes is first used, long after its dial was made. Then this dial is out of use, and nothing else. */
    private static Dial guarded(Dial dial, String mod) { return guarded(dial, mod, true); }

    /** What several mods offer doesn't end when one of them is broken. */
    private static Dial guarded(Dial dial, String mod, boolean forGood) {
        AtomicBoolean broken = new AtomicBoolean();
        return (Dial) Proxy.newProxyInstance(Dial.class.getClassLoader(), new Class<?>[] {Dial.class}, (self, method, args) -> {
            if (!forGood || !broken.get()) try {
                return method.invoke(dial, args);
            } catch (InvocationTargetException e) {
                if (e.getCause() instanceof RuntimeException) { // costs this one answer, and not the whole game
                    if (WARNED.add(method.getName() + e.getCause().getClass() + mod)) Coglings.LOG.warn("Something of {} failed while a Cogling or a card asked it to {}", mod, method.getName(), e.getCause());
                } else if (!(e.getCause() instanceof LinkageError)) throw e.getCause();
                else if (!broken.getAndSet(true)) Coglings.LOG.warn("This version of {} is not known, Coglings can't use its controls", mod, e.getCause());
            }
            Class<?> r = method.getReturnType();
            return r == boolean.class ? (Object) false : r == int.class ? (Object) 0 : r == Component.class ? Component.empty() : null;
        });
    }

    private static List<Dial> own() {
        List<Dial> l = new ArrayList<>(List.of(guarded(new ControlDial(), "a mod with controls for Coglings", false), guarded(new ValveDial(), "Create", false), guarded(new SwitchDial(), "a switch or door", false), guarded(new AnalogLeverDial(), "Create", false), guarded(new ClutchDial(), "Create", false), guarded(new LecternControllerDial(), "Create", false)));
        add(l, "dashpanels", "Dash Panels", () -> List.of(new PanelDial()));
        add(l, "simulated", "Create: Simulated", SimulatedDials::all);
        add(l, "simulated", "Create: Simulated", () -> List.of(new TypewriterDial()));
        add(l, "create_submarine", "Create: Deep Seas", DeepSeasDials::all);
        add(l, "create_high_seas", "High Seas", HighSeas::all);
        add(l, "let_it_walk", "Let It Walk", () -> List.of(new PilotDial(), new ParkDial()));
        add(l, "railways", "Steam 'n' Rails", () -> List.of(new TrackSwitchDial()));
        l.add(guarded(new OtherLeverDial(), "another mod's lever", false)); // after the others: it knows its levers only by their methods, and Simulated's has the same ones
        l.add(STATE);
        return List.copyOf(l);
    }

    /** One mod in another version than expected must not take the others with it. */
    private static void add(List<Dial> l, String mod, String name, Supplier<List<Dial>> dials) {
        if (ModList.get().isLoaded(mod)) try {
            for (Dial d : dials.get()) l.add(guarded(d, name));
        } catch (LinkageError e) {
            Coglings.LOG.warn("This version of {} is not known, Coglings can't use its controls", name, e);
        }
    }

    /** For marking: what is under this click, and its present setting. The place may be null; without it a wheel's or door's own value box can't be meant. */
    @Nullable
    public static Found at(Level level, BlockPos pos, Direction side, @Nullable Vec3 click, @Nullable Player player) {
        Dial own = own(level, pos);
        if (click != null && (own == null || !own.isTurn())) { // a valve handle's box already is its turn
            Setting box = null;
            try {
                box = ValueDial.under(level, pos, side, click);
            } catch (RuntimeException | LinkageError e) {
                if (WARNED.add("under " + e.getClass())) Coglings.LOG.warn("A value box of {} can't be read", level.getBlockState(pos), e);
            }
            if (box != null) return new Found(VALUE, box);
        }
        Dial d = own != null ? own : VALUE;
        Setting s = shown(d, level, pos, side, player);
        if (s == null && d == STATE) s = shown(d = VALUE, level, pos, side, player); // nobody has clicked it, so it is about its number
        return s == null ? null : new Found(d, s);
    }

    @Nullable
    private static Setting shown(Dial d, Level level, BlockPos pos, Direction side, @Nullable Player player) { return player == null ? d.read(level, pos, side) : d.show(level, pos, side, player); }

    /** For working: the dial that a remembered setting belongs to. Null when the block is no longer there or no longer that kind of machine. */
    @Nullable
    public static Dial of(Level level, BlockPos pos, Setting s) {
        if (s.box() == 0) return own(level, pos);
        return VALUE.handles(level, pos, level.getBlockState(pos), level.getBlockEntity(pos)) ? VALUE : null;
    }

    @Nullable
    private static Dial own(Level level, BlockPos pos) {
        BlockState state = level.getBlockState(pos);
        BlockEntity be = level.getBlockEntity(pos);
        for (Dial d : OWN) if (d.handles(level, pos, state, be)) return d;
        return null;
    }
}
