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
 * Some equipment makes a specialist of whoever wears it: see {@link Specialty}.
 * A Cogling's upgrades are kept in one number, eight bits each, in the order they were added: that is all clients have to be told. Seven of the bits say which it is, one is free.
 */
public enum Upgrade {
    // for anyone
    MAINSPRING("precision_mainspring"), FRAME("cargo_frame"), SPEEDOMETER("crank_speedometer"), LENS("farsight_lens"), GEARS("quickstep_gears"), PLATING("brass_plating"), SOLES("grip_soles"), TANK("tank_pack"), BATTERY("battery_pack"), ROSTER("duty_roster"), JUKEBOX("pocket_jukebox"), WHISTLE("signal_whistle"), SEALS("sealed_joints"), KIT("crafting_kit"),
    MAGNET("magnet_coil"), ARM("throwing_arm"), FLYWHEEL("flywheel_drive"), HASTY("hasty_spring"), HEELS("spring_heels"), RACK("sorting_rack"), ANTENNA("link_antenna"), EXTENDO("extendo_arms"), LAMPS("lamp_belt"), TETHER("ender_tether"), CASING("sturdy_casing"), POUCH("ender_pouch"), THROTTLE("throttle_valve"), WATER_WHEEL("little_water_wheel"), ROD("lightning_rod"), TOOLBOX("crew_toolbox"),
    SPRING("mainspring"), BOILER("little_boiler"), FURNACE("belly_furnace"), PRECISION_FURNACE("precision_belly_furnace"), PRESS("hand_press"), SCRAP("scrap_hatch"),
    ROLLERS("rail_rollers"), PARASOL("drop_parasol"), SHIELD("wrist_shield"), BELLOWS("breeze_bellows"), CAT("tin_cat"), PRECISION_MAGNET("precision_magnet_coil"), PRECISION_ARM("precision_throwing_arm"),
    PRECISION_FRAME("precision_cargo_frame"), PRECISION_POUCH("precision_ender_pouch"), PRECISION_WHISTLE("precision_signal_whistle"), PRECISION_ROSTER("precision_duty_roster"), PRECISION_JUKEBOX("precision_pocket_jukebox"),
    // what makes a specialist. Only the id is saved, so a new one goes to the others of its group
    // guard
    BULWARK("bulwark"), RAM_PLATE("ram_plate"), WHIRLIGIG("whirligig"), LONG_BARREL("long_barrel"), WIDE_BARREL("wide_barrel"), GLUE_POT("glue_pot"),
    // farm, build and dig
    SEED_DRILL("seed_drill"), COMPOST_DRUM("compost_drum"), WICKER_BASKET("wicker_basket"), FEEDING_BOTTLE("feeding_bottle"), HAND_BELL("hand_bell"), LASSO("lasso"), FISHING_NET("fishing_net"), SALVAGE_HOOK("salvage_hook"), LOG_TONGS("log_tongs"),
    FOLDING_CRANE("folding_crane"), EARTH_SCOOP("earth_scoop"), TREASURE_COMPASS("treasure_compass"), JACKHAMMER("jackhammer"), WRECKING_BALL("wrecking_ball"), PRY_BAR("pry_bar"), MASON_CHISEL("mason_chisel"),
    // upkeep and machines
    PANTOGRAPH("pantograph"), SIGNAL_BOOK("signal_book"), LOAD_GAUGE("load_gauge"), RACING_CRANK("racing_crank"), FLYWHEEL_HUB("flywheel_hub"), FIRE_TONGS("fire_tongs"), THERMOMETER("thermometer"), TALLY_BOARD("tally_board"), BLUEPRINT_ROLL("blueprint_roll"),
    FIELD_WINDER("field_winder"), RIVET_GUN("rivet_gun"), RESCUE_HOOK("rescue_hook"), PUMP_HOSE("pump_hose"), NUGGET_JAR("nugget_jar"), TORCH_QUIVER("torch_quiver"), LANTERN_HOOK("lantern_hook"), BUNG_BAG("bung_bag"), CANAL_RAKE("canal_rake"), PATINA_FLASK("patina_flask"), MASONS_TROWEL("masons_trowel"), POCKET_ANVIL("pocket_anvil"), SCRAP_HAMMER("scrap_hammer"), FOLDING_BOX("folding_box"),
    // deliver and serve
    CATCHERS_MITT("catchers_mitt"), SORTING_SATCHEL("sorting_satchel"), HOSE_REEL("hose_reel"), PARCEL_TWINE("parcel_twine"), MAIL_GLIDER("mail_glider"), TOOL_ROLL("tool_roll"), TRAIL_COMPASS("trail_compass"), CAMP_STOVE("camp_stove"), GUIDES_FLAG("guides_flag"), PICNIC_BASKET("picnic_basket"), BRASS_SCALES("brass_scales"), RECIPE_BOX("recipe_box"), STOCK_SLATE("stock_slate"),
    // medics and tide watchers
    DOCTORS_BAG("doctors_bag"), HOT_WATER_BOTTLE("hot_water_bottle"), FLASK_SLING("flask_sling"), DIVING_BELL("diving_bell"), LIFE_RING("life_ring"),
    // transport
    TICKET_PUNCH("ticket_punch"), LOADING_LIST("loading_list"), PLOW("plow"), STORM_BOOTS("storm_boots"), RAILWAY_WATCH("railway_watch"), STARTING_HANDLE("starting_handle"),
    ;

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

