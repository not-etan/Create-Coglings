package net.coglings;

import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Stream;
import javax.annotation.Nullable;
import net.coglings.card.Trade;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;

/**
 * What sort of worker a Cogling is within its trade. It follows from a piece of equipment: a Guard with a Bulwark is a Shieldbearer.
 * Whoever works as one gets better at it, rank by rank ({@link Training}), and picks a talent on the way.
 */
public enum Specialty {
    // guard
    BULWARK(Upgrade.BULWARK, Upgrade.PLATING, List.of(Trade.GUARD), Talent.TOUGH, Talent.TINKERER, Talent.SPIKED_RIM, Talent.WIDE_RIM, Talent.TEACHER, Talent.RESCUE, Talent.SHIELD_SLAM),
    RAM_PLATE(Upgrade.RAM_PLATE, Upgrade.PLATING, List.of(Trade.GUARD), Talent.BRISK, Talent.TOUGH, Talent.LONG_RUN, Talent.SECOND_WIND, Talent.RESCUE, Talent.WATCHFUL, Talent.STRIKE),
    WHIRLIGIG(Upgrade.WHIRLIGIG, Upgrade.PLATING, List.of(Trade.GUARD), Talent.THRIFTY, Talent.TOUGH, Talent.LONG_FINS, Talent.STEADY_TOP, Talent.TEACHER, Talent.RESCUE, Talent.ARROW_BOUNCER),
    LONG_BARREL(Upgrade.LONG_BARREL, Upgrade.PLATING, List.of(Trade.SPUDSLINGER), Talent.THRIFTY, Talent.TINKERER, Talent.LONG_SCOPE, Talent.SPUD_SAVER, Talent.WATCHFUL, Talent.TEACHER, Talent.SKEWER),
    WIDE_BARREL(Upgrade.WIDE_BARREL, Upgrade.PLATING, List.of(Trade.SPUDSLINGER), Talent.TOUGH, Talent.BRISK, Talent.FULL_LOAD, Talent.SPUD_SAVER, Talent.RESCUE, Talent.TEACHER, Talent.BLAST_BACK),
    GLUE_POT(Upgrade.GLUE_POT, Upgrade.PLATING, List.of(Trade.SPUDSLINGER), Talent.THRIFTY, Talent.BRISK, Talent.THICK_GLUE, Talent.EASY_TARGET, Talent.WATCHFUL, Talent.TEACHER, Talent.SPLASH),
    // farm, build and dig
    // upkeep and machines
    PANTOGRAPH(Upgrade.PANTOGRAPH, null, List.of(Trade.OPERATOR, Trade.ENGINEER), Talent.FILTER_COPY, Talent.LONG_REACH, Talent.LAST_TOUCH, Talent.MIRROR, Talent.TEACHER, Talent.SPEAKS_UP, Talent.ALL_AT_ONCE),
    SIGNAL_BOOK(Upgrade.SIGNAL_BOOK, null, List.of(Trade.OPERATOR, Trade.ENGINEER), Talent.GOOD_MEMORY, Talent.SOFT_CHANGE, Talent.FIRST_TO_LAST, Talent.STEP_BY_STEP, Talent.TEACHER, Talent.ALARM, Talent.LONG_ARM),
    LOAD_GAUGE(Upgrade.LOAD_GAUGE, null, List.of(Trade.OPERATOR, Trade.ENGINEER, Trade.CRANKER), Talent.FORESIGHT, Talent.QUICK_BACK, Talent.FAIR_TURNS, Talent.EMERGENCY, Talent.SPEAKS_UP, Talent.TEACHER, Talent.JUST_ENOUGH),
    RACING_CRANK(Upgrade.RACING_CRANK, Upgrade.SPEEDOMETER, List.of(Trade.CRANKER), Talent.LAST_DROP, Talent.QUICK_SIP, Talent.RUN_UP, Talent.FRESH_START, Talent.TEACHER, Talent.HELPING_HAND, Talent.HAND_OVER),
    FLYWHEEL_HUB(Upgrade.FLYWHEEL_HUB, null, List.of(Trade.CRANKER), Talent.HEAVY_WHEEL, Talent.QUICK_SIP, Talent.PEAK_POWER, Talent.TWO_CRANKS, Talent.HELPING_HAND, Talent.SPEAKS_UP, Talent.LONG_SWING),
    FIRE_TONGS(Upgrade.FIRE_TONGS, null, List.of(Trade.STOKER), Talent.BIG_BATCH, Talent.HOT_HANDS, Talent.SPARKS, Talent.SCRAPS, Talent.TEACHER, Talent.TIDY, Talent.CHARCOAL),
    THERMOMETER(Upgrade.THERMOMETER, null, List.of(Trade.STOKER), Talent.ODDS_AND_ENDS, Talent.GOOD_AIM, Talent.ASHES, Talent.HOT_SPOT, Talent.SPEAKS_UP, Talent.TEACHER, Talent.STEAM_SENSE),
    TALLY_BOARD(Upgrade.TALLY_BOARD, Upgrade.KIT, List.of(Trade.CRAFTER), Talent.ON_THE_DOT, Talent.KEEPS_SOME, Talent.BEST_SELLERS, Talent.NIGHT_SHIFT, Talent.SPEAKS_UP, Talent.TEACHER, Talent.PACKS_BLOCKS),
    BLUEPRINT_ROLL(Upgrade.BLUEPRINT_ROLL, Upgrade.KIT, List.of(Trade.CRAFTER), Talent.THINKS_AHEAD, Talent.KEEPS_SOME, Talent.SPARE_TOOL, Talent.PATTERN_BOOK, Talent.TEACHER, Talent.HELPING_HAND, Talent.HAND_DELIVERY),
    // deliver and serve
    // transport
    ;

