package net.coglings;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.netty.buffer.ByteBuf;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import net.coglings.Parts.Part;
import net.coglings.Parts.Slot;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;

/**
 * A body put together from parts: one for each slot, each with a dye and a metal of its own. Everything is in one number, seven bits for a part, five for its dye
 * and four for its metal, so that it is cheap to send and to compare. On disk it is written in words, since the order of the parts may change.
 */
public record Build(long bits) {
    /** The dye of a part. The first is whatever the Cogling itself is painted, the colour of its crew. */
    public enum Dye {
        CREW(0), COPPER(0xd9724c), WHITE(0xe4e4e0), YELLOW(0xe3b23c), ORANGE(0xe8862e), RED(0xb83c36), BROWN(0x8c5c3c), PINK(0xeaa0b8), MAGENTA(0xb850a6), PURPLE(0x8a5cb8), BLUE(0x4f8fd0), LIGHT_BLUE(0x86c8e8), CYAN(0x2f9c9c), GREEN(0x5fa05a), LIME(0x93c83e), GRAY(0x74797e), BLACK(0x3a3c44);
        public static final List<Dye> ALL = List.of(values());
        public final int rgb;
        Dye(int rgb) { this.rgb = rgb; }
        public String id() { return name().toLowerCase(java.util.Locale.ROOT); }
        public Component title() { return Component.translatable("create_coglings.dye." + id()); }
    }

    /** What the main material of a part is made of. The order is that of the pictures on the sheet. */
    public enum Metal {
        DRAWN(0xd3a155, 0x8f9691), BRASS(0xc98f4f, 0xfff0a8), COPPER(0xb85532, 0xf9b7a2), VERDIGRIS(0x4f9c88, 0xbfe8d2), ANDESITE(0x82878a, 0xb9c1b9), STEEL(0x8f9bab, 0xe6eef6), DARK_IRON(0x42454e, 0x8f95a0), CREAM(0xdccda6, 0xfffdf4), OAK(0x6a4c2c, 0xb58c58);
        public static final List<Metal> ALL = List.of(values());
        /** For the button that stands for it. */
        public final int mid, light;
        Metal(int mid, int light) { this.mid = mid; this.light = light; }
        public String id() { return name().toLowerCase(java.util.Locale.ROOT); }
        public Component title() { return Component.translatable("create_coglings.metal." + id()); }
    }

    private static final int PART = 7, DYE = 5, METAL = 4, EACH = PART + DYE + METAL;
    /** The one everybody knows, from parts. */
    public static final Build FIRST = new Build(0);

    private int get(Slot s, int from, int size) { return (int) (bits >>> s.ordinal() * EACH + from) & (1 << size) - 1; }

    private Build set(Slot s, int from, int size, int to) {
        int at = s.ordinal() * EACH + from;
        long mask = (1L << size) - 1;
        return new Build(bits & ~(mask << at) | (to & mask) << at);
    }

    public Part part(Slot s) { return Parts.of(s, get(s, 0, PART)); }
    public Dye dye(Slot s) { int i = get(s, PART, DYE); return i < Dye.ALL.size() ? Dye.ALL.get(i) : Dye.CREW; }
    public Metal metal(Slot s) { int i = get(s, PART + DYE, METAL); return i < Metal.ALL.size() ? Metal.ALL.get(i) : Metal.DRAWN; }
    public Build with(Part p) { return p.slot() == null ? this : set(p.slot(), 0, PART, p.index()); }
    public Build with(Slot s, Dye d) { return set(s, PART, DYE, d.ordinal()); }
    public Build with(Slot s, Metal m) { return set(s, PART + DYE, METAL, m.ordinal()); }

    /** The same with all colours of one of its parts. */
    public Build synced(Slot from) {
        Build b = this;
        for (Slot s : Slot.ALL) b = b.with(s, dye(from)).with(s, metal(from));
        return b;
    }

    /** All parts in the same dye and metal. */
    public boolean isSynced() { return synced(Slot.HEAD).equals(this); }

    private static final long DYES = ~allDyes();
    private static long allDyes() {
        Build none = new Build(0);
        for (Slot s : Slot.ALL) none = none.set(s, PART, DYE, (1 << DYE) - 1);
        return none.bits;
    }

    /** Parts and metals alone. */
    public long undyed() { return bits & DYES; }

    /** The same parts, whatever their colours. */
    public boolean sameParts(Build b) {
        for (Slot s : Slot.ALL) if (part(s) != b.part(s)) return false;
        return true;
    }

    /** Other parts in these colours. */
    public Build takeParts(Build b) {
        Build r = this;
        for (Slot s : Slot.ALL) r = r.with(b.part(s));
        return r;
    }

    /** Without anything that does not exist, whoever sent it. */
    public Build checked() {
        Build b = FIRST;
        for (Slot s : Slot.ALL) b = b.with(part(s)).with(s, dye(s)).with(s, metal(s));
        return b;
    }

    /** One slot as it is saved. */
    private record Worn(String part, String dye, String metal) {
        static final Codec<Worn> CODEC = RecordCodecBuilder.create(i -> i.group(Codec.STRING.fieldOf("part").forGetter(Worn::part), Codec.STRING.optionalFieldOf("dye", "crew").forGetter(Worn::dye), Codec.STRING.optionalFieldOf("metal", "drawn").forGetter(Worn::metal)).apply(i, Worn::new));
    }

    public static final Codec<Build> CODEC = Codec.unboundedMap(Codec.STRING, Worn.CODEC).xmap(Build::read, Build::write);
    public static final StreamCodec<ByteBuf, Build> STREAM_CODEC = ByteBufCodecs.VAR_LONG.map(Build::new, Build::bits).map(Build::checked, b -> b);

