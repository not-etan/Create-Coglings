package net.coglings.compat;

import java.lang.reflect.InvocationHandler;
import java.lang.reflect.Method;
import java.lang.reflect.Proxy;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.coglings.Coglings;
import net.coglings.ModRegistry;
import net.coglings.dock.DockDisplay;
import net.coglings.dock.WindingDockBlockEntity;
import net.coglings.entity.Cogling;
import net.minecraft.core.BlockPos;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.capabilities.BlockCapability;
import net.neoforged.neoforge.capabilities.RegisterCapabilitiesEvent;

/**
 * With CC: Tweaked, a Winding Dock is a peripheral: a computer beside it, or on its network, reads who is around the dock, what they do, how far their springs
 * have run down and whether one of them needs its owner. CC: Tweaked is asked by name, so that nothing of it is needed to build or to play.
 */
public final class Computers {
    private static final boolean THERE = ModList.get() != null && ModList.get().isLoaded("computercraft");
    private static final String[] METHODS = {"getCrew", "needsOwner"};

    private Computers() {}

    @SuppressWarnings({"unchecked", "rawtypes"})
    public static void register(RegisterCapabilitiesEvent e) {
        if (!THERE) return;
        try {
            BlockCapability peripherals = (BlockCapability) Class.forName("dan200.computercraft.api.peripheral.PeripheralCapability").getMethod("get").invoke(null);
            Class<?> kind = Class.forName("dan200.computercraft.api.peripheral.IDynamicPeripheral"), task = Class.forName("dan200.computercraft.api.lua.LuaTask"), context = Class.forName("dan200.computercraft.api.lua.ILuaContext");
            Method onMainThread = context.getMethod("executeMainThreadTask", task);
            e.registerBlockEntity(peripherals, ModRegistry.WINDING_DOCK_BE.get(), (dock, side) -> Proxy.newProxyInstance(kind.getClassLoader(), new Class<?>[] {kind}, new Dock((WindingDockBlockEntity) dock, task, onMainThread)));
        } catch (ReflectiveOperationException | RuntimeException | LinkageError x) {
            Coglings.LOG.warn("Can't offer Winding Docks to CC: Tweaked as peripherals", x);
        }
    }

    /** What a computer sees of one dock. */
    private record Dock(WindingDockBlockEntity dock, Class<?> task, Method onMainThread) implements InvocationHandler {
        @Override
        public Object invoke(Object self, Method m, Object[] args) throws Throwable {
            switch (m.getName()) {
                case "getType": return "cogling_dock";
                case "getMethodNames": return METHODS.clone();
                case "getTarget": return dock;
                case "hashCode": return System.identityHashCode(dock);
                case "toString": return "cogling_dock at " + dock.getBlockPos().toShortString();
                case "equals": return args[0] != null && Proxy.isProxyClass(args[0].getClass()) && Proxy.getInvocationHandler(args[0]) instanceof Dock other && other.dock == dock;
                case "callMethod": {
                    int which = (Integer) args[2];
                    // the computer thinks in a thread of its own: the world is only read in the server's
                    Object job = Proxy.newProxyInstance(task.getClassLoader(), new Class<?>[] {task}, (t, run, none) -> switch (run.getName()) {
                        case "execute" -> new Object[] {which == 0 ? crew(dock) : needsOwner(dock)};
                        case "hashCode" -> System.identityHashCode(t);
                        case "equals" -> t == none[0];
                        default -> "cogling_dock task";
                    });
                    return onMainThread.invoke(args[1], job);
                }
                default: return m.isDefault() ? InvocationHandler.invokeDefault(self, m, args) : null;
            }
        }
    }

    /** One table per Cogling within the dock's 24 blocks, the one with the least spring first. */
    private static List<Map<String, Object>> crew(WindingDockBlockEntity dock) {
        List<Map<String, Object>> all = new ArrayList<>();
        if (dock.isRemoved() || dock.getLevel() == null) return all;
        for (Cogling c : DockDisplay.crew(dock)) {
            Map<String, Object> one = new HashMap<>();
            BlockPos at = c.blockPosition();
            one.put("name", c.getName().getString());
            one.put("job", c.shownJob() == null ? "none" : c.shownJob().getSerializedName());
            one.put("status", c.status().name().toLowerCase(java.util.Locale.ROOT));
            one.put("statusText", c.status().text().getString());
            one.put("spring", Math.round(c.wound() * 100));
            one.put("needsOwner", WindingDockBlockEntity.needsOwner(c.status()));
            one.put("x", at.getX());
            one.put("y", at.getY());
            one.put("z", at.getZ());
            all.add(one);
        }
        return all;
    }

    private static boolean needsOwner(WindingDockBlockEntity dock) {
        return !dock.isRemoved() && dock.getLevel() != null && DockDisplay.crew(dock).stream().anyMatch(c -> WindingDockBlockEntity.needsOwner(c.status()));
    }
}
