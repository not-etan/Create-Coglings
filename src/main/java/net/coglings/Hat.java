package net.coglings;

import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;

/** What a Cogling wears on its head. Only for looks. AUTO is the hat of its trade, see {@link net.coglings.card.Trade}; without work it wears none. The order is that of the buttons in textures/gui/looks.png. */
public enum Hat {
    NONE("none"), AUTO("auto"), STRAW("straw"), HARD("hard"), CAPTAIN("captain"), HELMET("helmet"), TOP("top"), ENGINEER("engineer");

    private static final Hat[] VALUES = values();
    /** What it has until someone chooses. Saved as nothing at all, so that a Cogling fresh from the crafting table stays the same item. */
    public static final Hat USUAL = AUTO;
    public final String id;

    Hat(String id) {
        this.id = id;
    }

    public static Hat byId(int i) { return i >= 0 && i < VALUES.length ? VALUES[i] : USUAL; }

    public static Hat byName(String name) {
        for (Hat h : VALUES) if (h.id.equals(name)) return h;
        return USUAL;
    }

    public MutableComponent title() { return Component.translatable("create_coglings.hat." + id); }
}
