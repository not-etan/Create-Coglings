package net.coglings.entity;

import java.util.List;
import javax.annotation.Nullable;
import net.coglings.card.Job;
import net.coglings.card.PointMode;
import net.coglings.card.WorkCard;
import net.coglings.card.WorkPoint;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.chat.Component;

/** What a crew calls it. Nobody chooses a duty: it follows from the card. */
public enum Duty {
    HELM("helm"), THROTTLE("throttle"), BURNER("burner"), CRANK("crank"), STOKER("stoker"), DECK("deck"), MECHANIC("mechanic"), DRIVER("driver"), GUARD("guard");

    private final String name;

    Duty(String name) {
        this.name = name;
    }

    public MutableComponent text() { return Component.translatable("create_coglings.duty." + name); }

    static Duty of(WorkCard card) {
        List<String> at = card.points().stream().filter(p -> p.mode() == (card.job() == Job.HAUL ? PointMode.DEPOSIT : PointMode.WORK)).map(Duty::id).toList();
        if (card.job() == Job.CRANK) return CRANK;
        if (card.job() == Job.MAINTAIN) return MECHANIC;
        if (card.job() == Job.GUARD) return GUARD;
        if (card.job() == Job.ROUTE) return at.isEmpty() ? DRIVER : HELM;
        if (card.job() == Job.HAUL) return has(at, "burner", "engine", "furnace", "boiler", "winding_dock", "smoker") ? STOKER : DECK;
        if (card.job() != Job.OPERATE) return DECK;
        return has(at, "steering_wheel", "helm", "command_sub", "pilot_controls", "typewriter", "lectern_controller") ? HELM : has(at, "throttle", "engine_controller", "walker_core", "connector_block") ? THROTTLE : has(at, "burner", "steam_vent", "hot_air") ? BURNER : DECK;
    }

    private static String id(WorkPoint p) { return p.block().map(b -> BuiltInRegistries.BLOCK.getKey(b).getPath()).orElse(""); }

    private static boolean has(List<String> at, String... words) {
        for (String w : words) for (String id : at) if (id.contains(w)) return true;
        return false;
    }

    @Nullable static Duty byId(int i) { return i < 0 || i >= values().length ? null : values()[i]; }
}