    /** What some work can't be done without, and what makes a specialist. The others make any work go better. */
    public boolean isEquipment() { return switch (this) { case PLATING, KIT, SEALS, TANK, BATTERY, SOLES -> true; default -> Specialty.of(this) != null; }; }

    /** It belongs to Redstone Links, and has to learn first to which. */
    public boolean isTuned() { return this == ANTENNA || this == THROTTLE; }

    /** What each of them is made from and does the work of, or null. Specialties know upgrades, so this is only put together once somebody asks. */
    private static final class Bases {
        static final Upgrade[] OF = new Upgrade[VALUES.length];
        static { for (Specialty s : Specialty.values()) OF[s.item.ordinal()] = s.base; OF[MAINSPRING.ordinal()] = SPRING; OF[PRECISION_FURNACE.ordinal()] = FURNACE; OF[PRECISION_MAGNET.ordinal()] = MAGNET; OF[PRECISION_ARM.ordinal()] = ARM;
            OF[PRECISION_FRAME.ordinal()] = FRAME; OF[PRECISION_POUCH.ordinal()] = POUCH; OF[PRECISION_WHISTLE.ordinal()] = WHISTLE; OF[PRECISION_ROSTER.ordinal()] = ROSTER; OF[PRECISION_JUKEBOX.ordinal()] = JUKEBOX; }
    }
    /** The plain equipment that this one is made from, or the simple upgrade that a Precision one is made from. */
    @Nullable public Upgrade base() { return Bases.OF[ordinal()]; }

    /** Those for anything, in every Cogling. */
    public static int slots() { return CoglingsConfig.get(CoglingsConfig.SLOTS); }
    /** The same for a Cogling with these: a Sturdy Casing makes room for one more. */
    public static int slots(long packed) { return slots() == 0 ? 0 : slots() + (CASING.isItselfIn(packed) ? 1 : 0); }
    public static boolean hasEquipmentSlot() { return slots() > 0 && CoglingsConfig.get(CoglingsConfig.EQUIPMENT_SLOT); }

    /** A Sturdy Casing whose slot is in use. It only comes off once there is room without it. */
    public static boolean holdsMore(long packed) { return CASING.isItselfIn(packed) && used(packed) > slots(); }

