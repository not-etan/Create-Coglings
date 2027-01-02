package net.coglings;

import com.mojang.serialization.Codec;
import java.util.List;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.util.StringRepresentable;

/** The bodies a Cogling can have. They only differ in looks. The first thirteen are those of tools/looks/LookExport.java, in the same order; the others come from parts.json. */
public enum Look implements StringRepresentable {
    ORIGINAL("original"), FOREMAN("foreman"), APPRENTICE("apprentice"), OLDTIMER("oldtimer"), KETTLE("kettle"), MANTEL("mantel"), UNICOG("unicog"), SCUTTLER("scuttler"),
    TRUNDLER("trundler"), DIVER("diver"), PADDLER("paddler"), COILER("coiler"), CRAWLER("crawler"),
    STEVEDORE("stevedore"), HOOP("hoop"), OWL("owl"), BEAR("bear"), MINECART("minecart"), BEARING("bearing"),
    /** Put together from parts: see {@link Build}. */
    MIXED("mixed");

    private static final Look[] VALUES = values();
    /** Those one can choose. Three older ones are not among them any more, but whoever has one keeps it. */
    public static final List<Look> OFFERED = List.of(ORIGINAL, FOREMAN, OLDTIMER, DIVER, UNICOG, TRUNDLER, SCUTTLER, PADDLER, COILER, CRAWLER, STEVEDORE, BEAR, OWL, MINECART, HOOP, BEARING);
    public static final Codec<Look> CODEC = StringRepresentable.fromEnum(Look::values);
    private final String name;

    Look(String name) {
        this.name = name;
    }

    public static Look byId(int id) {
        return id >= 0 && id < VALUES.length ? VALUES[id] : ORIGINAL;
    }

    public static Look byName(String name) {
        for (Look l : VALUES) if (l.name.equals(name)) return l;
        return ORIGINAL;
    }

    @Override
    public String getSerializedName() {
        return name;
    }

    /** Drawn from parts.json, where everything about its size is measured and not written down. */
    public boolean isMade() { return ordinal() >= STEVEDORE.ordinal(); }

    /** Long and low, or on tracks. */
    public boolean isLow() { return this == SCUTTLER || this == TRUNDLER || this == PADDLER || this == COILER || this == CRAWLER; }

    /** Packs and crates stand on top of these, not behind them. */
    public boolean carriesOnTop() { return this == SCUTTLER || this == PADDLER || this == CRAWLER; }

    /** On wheels or tracks: it turns a crank by rolling to and fro beside it. */
    public boolean rolls() { return this == UNICOG || this == TRUNDLER || this == PADDLER || this == COILER || this == CRAWLER; }

    /** How much further back its key is than that of the first one, in blocks. */
    public double tail() {
        return 0.053 * switch (this) { case SCUTTLER -> 2.17; case TRUNDLER -> 2; case DIVER -> 1; case PADDLER -> 2.5; case COILER -> 3.6; case CRAWLER -> 5; case MIXED -> 0; default -> isMade() ? Parts.whole(name).joint("key").at()[2] - 3 : 0; };
    }

    /** From its middle to where its hands meet the key of someone in front of it, in blocks. */
    public double frontal() { return switch (this) { case SCUTTLER, PADDLER, COILER, CRAWLER -> 0.72; default -> 0.5; }; }

    public MutableComponent title() {
        return Component.translatable("create_coglings.look." + name);
    }
}
