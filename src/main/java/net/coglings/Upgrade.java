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
 * Equipment is what some work can't be done without. There is a slot only for that, so that a Guard in its plating has as much room for upgrades as anyone.
 * A Cogling's upgrades are kept in one number, eight bits each, in the order they were added: that is all clients have to be told. Six of the bits say which it is, two are free.
 */
public enum Upgrade {
    MAINSPRING("precision_mainspring"), FRAME("cargo_frame"), SPEEDOMETER("crank_speedometer"), LENS("farsight_lens"), GEARS("quickstep_gears"), PLATING("brass_plating"), SOLES("grip_soles"), TANK("tank_pack"), BATTERY("battery_pack"), ROSTER("duty_roster"), JUKEBOX("pocket_jukebox"), WHISTLE("signal_whistle"), SEALS("sealed_joints"), KIT("crafting_kit");

    private static final Upgrade[] VALUES = values();
    /** How many go into the number, and how. */
    private static final int MOST = 8, EACH = 8, KIND = 127;
    private static final String NEEDS = "create_coglings.goggles.needs";
    public final String id;

    Upgrade(String id) {
        this.id = id;
    }

    public Item item() { return ModRegistry.UPGRADES.get(this).get(); }

    /** Grip Soles are for tilted decks, and only Sable has those. Without it there is no recipe for them either. */
    public boolean isOfUse() { return this != SOLES || net.neoforged.fml.ModList.get().isLoaded("sable"); }

    @Nullable
    public static Upgrade of(ItemStack s) { return s.getItem() instanceof PartItem p ? p.upgrade : null; }

    /** What some work can't be done without. The others make any work go better. */
    public boolean isEquipment() { return switch (this) { case PLATING, KIT, SEALS, TANK, BATTERY, SOLES -> true; default -> false; }; }

    /** Those for anything, in every Cogling. */
    public static int slots() { return CoglingsConfig.get(CoglingsConfig.SLOTS); }
    public static boolean hasEquipmentSlot() { return slots() > 0 && CoglingsConfig.get(CoglingsConfig.EQUIPMENT_SLOT); }

    /** How many of the slots for anything are taken: the first piece of equipment sits in the one of its own. */
    public static int used(long packed) {
        int all = 0, equipment = 0;
        for (Upgrade u : list(packed)) {
            all++;
            if (u.isEquipment()) equipment++;
        }
        return all - (hasEquipmentSlot() ? Math.min(1, equipment) : 0);
    }

    /** Whether there is room for it beside those already built in. What is in stays in, also when the settings have changed since. */
    public boolean fitsBeside(long packed, int slots) { return slots > 0 && list(packed).size() < MOST && used(addTo(packed)) <= slots; }

    /** What a Cogling without it says. {@link #missing} reads that again on the other side. */
    public Component needed() { return Component.translatable(NEEDS, item().getDescription()); }

    /** The name of what is missing, if that is what was said. */
    @Nullable
    public static Object missing(Component said) { return said.getContents() instanceof net.minecraft.network.chat.contents.TranslatableContents t && t.getKey().equals(NEEDS) && t.getArgs().length == 1 ? t.getArgs()[0] : null; }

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
            case GEARS -> { // what counts is the way, not the time
                long saves = Math.round(100 - 100 * CoglingsConfig.get(CoglingsConfig.GEARS_COST) / CoglingsConfig.get(CoglingsConfig.GEARS_SPEED));
                yield Component.translatable(saves < 0 ? key + ".dear" : key, Math.round(100 * CoglingsConfig.get(CoglingsConfig.GEARS_SPEED) - 100), Math.abs(saves));
            }
            case PLATING -> Component.translatable(key, number(CoglingsConfig.get(CoglingsConfig.PLATING_HEALTH) / 2), number(CoglingsConfig.get(CoglingsConfig.PLATING_ARMOR)));
            case SOLES -> Component.translatable(key, CoglingsConfig.get(CoglingsConfig.SOLES_HOLD));
            case TANK -> Component.translatable(key, number(CoglingsConfig.get(CoglingsConfig.TANK_SIZE) / 1000.0));
            case BATTERY -> Component.translatable(key, Math.round(2.0 * CoglingsConfig.get(CoglingsConfig.PACK_WINDING) / CoglingsConfig.get(CoglingsConfig.MAX_TENSION)));
            case ROSTER, SEALS, KIT -> Component.translatable(key);
            case WHISTLE -> Component.translatable(key, CoglingsConfig.get(CoglingsConfig.WHISTLE_RANGE));
            case JUKEBOX -> Component.translatable(key, CoglingsConfig.get(CoglingsConfig.MUSIC_RANGE), Math.round(100 * CoglingsConfig.get(CoglingsConfig.MUSIC_SPEED) - 100), Math.round(100 * CoglingsConfig.get(CoglingsConfig.MUSIC_SAVING)));
        };
    }

    private static String number(double d) { return new DecimalFormat("0.##").format(d); }

    // ------------------------------------------------------------------------------------------------ a set of them in one number

    public static List<Upgrade> list(long packed) {
        List<Upgrade> l = new ArrayList<>(4);
        for (long p = packed; p != 0; p >>>= EACH) if ((p & KIND) <= VALUES.length && (p & KIND) > 0) l.add(VALUES[(int) (p & KIND) - 1]);
        return l;
    }

    private static long pack(List<Upgrade> l) {
        long p = 0;
        for (int i = Math.min(MOST, l.size()) - 1; i >= 0; i--) p = p << EACH | l.get(i).ordinal() + 1;
        return p;
    }

    public boolean isIn(long packed) {
        for (long p = packed; p != 0; p >>>= EACH) if ((p & KIND) == ordinal() + 1) return true;
        return false;
    }

    public long addTo(long packed) {
        if (isIn(packed)) return packed;
        List<Upgrade> l = list(packed);
        l.add(this);
        return pack(l);
    }

    public long removeFrom(long packed) {
        List<Upgrade> l = list(packed);
        l.remove(this);
        return pack(l);
    }

    public static ListTag save(long packed) {
        ListTag t = new ListTag();
        for (Upgrade u : list(packed)) t.add(StringTag.valueOf(u.id));
        return t;
    }

    public static long load(net.minecraft.nbt.CompoundTag from) {
        long p = 0;
        for (Tag t : from.getList("Upgrades", Tag.TAG_STRING)) for (Upgrade u : VALUES) if (u.id.equals(t.getAsString())) p = u.addTo(p);
        return p;
    }
}