    /** How many of the slots for anything are taken: the first piece of equipment sits in the one of its own, and a Sturdy Casing takes none. */
    public static int used(long packed) {
        int all = 0, equipment = 0;
        for (Upgrade u : list(packed)) {
            if (u == CASING) continue;
            all++;
            if (u.isEquipment()) equipment++;
        }
        return all - (hasEquipmentSlot() ? Math.min(1, equipment) : 0);
    }

    /** Whether there is room for it beside those already built in. What is in stays in, also when the settings have changed since. */
    public boolean fitsBeside(long packed, int slots) {
        long after = insteadOf(replaces(packed), packed);
        return slots > 0 && list(packed).size() - replaces(packed).size() < MOST && used(after) <= Math.max(slots, replaces(packed).isEmpty() ? 0 : used(packed));
    }

    /** What a Cogling without it says. {@link #missing} reads that again on the other side. */
    public Component needed() { return Component.translatable(NEEDS, item().getDescription()); }

    /** The name of what is missing, if that is what was said. */
    @Nullable
    public static Object missing(Component said) { return said.getContents() instanceof net.minecraft.network.chat.contents.TranslatableContents t && t.getKey().equals(NEEDS) && t.getArgs().length == 1 ? t.getArgs()[0] : null; }

    /** The plain equipment whose work it does: its own, or that of what it is made from. */
    public Upgrade plain() { return base() == null ? this : base(); }

    /** There is only room for one pack. */
    @Nullable
    public Upgrade rival() { return plain() == TANK ? BATTERY : plain() == BATTERY ? TANK : null; }

    /** What does the same work as it in another way. There is only room for one of each. */
    private static final List<List<Upgrade>> INSTEAD = List.of(List.of(SPRING, MAINSPRING, HASTY), List.of(FURNACE, PRECISION_FURNACE), List.of(GEARS, FLYWHEEL, HEELS, ROLLERS), List.of(FRAME, PRECISION_FRAME, RACK), List.of(MAGNET, PRECISION_MAGNET), List.of(ARM, PRECISION_ARM),
        List.of(POUCH, PRECISION_POUCH), List.of(WHISTLE, PRECISION_WHISTLE), List.of(ROSTER, PRECISION_ROSTER), List.of(JUKEBOX, PRECISION_JUKEBOX));

    /** Those it can't be together with, because they belong in the same place. */
    public List<Upgrade> others() {
        for (List<Upgrade> l : INSTEAD) if (l.contains(this)) return l.stream().filter(u -> u != this).toList();
        return List.of();
    }

