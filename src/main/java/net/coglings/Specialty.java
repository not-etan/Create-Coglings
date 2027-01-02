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
    BULWARK(Upgrade.BULWARK, Upgrade.PLATING, List.of(Trade.GUARD), Talent.COUNTERBLOW, Talent.TINKERER, Talent.SPIKED_RIM, Talent.WIDE_RIM, Talent.TEACHER, Talent.RESCUE, Talent.SHIELD_SLAM),
    RAM_PLATE(Upgrade.RAM_PLATE, Upgrade.PLATING, List.of(Trade.GUARD), Talent.HARD_HEAD, Talent.LIGHT_FEET, Talent.LONG_RUN, Talent.SECOND_WIND, Talent.RESCUE, Talent.WATCHFUL, Talent.STRIKE),
    WHIRLIGIG(Upgrade.WHIRLIGIG, Upgrade.PLATING, List.of(Trade.GUARD), Talent.FREE_WHEEL, Talent.HARD_TO_HIT, Talent.LONG_FINS, Talent.ONE_MORE_TURN, Talent.TEACHER, Talent.RESCUE, Talent.ARROW_BOUNCER),
    LONG_BARREL(Upgrade.LONG_BARREL, Upgrade.PLATING, List.of(Trade.SPUDSLINGER), Talent.OPENING_SHOT, Talent.CLEAR_SHOT, Talent.LONG_SCOPE, Talent.SPUD_SAVER, Talent.WATCHFUL, Talent.TEACHER, Talent.SKEWER),
    WIDE_BARREL(Upgrade.WIDE_BARREL, Upgrade.PLATING, List.of(Trade.SPUDSLINGER), Talent.POINT_BLANK, Talent.QUICK_HANDS, Talent.FULL_LOAD, Talent.SPUD_SAVER, Talent.RESCUE, Talent.TEACHER, Talent.BLAST_BACK),
    GLUE_POT(Upgrade.GLUE_POT, Upgrade.PLATING, List.of(Trade.SPUDSLINGER), Talent.GUMMED_UP, Talent.GROUNDED, Talent.THICK_GLUE, Talent.EASY_TARGET, Talent.WATCHFUL, Talent.TEACHER, Talent.SPLASH),
    // farm, build and dig
    SEED_DRILL(Upgrade.SEED_DRILL, null, List.of(Trade.FARMER, Trade.FORESTER, Trade.REEFKEEPER, Trade.GARDENER), Talent.SPROUTED, Talent.STRAIGHT_ROWS, Talent.WELL_WATERED, Talent.SEED_BAG, Talent.TIDY, Talent.TEACHER, Talent.WIDE_DRILL),
    COMPOST_DRUM(Upgrade.COMPOST_DRUM, null, List.of(Trade.FARMER, Trade.FORESTER, Trade.GARDENER), Talent.WARM_HEAP, Talent.LEFTOVERS, Talent.WELL_FED, Talent.BONE_BAG, Talent.TIDY, Talent.HELPING_HAND, Talent.GREEN_THUMB),
    WICKER_BASKET(Upgrade.WICKER_BASKET, null, List.of(Trade.FARMER, Trade.REEFKEEPER, Trade.GARDENER), Talent.SPREADER, Talent.HANDFUL, Talent.LUCKY_FIND, Talent.DEEP_POCKETS, Talent.TEACHER, Talent.ALARM, Talent.BUMPER_BASKET),
    FEEDING_BOTTLE(Upgrade.FEEDING_BOTTLE, null, List.of(Trade.HERDER), Talent.WELL_RAISED, Talent.MANY_SPOUTS, Talent.SECOND_HELPING, Talent.HOMEBODY, Talent.TEACHER, Talent.HELPING_HAND, Talent.TWINS),
    HAND_BELL(Upgrade.HAND_BELL, null, List.of(Trade.HERDER, Trade.WRANGLER), Talent.KIND_BELL, Talent.WARNING_BELL, Talent.DINNER_BELL, Talent.LULLABY, Talent.TEACHER, Talent.ALARM, Talent.EVENING_BELL),
    LASSO(Upgrade.LASSO, null, List.of(Trade.WRANGLER), Talent.SWEET_TALK, Talent.ONE_OF_EACH, Talent.TWO_BY_TWO, Talent.LONG_ROPE, Talent.TEACHER, Talent.ALARM, Talent.DOUBLE_LOOP),
    FISHING_NET(Upgrade.FISHING_NET, null, List.of(Trade.ANGLER), Talent.CHUM, Talent.ICE_HOLE, Talent.FINE_MESH, Talent.SET_NET, Talent.TEACHER, Talent.ALARM, Talent.FULL_NET),
    SALVAGE_HOOK(Upgrade.SALVAGE_HOOK, null, List.of(Trade.ANGLER), Talent.TAKE_APART, Talent.GETTING_WARMER, Talent.MAGNET, Talent.SAME_SPOT, Talent.TEACHER, Talent.HELPING_HAND, Talent.SUNKEN_CHEST),
    LOG_TONGS(Upgrade.LOG_TONGS, null, List.of(Trade.FORESTER), Talent.SHAKE_DOWN, Talent.EASY_LOAD, Talent.NURSERY, Talent.WHOLE_GROVE, Talent.TIDY, Talent.TEACHER, Talent.TIMBER),
    FOLDING_CRANE(Upgrade.FOLDING_CRANE, null, List.of(Trade.BUILDER, Trade.WRECKER, Trade.PAVER), Talent.HOIST, Talent.IN_THE_SWING, Talent.LONG_JIB, Talent.CRANE_CREW, Talent.TIDY, Talent.TEACHER, Talent.THREE_HOOKS),
    EARTH_SCOOP(Upgrade.EARTH_SCOOP, null, List.of(Trade.BUILDER, Trade.MINER, Trade.RELIC_HUNTER), Talent.FILL_IN, Talent.SIFTER, Talent.PIT_LAMPS, Talent.PAY_DIRT, Talent.TIDY, Talent.HELPING_HAND, Talent.WIDE_SCOOP),
    TREASURE_COMPASS(Upgrade.TREASURE_COMPASS, null, List.of(Trade.MINER, Trade.RELIC_HUNTER), Talent.DEEP_NEEDLE, Talent.FULL_VEIN, Talent.PIT_LAMPS, Talent.LUCKY_STRIKE, Talent.TEACHER, Talent.ALARM, Talent.TUNNELS),
    JACKHAMMER(Upgrade.JACKHAMMER, null, List.of(Trade.MINER), Talent.HARD_BIT, Talent.GRAVEL, Talent.AIR_HOSE, Talent.IN_THE_SWING, Talent.TEACHER, Talent.HELPING_HAND, Talent.FULL_STEAM),
    WRECKING_BALL(Upgrade.WRECKING_BALL, null, List.of(Trade.WRECKER), Talent.GRAVEL, Talent.SOFT_LANDING, Talent.STAND_BACK, Talent.IN_THE_SWING, Talent.TIDY, Talent.TEACHER, Talent.BIG_SWING),
    PRY_BAR(Upgrade.PRY_BAR, null, List.of(Trade.WRECKER), Talent.STRIP_DOWN, Talent.BEHIND_THE_WALL, Talent.FILL_IN, Talent.IN_THE_SWING, Talent.TIDY, Talent.HELPING_HAND, Talent.WHOLE_WALL),
    MASON_CHISEL(Upgrade.MASON_CHISEL, null, List.of(Trade.BUILDER, Trade.PAVER), Talent.CARPENTER, Talent.WEATHERED, Talent.SECOND_CUT, Talent.DEEP_POCKETS, Talent.TEACHER, Talent.TIDY, Talent.TWO_HANDS),
    // upkeep and machines
    // deliver and serve
    // medics and tide watchers
    DOCTORS_BAG(Upgrade.DOCTORS_BAG, null, List.of(Trade.MEDIC), Talent.ON_THE_DOUBLE, Talent.DEEP_POCKETS, Talent.GAUZE, Talent.ANTIDOTE, Talent.HELPING_HAND, Talent.WATCHFUL, Talent.SMELLING_SALTS),
    HOT_WATER_BOTTLE(Upgrade.HOT_WATER_BOTTLE, null, List.of(Trade.MEDIC), Talent.HOT_COCOA, Talent.WARM_GEARS, Talent.WARM_ROOM, Talent.DEEP_REST, Talent.TEACHER, Talent.HELPING_HAND, Talent.GOLDEN_GLOW),
    FLASK_SLING(Upgrade.FLASK_SLING, null, List.of(Trade.MEDIC), Talent.BITTER_PILL, Talent.SWEET_AFTERTASTE, Talent.STRONG_ARM, Talent.HALF_FLASKS, Talent.TEACHER, Talent.WATCHFUL, Talent.BATTLE_BREW),
    DIVING_BELL(Upgrade.DIVING_BELL, Upgrade.SEALS, List.of(Trade.TIDE_WATCHER), Talent.BUBBLE_CURTAIN, Talent.GOOD_FINS, Talent.BIG_BELL, Talent.SPARE_AIR, Talent.TEACHER, Talent.WATCHFUL, Talent.CLEAR_WATER),
    LIFE_RING(Upgrade.LIFE_RING, Upgrade.SEALS, List.of(Trade.TIDE_WATCHER, Trade.DECKHAND), Talent.SOFT_LANDING, Talent.FISH_IT_OUT, Talent.LONG_LINE, Talent.WARM_TOWEL, Talent.TEACHER, Talent.HELPING_HAND, Talent.EVERY_SOUL),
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