    private static final Map<Upgrade, Specialty> BY_ITEM = new EnumMap<>(Upgrade.class);
    static { for (Specialty s : values()) BY_ITEM.put(s.item, s); }

    public final Upgrade item;
    /** The plain equipment that it is made from. It does everything that does. */
    @Nullable public final Upgrade base;
    public final List<Trade> trades;
    /** Two for each of the ranks II, III and IV, and the masterstroke. */
    private final Talent[] talents;

    Specialty(Upgrade item, @Nullable Upgrade base, List<Trade> trades, Talent... talents) {
        this.item = item;
        this.base = base;
        this.trades = trades;
        this.talents = talents;
        if (talents.length != 7) throw new IllegalArgumentException(name());
    }

    @Nullable public static Specialty of(@Nullable Upgrade u) { return u == null ? null : BY_ITEM.get(u); }

    /** The one among these upgrades. There is never more than one. */
    @Nullable
    public static Specialty in(long packed) {
        for (Upgrade u : Upgrade.list(packed)) if (of(u) instanceof Specialty s) return s;
        return null;
    }

    public static List<Specialty> of(@Nullable Trade t) { return t == null ? List.of() : Stream.of(values()).filter(s -> s.serves(t)).toList(); }

    public boolean serves(@Nullable Trade t) { return t != null && trades.contains(t); }

    /** What it is called for its work with this: "Shieldbearer". */
    public MutableComponent calling(Trade t) { return Component.translatable("create_coglings.worker." + item.id + "." + t.id); }

    /** The talent on one side of a rank from 2 to 5, side 1 or 2. On the last there is only one. */
    public Talent talent(int rank, int side) { return talents[rank == Training.RANKS ? 6 : 2 * (rank - 2) + side - 1]; }

    /** Whether one with this training has that talent. */
    public boolean has(Training t, Talent what) {
        int rank = t.rank();
        for (int r = 2; r <= Math.min(rank, Training.RANKS - 1); r++) if (t.pick(r) > 0 && talent(r, t.pick(r)) == what) return true;
        return rank == Training.RANKS && talents[6] == what;
    }
}
