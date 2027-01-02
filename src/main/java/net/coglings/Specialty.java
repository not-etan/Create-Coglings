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
    WRECKING_BALL(Upgrade.WRECKING_BALL, null, List.of(Trade.WRECKER), Talent.GRAVEL, Talent.CLEAN_BREAK, Talent.STAND_BACK, Talent.IN_THE_SWING, Talent.TIDY, Talent.TEACHER, Talent.BIG_SWING),
    PRY_BAR(Upgrade.PRY_BAR, null, List.of(Trade.WRECKER), Talent.STRIP_DOWN, Talent.BEHIND_THE_WALL, Talent.FILL_IN, Talent.IN_THE_SWING, Talent.TIDY, Talent.HELPING_HAND, Talent.WHOLE_WALL),
    MASON_CHISEL(Upgrade.MASON_CHISEL, null, List.of(Trade.BUILDER, Trade.PAVER), Talent.CARPENTER, Talent.WEATHERED, Talent.SECOND_CUT, Talent.DEEP_POCKETS, Talent.TEACHER, Talent.TIDY, Talent.TWO_HANDS),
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
    FIELD_WINDER(Upgrade.FIELD_WINDER, Upgrade.BATTERY, List.of(Trade.MECHANIC), Talent.QUICK_KEY, Talent.LONG_KEY, Talent.ON_CALL, Talent.GOOD_START, Talent.TEACHER, Talent.SPEAKS_UP, Talent.TWO_KEYS),
    RIVET_GUN(Upgrade.RIVET_GUN, null, List.of(Trade.MECHANIC), Talent.FAR_SHOT, Talent.RICOCHET, Talent.OVERPLATE, Talent.GOLEMS, Talent.TEACHER, Talent.WATCHFUL, Talent.PIN_DOWN),
    RESCUE_HOOK(Upgrade.RESCUE_HOOK, null, List.of(Trade.MECHANIC, Trade.FIREFIGHTER), Talent.WINCH, Talent.BANDAGES, Talent.ON_CALL, Talent.WET_BLANKET, Talent.WATCHFUL, Talent.TEACHER, Talent.SAFETY_NET),
    PUMP_HOSE(Upgrade.PUMP_HOSE, null, List.of(Trade.FIREFIGHTER), Talent.LONG_HOSE, Talent.DRENCH, Talent.SHOWER, Talent.WATER_JET, Talent.TEACHER, Talent.HELPING_HAND, Talent.FIRE_WATCH),
    NUGGET_JAR(Upgrade.NUGGET_JAR, null, List.of(Trade.SWEEPER), Talent.DRAWS_IN, Talent.NEAT_BLOCKS, Talent.FOR_YOU, Talent.MENDS_TOOLS, Talent.HELPING_HAND, Talent.TEACHER, Talent.BOTTLES),
    FOLDING_BOX(Upgrade.FOLDING_BOX, null, List.of(Trade.SWEEPER), Talent.TWO_PARCELS, Talent.EXPRESS, Talent.ADDRESS_BOOK, Talent.LOST_AND_FOUND, Talent.TEACHER, Talent.HELPING_HAND, Talent.SAFE_KEEPING),
    TORCH_QUIVER(Upgrade.TORCH_QUIVER, null, List.of(Trade.LAMPLIGHTER), Talent.DEEP_CAVES, Talent.FLARE, Talent.PROSPECTOR, Talent.LAVA_LID, Talent.SPEAKS_UP, Talent.HELPING_HAND, Talent.OWN_TORCHES),
    LANTERN_HOOK(Upgrade.LANTERN_HOOK, null, List.of(Trade.LAMPLIGHTER), Talent.LONG_CHAIN, Talent.TALL_POSTS, Talent.CANDLES, Talent.FLOWER_BEDS, Talent.TEACHER, Talent.HELPING_HAND, Talent.SEARCHLIGHT),
    BUNG_BAG(Upgrade.BUNG_BAG, Upgrade.SEALS, List.of(Trade.MOPPER), Talent.WIDE_PLUGS, Talent.BIG_SPONGE, Talent.AIR_LINE, Talent.DOORMAN, Talent.SPEAKS_UP, Talent.TEACHER, Talent.STEAM_DRY),
    CANAL_RAKE(Upgrade.CANAL_RAKE, Upgrade.SEALS, List.of(Trade.MOPPER), Talent.DEEP_RAKE, Talent.ICE_SAW, Talent.DOLPHINS, Talent.MUDLARK, Talent.TEACHER, Talent.HELPING_HAND, Talent.ICE_ROADS),
    PATINA_FLASK(Upgrade.PATINA_FLASK, null, List.of(Trade.POLISHER), Talent.DRIP, Talent.LONG_BRUSH, Talent.MOSS, Talent.PATCHWORK, Talent.TEACHER, Talent.SPEAKS_UP, Talent.ONE_STROKE),
    MASONS_TROWEL(Upgrade.MASONS_TROWEL, null, List.of(Trade.POLISHER), Talent.SCRAPINGS, Talent.LONG_BRUSH, Talent.FILLS_GAPS, Talent.MENDS_ANVILS, Talent.TEACHER, Talent.HELPING_HAND, Talent.ONE_STROKE),
    POCKET_ANVIL(Upgrade.POCKET_ANVIL, null, List.of(Trade.QUARTERMASTER), Talent.QUICK_HAMMER, Talent.DENTS, Talent.YOUR_GEAR, Talent.NUGGETS, Talent.HELPING_HAND, Talent.TEACHER, Talent.NEW_FOR_OLD),
    SCRAP_HAMMER(Upgrade.SCRAP_HAMMER, null, List.of(Trade.QUARTERMASTER), Talent.EVERY_SCREW, Talent.HANDLES, Talent.SAVES_BOOKS, Talent.CREW_FIRST, Talent.TEACHER, Talent.SPEAKS_UP, Talent.TWO_INTO_ONE),
    // deliver and serve
    CATCHERS_MITT(Upgrade.CATCHERS_MITT, null, List.of(Trade.HAULER, Trade.POSTIE, Trade.DECKHAND), Talent.SPRING_STEP, Talent.HIGH_BALL, Talent.FAR_THROW, Talent.IN_STRIDE, Talent.TEACHER, Talent.GOOD_RHYTHM, Talent.FIELD_CATCH),
    SORTING_SATCHEL(Upgrade.SORTING_SATCHEL, null, List.of(Trade.HAULER, Trade.POSTIE, Trade.DECKHAND, Trade.STEWARD, Trade.MERCHANT), Talent.DEEP_POCKETS, Talent.LIGHT_WAY_BACK, Talent.TWO_STOPS, Talent.SHORT_WAY, Talent.TEACHER, Talent.TIDY, Talent.PUTS_RIGHT),
    HOSE_REEL(Upgrade.HOSE_REEL, Upgrade.TANK, List.of(Trade.HAULER, Trade.RUNNER, Trade.DECKHAND, Trade.HERDER, Trade.STOKER), Talent.STRONG_PUMP, Talent.LIGHT_WAY_BACK, Talent.BIG_TANK, Talent.WIDE_NOZZLE, Talent.TEACHER, Talent.FIRE_BUCKET, Talent.HOSE),
    PARCEL_TWINE(Upgrade.PARCEL_TWINE, null, List.of(Trade.POSTIE), Talent.QUICK_KNOT, Talent.EXPRESS, Talent.TWO_PARCELS, Talent.ADDRESS_BOOK, Talent.TEACHER, Talent.TIDY, Talent.UNPACKS),
    MAIL_GLIDER(Upgrade.MAIL_GLIDER, null, List.of(Trade.POSTIE), Talent.TAILWIND, Talent.EXPRESS, Talent.MAIL_DROP, Talent.CLEAR_VIEW, Talent.TEACHER, Talent.AIR_RESCUE, Talent.LONG_FLIGHT),
    TOOL_ROLL(Upgrade.TOOL_ROLL, null, List.of(Trade.PORTER), Talent.DEEP_POCKETS, Talent.WHETSTONE, Talent.BOTH_HANDS, Talent.JUST_IN_TIME, Talent.FIELD_REPAIRS, Talent.HELPING_HAND, Talent.FIRST_AID),
    TRAIL_COMPASS(Upgrade.TRAIL_COMPASS, null, List.of(Trade.PORTER), Talent.GOOD_PACE, Talent.SAFETY_LINE, Talent.TORCH_BEARER, Talent.OLD_CAMPS, Talent.WATCHFUL, Talent.HELPING_HAND, Talent.GLOWING_TRAIL),
    CAMP_STOVE(Upgrade.CAMP_STOVE, Upgrade.KIT, List.of(Trade.PORTER, Trade.COOK), Talent.QUICK_FLAME, Talent.WELL_SEASONED, Talent.BIG_PAN, Talent.SIMMERING, Talent.PASS_IT_ROUND, Talent.HELPING_HAND, Talent.WARM_STOVE),
    GUIDES_FLAG(Upgrade.GUIDES_FLAG, null, List.of(Trade.RUNNER), Talent.GOOD_PACE, Talent.TEA_BREAK, Talent.PATIENT, Talent.STORYTELLER, Talent.WATCHFUL, Talent.TEACHER, Talent.TOUR_GROUP),
    PICNIC_BASKET(Upgrade.PICNIC_BASKET, null, List.of(Trade.STEWARD), Talent.HOT_SERVICE, Talent.WELL_SEASONED, Talent.ROOM_SERVICE, Talent.SECOND_PLATE, Talent.TEACHER, Talent.HELPING_HAND, Talent.FAVOURITES),
    BRASS_SCALES(Upgrade.BRASS_SCALES, null, List.of(Trade.MERCHANT), Talent.KNOWS_EVERYONE, Talent.REGULAR, Talent.BARGAIN_HUNTER, Talent.WANDERERS, Talent.TEACHER, Talent.ALARM, Talent.TWO_PRICES),
    RECIPE_BOX(Upgrade.RECIPE_BOX, Upgrade.KIT, List.of(Trade.COOK), Talent.USE_IT_UP, Talent.WELL_SEASONED, Talent.DISH_OF_THE_DAY, Talent.NIGHT_SHIFT, Talent.TEACHER, Talent.TIDY, Talent.FULL_MENU),
    STOCK_SLATE(Upgrade.STOCK_SLATE, null, List.of(Trade.STOCK_KEEPER), Talent.FORECAST, Talent.MORNING_REPORT, Talent.RUSH_ORDER, Talent.SHARP_EYE, Talent.TEACHER, Talent.HELPING_HAND, Talent.HAS_IT_MADE),
    // medics and tide watchers
    DOCTORS_BAG(Upgrade.DOCTORS_BAG, null, List.of(Trade.MEDIC), Talent.ON_THE_DOUBLE, Talent.DEEP_POCKETS, Talent.GAUZE, Talent.ANTIDOTE, Talent.HELPING_HAND, Talent.WATCHFUL, Talent.SMELLING_SALTS),
    HOT_WATER_BOTTLE(Upgrade.HOT_WATER_BOTTLE, null, List.of(Trade.MEDIC), Talent.HOT_COCOA, Talent.WARM_GEARS, Talent.WARM_ROOM, Talent.DEEP_REST, Talent.TEACHER, Talent.HELPING_HAND, Talent.GOLDEN_GLOW),
    FLASK_SLING(Upgrade.FLASK_SLING, null, List.of(Trade.MEDIC), Talent.BITTER_PILL, Talent.SWEET_AFTERTASTE, Talent.STRONG_ARM, Talent.HALF_FLASKS, Talent.TEACHER, Talent.WATCHFUL, Talent.BATTLE_BREW),
    DIVING_BELL(Upgrade.DIVING_BELL, Upgrade.SEALS, List.of(Trade.TIDE_WATCHER), Talent.BUBBLE_CURTAIN, Talent.GOOD_FINS, Talent.BIG_BELL, Talent.SPARE_AIR, Talent.TEACHER, Talent.WATCHFUL, Talent.CLEAR_WATER),
    LIFE_RING(Upgrade.LIFE_RING, Upgrade.SEALS, List.of(Trade.TIDE_WATCHER, Trade.DECKHAND), Talent.SOFT_LANDING, Talent.FISH_IT_OUT, Talent.LONG_LINE, Talent.WARM_TOWEL, Talent.TEACHER, Talent.HELPING_HAND, Talent.EVERY_SOUL),
    // transport
    TICKET_PUNCH(Upgrade.TICKET_PUNCH, null, List.of(Trade.ROWER, Trade.DRIVER, Trade.CAPTAIN), Talent.SOFT_SEATS, Talent.HOP_OFF, Talent.NON_STOP, Talent.LAST_CALL, Talent.TEACHER, Talent.WATCHFUL, Talent.CATCH_A_RIDE),
    LOADING_LIST(Upgrade.LOADING_LIST, null, List.of(Trade.ROWER, Trade.DRIVER), Talent.FAIR_SHARES, Talent.TWO_AT_A_TIME, Talent.FULL_ARMS, Talent.RINGS_IN, Talent.TEACHER, Talent.HELPING_HAND, Talent.LONG_TOSS),
    PLOW(Upgrade.PLOW, null, List.of(Trade.ROWER, Trade.DRIVER), Talent.BULL_BAR, Talent.ROAD_SWEEPER, Talent.WIDE_BLADE, Talent.CLEAR_WAY, Talent.TEACHER, Talent.WATCHFUL, Talent.ARMORED),
    STORM_BOOTS(Upgrade.STORM_BOOTS, Upgrade.SOLES, List.of(Trade.CAPTAIN, Trade.DECKHAND, Trade.ENGINEER), Talent.SEA_LEGS, Talent.BIRD_SCARER, Talent.SHANTY, Talent.REPEL_BOARDERS, Talent.TEACHER, Talent.HELPING_HAND, Talent.HOLD_FAST),
    RAILWAY_WATCH(Upgrade.RAILWAY_WATCH, null, List.of(Trade.CONDUCTOR), Talent.SOFT_SEATS, Talent.HOP_OFF, Talent.CALLS_OUT, Talent.REPEL_BOARDERS, Talent.TEACHER, Talent.WATCHFUL, Talent.TURNING_WHEELS),
    STARTING_HANDLE(Upgrade.STARTING_HANDLE, null, List.of(Trade.YARDMASTER), Talent.FIRST_CLASS, Talent.CALLS_OUT, Talent.TUNE_UP, Talent.RINGS_IN, Talent.TEACHER, Talent.HELPING_HAND, Talent.GREEN_FLAG),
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

    /** Whether it can ever learn that. */
    public boolean teaches(Talent what) { return List.of(talents).contains(what); }

    /** Whether one with this training has that talent. */
    public boolean has(Training t, Talent what) {
        int rank = t.rank();
        for (int r = 2; r <= Math.min(rank, Training.RANKS - 1); r++) if (t.pick(r) > 0 && talent(r, t.pick(r)) == what) return true;
        return rank == Training.RANKS && talents[6] == what;
    }
}
