package net.coglings.machine;

import com.drmangotea.tfmg.content.engines.engine_controller.EngineControllerBlockEntity;
import net.coglings.Coglings;
import net.coglings.api.CoglingControl;
import net.coglings.api.CoglingGauge;
import net.minecraft.core.registries.BuiltInRegistries;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.capabilities.RegisterCapabilitiesEvent;
import org.antarcticgardens.cna.content.heat.HeatBlockEntity;

/** Controls and gauges of other mods, offered in the same way as those mods could do it themselves. */
public final class Offers {
    private Offers() {}

    public static void register(RegisterCapabilitiesEvent e) {
        offer("create_new_age", () -> Heat.register(e));
        offer("tfmg", () -> Engines.register(e));
    }

    private static void offer(String mod, Runnable r) {
        if (ModList.get().isLoaded(mod)) try {
            r.run();
        } catch (LinkageError x) {
            Coglings.LOG.warn("This version of {} is not known, Coglings can't use its controls", mod, x);
        }
    }

    private static final class Heat {
        static void register(RegisterCapabilitiesEvent e) {
            BuiltInRegistries.BLOCK_ENTITY_TYPE.entrySet().stream().filter(t -> t.getKey().location().getNamespace().equals("create_new_age"))
                .forEach(t -> e.registerBlockEntity(CoglingGauge.BLOCK, t.getValue(), (be, side) -> be instanceof HeatBlockEntity h ? new HeatGauge(h) : null));
        }
    }

    private static final class Engines {
        static void register(RegisterCapabilitiesEvent e) {
            BuiltInRegistries.BLOCK_ENTITY_TYPE.entrySet().stream().filter(t -> t.getKey().location().toString().equals("tfmg:engine_controller"))
                .forEach(t -> e.registerBlockEntity(CoglingControl.BLOCK, t.getValue(), (be, side) -> be instanceof EngineControllerBlockEntity c ? new EngineControls(c) : null));
        }
    }
}
