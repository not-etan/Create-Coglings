package net.coglings;

import java.text.DecimalFormat;
import java.util.ArrayList;
import java.util.List;
import javax.annotation.Nullable;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

/**
 * What can be built into a Cogling. Each takes one of its few slots, so nobody is good at everything.
 * A Cogling's upgrades are kept in one number, four bits each, in the order they were added: that is all clients have to be told.
 */
public enum Upgrade {
    MAINSPRING("precision_mainspring"), FRAME("cargo_frame"), SPEEDOMETER("crank_speedometer"), LENS("farsight_lens"), GEARS("quickstep_gears"), PLATING("brass_plating"), SOLES("grip_soles"), TANK("tank_pack"), BATTERY("battery_pack"), ROSTER("duty_roster"), JUKEBOX("pocket_jukebox"), WHISTLE("signal_whistle"), SEALS("sealed_joints"), KIT("crafting_kit");

    private static final Upgrade[] VALUES = values();
    public final String id;

    Upgrade(String id) {
        this.id = id;
    }

    public Item item() { return ModRegistry.UPGRADES.get(this).get(); }

    /** Grip Soles are for tilted decks, and only Sable has those. Without it there is no recipe for them either. */
    public boolean isOfUse() { return this != SOLES || net.neoforged.fml.ModList.get().isLoaded("sable"); }

    @Nullable
    public static Upgrade of(ItemStack s) { return s.getItem() instanceof PartItem p ? p.upgrade : null; }

    public static int slots() { return CoglingsConfig.get(CoglingsConfig.SLOTS); }

    /** There is only room for one pack. */
    @Nullable
    public Upgrade rival() { return this == TANK ? BATTERY : this == BATTERY ? TANK : null; }

    /** What it does, with the numbers from the config. */
    public MutableComponent effect() {
        String key = "create_coglings.part." + id;
        return switch (this) {
            case MAINSPRING -> Component.translatable(key, number(CoglingsConfig.get(CoglingsConfig.SPRING_FACTOR)));
            case FRAME -> Component.translatable(key, CoglingsConfig.get(CoglingsConfig.LOAD_FRAME), CoglingsConfig.get(CoglingsConfig.LOAD));
            case SPEEDOMETER -> Component.translatable(key, CoglingsConfig.fastestCrank(true), CoglingsConfig.fastestCrank(false));
            case LENS -> Component.translatable(key, CoglingsConfig.workRange(true), CoglingsConfig.workRange(false));
            case GEARS -> Component.translatable(key, Math.round(100 * CoglingsConfig.get(CoglingsConfig.GEARS_SPEED) - 100), number(CoglingsConfig.get(CoglingsConfig.GEARS_COST)));
            case PLATING -> Component.translatable(key, number(CoglingsConfig.get(CoglingsConfig.PLATING_HEALTH) / 2), number(CoglingsConfig.get(CoglingsConfig.PLATING_ARMOR)));
            case SOLES -> Component.translatable(key, CoglingsConfig.get(CoglingsConfig.SOLES_HOLD));
            case TANK -> Component.translatable(key, number(CoglingsConfig.get(CoglingsConfig.TANK_SIZE) / 1000.0));
            case BATTERY -> Component.translatable(key, String.format(java.util.Locale.ROOT, "%,d", CoglingsConfig.get(CoglingsConfig.PACK_WINDING)), Math.round(2.0 * CoglingsConfig.get(CoglingsConfig.PACK_WINDING) / CoglingsConfig.get(CoglingsConfig.MAX_TENSION)));
            case ROSTER, SEALS, KIT -> Component.translatable(key);
            case WHISTLE -> Component.translatable(key, CoglingsConfig.get(CoglingsConfig.WHISTLE_RANGE));
            case JUKEBOX -> Component.translatable(key, CoglingsConfig.get(CoglingsConfig.MUSIC_RANGE), Math.round(100 * CoglingsConfig.get(CoglingsConfig.MUSIC_SPEED) - 100), Math.round(100 * CoglingsConfig.get(CoglingsConfig.MUSIC_SAVING)));
        };
    }

    private static String number(double d) { return new DecimalFormat("0.##").format(d); }

    // ------------------------------------------------------------------------------------------------ a set of them in one number

    public static List<Upgrade> list(int packed) {
        List<Upgrade> l = new ArrayList<>(3);
        for (int p = packed; p != 0; p >>>= 4) if ((p & 15) <= VALUES.length && (p & 15) > 0) l.add(VALUES[(p & 15) - 1]);
        return l;
    }

    private static int pack(List<Upgrade> l) {
        int p = 0;
        for (int i = l.size() - 1; i >= 0; i--) p = p << 4 | l.get(i).ordinal() + 1;
        return p;
    }

    public boolean isIn(int packed) {
        for (int p = packed; p != 0; p >>>= 4) if ((p & 15) == ordinal() + 1) return true;
        return false;
    }

    public int addTo(int packed) {
        if (isIn(packed)) return packed;
        List<Upgrade> l = list(packed);
        l.add(this);
        return pack(l);
    }

    public int removeFrom(int packed) {
        List<Upgrade> l = list(packed);
        l.remove(this);
        return pack(l);
    }

    public static ListTag save(int packed) {
        ListTag t = new ListTag();
        for (Upgrade u : list(packed)) t.add(StringTag.valueOf(u.id));
        return t;
    }

    public static int load(net.minecraft.nbt.CompoundTag from) {
        int p = 0;
        for (Tag t : from.getList("Upgrades", Tag.TAG_STRING)) for (Upgrade u : VALUES) if (u.id.equals(t.getAsString())) p = u.addTo(p);
        return p;
    }
}