    /** What it does, with the numbers from the config. */
    public MutableComponent effect() {
        String key = "create_coglings.part." + id;
        return switch (this) {
            case MAINSPRING -> Component.translatable(key, number(CoglingsConfig.get(CoglingsConfig.SPRING_FACTOR)));
            case SPRING -> Component.translatable(key, number(CoglingsConfig.get(CoglingsConfig.SPRING_PLAIN)));
            case PRECISION_FURNACE -> Component.translatable(key, CoglingsConfig.get(CoglingsConfig.FURNACE_WINDING));
            case FRAME -> Component.translatable(key, CoglingsConfig.get(CoglingsConfig.LOAD_FRAME), CoglingsConfig.get(CoglingsConfig.LOAD));
            case PRECISION_FRAME -> Component.translatable(key, CoglingsConfig.get(CoglingsConfig.LOAD_BIG), CoglingsConfig.get(CoglingsConfig.LOAD_FRAME));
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
            case WHISTLE -> Component.translatable(key, CoglingsConfig.get(CoglingsConfig.WHISTLE_RANGE));
            case JUKEBOX -> Component.translatable(key, CoglingsConfig.get(CoglingsConfig.MUSIC_RANGE));
            case PRECISION_WHISTLE -> Component.translatable(key, CoglingsConfig.get(CoglingsConfig.WHISTLE_RANGE));
            case MAGNET -> Component.translatable(key, CoglingsConfig.get(CoglingsConfig.MAGNET_RANGE));
            case ARM -> Component.translatable(key, CoglingsConfig.get(CoglingsConfig.ARM_RANGE));
            case PRECISION_MAGNET -> Component.translatable(key, CoglingsConfig.get(CoglingsConfig.PRECISION_MAGNET_RANGE));
            case PRECISION_ARM -> Component.translatable(key, CoglingsConfig.get(CoglingsConfig.PRECISION_ARM_RANGE));
            case ROLLERS -> Component.translatable(key, Math.round(100 * CoglingsConfig.get(CoglingsConfig.ROLLERS_SPEED) - 100));
            case BELLOWS -> Component.translatable(key, CoglingsConfig.get(CoglingsConfig.BELLOWS_RANGE));
            case FLYWHEEL -> Component.translatable(key, Math.round(100 * CoglingsConfig.get(CoglingsConfig.FLYWHEEL_SPEED) - 100));
            case HASTY -> Component.translatable(key, Math.round(100 * CoglingsConfig.get(CoglingsConfig.HASTY_SPEED) - 100), Math.round(100 - 100 * CoglingsConfig.get(CoglingsConfig.HASTY_SLOW)));
            case HEELS -> Component.translatable(key, CoglingsConfig.get(CoglingsConfig.HEELS_HEIGHT));
            case RACK -> Component.translatable(key, net.coglings.entity.Cogling.RACK_PLACES, CoglingsConfig.get(CoglingsConfig.LOAD_RACK));
            case LAMPS -> Component.translatable(key, net.coglings.entity.LampBelt.ROOM);
            case THROTTLE -> Component.translatable(key, Math.round(100 - 100 * CoglingsConfig.get(CoglingsConfig.THROTTLE_SLOW)), Math.round(100 * CoglingsConfig.get(CoglingsConfig.THROTTLE_FAST) - 100));
            case ROD -> Component.translatable(key, CoglingsConfig.get(CoglingsConfig.ROD_RANGE), CoglingsConfig.get(CoglingsConfig.ROD_CREW));
            case TOOLBOX -> Component.translatable(key, CoglingsConfig.get(CoglingsConfig.TOOLBOX_RANGE));
            case EXTENDO -> Component.translatable(key, CoglingsConfig.get(CoglingsConfig.EXTENDO_RANGE));
            default -> Component.translatable(key);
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

    /** Whether its work can be done with these: also with something that was made from it. */
    public boolean isIn(long packed) {
        for (long p = packed; p != 0; p >>>= EACH) {
            int kind = (int) (p & KIND) - 1;
            if (kind == ordinal() || kind >= 0 && kind < VALUES.length && Bases.OF[kind] == this) return true;
        }
        return false;
    }

    /** This one itself, and nothing else in its place. */
    public boolean isItselfIn(long packed) { return list(packed).contains(this); }

    public long addTo(long packed) {
        if (isItselfIn(packed)) return packed;
        List<Upgrade> l = list(packed);
        l.add(this);
        return pack(l);
    }

    /** In the place of others, where the first of them was. */
    public long insteadOf(List<Upgrade> old, long packed) {
        if (old.isEmpty()) return addTo(packed);
        List<Upgrade> l = list(packed);
        l.set(l.indexOf(old.get(0)), this);
        l.removeAll(old);
        return pack(l);
    }

    /** What has to come out when this goes in: a Cogling has one specialty at a time, and it takes the place of the equipment it is made from. It also has one spring and one drive for its legs. */
    public List<Upgrade> replaces(long packed) {
        List<Upgrade> out = new ArrayList<>(2);
        if (isItselfIn(packed)) return out;
        for (Upgrade o : others()) if (o.isItselfIn(packed)) out.add(o);
        if (Specialty.of(this) == null) return out;
        if (Specialty.in(packed) instanceof Specialty now) out.add(now.item);
        if (base() != null && base().isItselfIn(packed)) out.add(base());
        return out;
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