    private static Build read(Map<String, Worn> saved) {
        Build b = FIRST;
        for (Slot s : Slot.ALL) {
            Worn w = saved.get(s.id);
            if (w == null) continue;
            b = b.with(Parts.of(s, w.part));
            for (Dye d : Dye.ALL) if (d.id().equals(w.dye)) b = b.with(s, d);
            for (Metal m : Metal.ALL) if (m.id().equals(w.metal)) b = b.with(s, m);
        }
        return b;
    }

    private Map<String, Worn> write() { return Slot.ALL.stream().collect(Collectors.toMap(s -> s.id, s -> new Worn(part(s).id(), dye(s).id(), metal(s).id()))); }

    public static Build of(String head, String torso, String legs, String arms) {
        return FIRST.with(Parts.of(Slot.HEAD, head)).with(Parts.of(Slot.TORSO, torso)).with(Parts.of(Slot.LEGS, legs)).with(Parts.of(Slot.ARMS, arms));
    }

    /** Parts that go well together. Some have colours of their own; the others take those the Cogling has. */
    public record Set(String id, Build build, boolean colored) {
        public Component title() { return Component.translatable("create_coglings.set." + id); }
    }

    public static final List<Set> SETS;

    /** This one in the parts of a set, and in its colours if it has any. Those of a set that was worn as it is go with it. */
    public Build takeSet(Set s) {
        if (s.colored) return s.build;
        for (Set worn : SETS) if (worn.colored && worn.build.equals(this)) return s.build;
        return takeParts(s.build);
    }

    private static Build colored(String[] p) {
        Build b = FIRST;
        for (Slot s : Slot.ALL) {
            String[] w = p[s.ordinal() + 1].split("/");
            b = b.with(Parts.of(s, w[0])).with(s, Dye.valueOf(w[1].toUpperCase(java.util.Locale.ROOT))).with(s, Metal.valueOf(w[2].toUpperCase(java.util.Locale.ROOT)));
        }
        return b;
    }

    static {
        List<Set> l = new ArrayList<>();
        for (String s : new String[] {"original original original boots claws", "watchman watchman watch tall gauntlets", "masked_guard watchc cloak steel sleeves", "squire squire cuirass greaves shield", "gatekeeper squired squired platedlegs squired", "knight visor plated armored plates", "stove stove firebox stovelegs stovepipes",
            "lantern lantern ribs four lamps", "lighthouse lighthouse overcoat twowheels long", "diver diver divesuit diverboots divegloves", "cask cask barrel cartwheels bandedarms", "smith welder smith heavy gauntlets", "foreman foreman foreman boots claws", "stationmaster stationmaster stationmaster boots epaulettes",
            "driver flatcap overalls tires mittens", "aviator goggles shortjacket kneepads wrapped", "hefter brow docker pistons heavy", "miner gearbox toolbelt minecart grabber", "marble cyclops sunken marble balls", "springs oddeyes slats springs springs", "walker tusks frame six pistons"}) {
            String[] p = s.split(" ");
            l.add(new Set(p[0], of(p[1], p[2], p[3], p[4]), false));
        }
        for (String s : new String[] { // part, dye and metal
            "teakettle sunken/copper/copper barrel/copper/copper stovelegs/brown/dark_iron stovepipes/copper/copper",
            "baker flatcap/white/cream smith/white/cream boots/brown/oak mittens/orange/cream",
            "librarian monocle/green/brass waistcoat/green/oak tall/brown/oak long/green/brass",
            "stargazer goggles/purple/brass cloak/purple/dark_iron tallfour/blue/brass telescopearms/purple/brass",
            "rainy_day hooded/yellow/brass poncho/yellow/steel diverboots/yellow/dark_iron sleeves/yellow/steel",
            "first_snow bigface/light_blue/cream overcoat/white/steel skates/light_blue/steel puffed/light_blue/cream",
            "toymaker oddeyes/red/oak overalls/blue/oak ballknees/yellow/oak balls/red/oak",
            "tall_clock longface/brown/oak glass/brown/oak steel/brown/oak bandedarms/brown/brass",
            "bandleader radiator/red/brass sentry/red/brass greaves/black/brass epaulettes/red/brass",
            "bellhop tiny/red/brass shortjacket/red/brass fourwheels/black/brass wrapped/red/cream",
            "weathervane brow/cyan/verdigris plated/green/verdigris wheel/cyan/verdigris layered/cyan/verdigris",
            "patchwork wideface/yellow/drawn wedge/red/drawn kneepads/green/drawn drumshoulders/blue/drawn",
            "old_mill cask/brown/oak hopperchest/brown/oak cartwheels/brown/oak spanners/brown/andesite",
            "soda_shop cyclops/light_blue/cream slats/light_blue/cream marble/pink/steel hose/light_blue/cream",
            "greenhouse lantern/green/verdigris glass/green/verdigris minecart/green/verdigris bellows/lime/verdigris",
            "campfire stove/red/dark_iron firebox/orange/dark_iron kneepads/brown/oak lamps/orange/dark_iron",
            "music_box gearbox/magenta/oak coil/magenta/brass scissor/magenta/brass bucklers/magenta/oak",
            "postmaster stationmaster/blue/brass sash/blue/steel bigsmall/blue/drawn pincers/blue/brass",
            "harvest andesite/green/oak overalls/orange/oak tires/green/oak domed/orange/brass",
            "sweet_shop visor/pink/cream sunken/pink/cream springs/magenta/cream fists/pink/cream"}) {
            String[] p = s.split(" ");
            l.add(new Set(p[0], colored(p), true));
        }
        SETS = List.copyOf(l);
    }
}
