package net.coglings;

import java.util.List;
import java.util.stream.Stream;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;

/**
 * Two things that go well together, each a {@link Talent}, a {@link Specialty} or an {@link Upgrade}. It changes nothing: what they do together follows from what each of them does.
 * This is only for the line that tells players about it, which lights up once both are there. At most two for each specialty.
 */
public enum Combo {
    // guards
    PAID_BACK(Talent.COUNTERBLOW, Talent.WIDE_RIM),
    THROUGH_THE_HAIL(Talent.HARD_HEAD, Talent.LONG_RUN), HIT_AND_RUN(Talent.LIGHT_FEET, Talent.SECOND_WIND),
    FREE_SPIN(Talent.FREE_WHEEL, Talent.LONG_FINS), HELD_IN_REACH(Specialty.WHIRLIGIG, Specialty.GLUE_POT),
    // spudslingers
    FROM_AFAR(Talent.OPENING_SHOT, Talent.LONG_SCOPE), OWN_LIGHT(Talent.CLEAR_SHOT, Talent.WATCHFUL), EASY_PREY(Talent.CLEAR_SHOT, Specialty.GLUE_POT), SEEING_STARS(Talent.CLEAR_SHOT, Specialty.RAM_PLATE),
    ROLLING_FIRE(Talent.QUICK_HANDS, Talent.FULL_LOAD),
    FALLEN_FROM_THE_SKY(Talent.GROUNDED, Specialty.WHIRLIGIG), SOFT_TARGET(Talent.EASY_TARGET, Specialty.BULWARK),
    // farm, build and dig
    ROW_BY_ROW(Talent.STRAIGHT_ROWS, Talent.WELL_WATERED), SAME_FIELD(Specialty.SEED_DRILL, Specialty.COMPOST_DRUM), THREE_MORE(Talent.WELL_FED, Talent.GREEN_THUMB),
    BIG_HANDS(Talent.HANDFUL, Talent.BUMPER_BASKET),
    FULL_BARN(Talent.MANY_SPOUTS, Talent.TWINS), GROWING_HERD(Specialty.FEEDING_BOTTLE, Specialty.HAND_BELL), QUIET_NIGHT(Talent.LULLABY, Talent.EVENING_BELL),
    NO_FEED(Talent.SWEET_TALK, Talent.DOUBLE_LOOP), GOOD_BAIT(Talent.CHUM, Talent.SET_NET), SHARED_BAIT(Talent.CHUM, Specialty.SALVAGE_HOOK), RIGHT_PLACE(Talent.GETTING_WARMER, Talent.SAME_SPOT),
    SPARE_SAPLINGS(Talent.SHAKE_DOWN, Talent.NURSERY), HEAVY_HAUL(Talent.EASY_LOAD, Talent.WHOLE_GROVE),
    ONE_LIFT(Talent.HOIST, Talent.THREE_HOOKS), LONG_CHAIN(Talent.CRANE_CREW, Specialty.WRECKING_BALL), RICH_SOIL(Talent.SIFTER, Talent.WIDE_SCOOP),
    TO_THE_END(Talent.FULL_VEIN, Talent.TUNNELS), DEEP_LUCK(Talent.DEEP_NEEDLE, Talent.LUCKY_STRIKE), STEAM_HOSE(Talent.AIR_HOSE, Talent.FULL_STEAM),
    LAMPS_FIRST(Talent.STRIP_DOWN, Specialty.WRECKING_BALL), OLD_STAIRS(Talent.SECOND_CUT, Specialty.PRY_BAR),
    // upkeep and machines
    WOUND_IN_PASSING(Talent.LONG_KEY, Talent.GOOD_START), BACK_TO_WORK(Talent.QUICK_KEY, Talent.ON_CALL), TWO_PLATES(Talent.RICOCHET, Talent.OVERPLATE),
    NAILED_DOWN(Talent.PIN_DOWN, Specialty.LONG_BARREL), SAFE_AND_SOUND(Talent.BANDAGES, Talent.WET_BLANKET), LONG_WAY_DOWN(Talent.WINCH, Talent.ON_CALL),
    SOAKED_THROUGH(Talent.DRENCH, Talent.FIRE_WATCH), COLD_SHOWER(Talent.LONG_HOSE, Talent.SHOWER), EVERY_LAST_POINT(Talent.DRAWS_IN, Talent.FOR_YOU),
    LOST_AND_SAFE(Talent.LOST_AND_FOUND, Talent.SAFE_KEEPING), DEEP_TREASURE(Talent.DEEP_CAVES, Talent.PROSPECTOR), PARK_LANE(Talent.TALL_POSTS, Talent.FLOWER_BEDS), UNDER_THE_LAMP(Talent.SEARCHLIGHT, Specialty.LONG_BARREL),
    FRONT_DOOR(Talent.WIDE_PLUGS, Talent.DOORMAN), DEEP_FINDS(Talent.DEEP_RAKE, Talent.MUDLARK), SMOOTH_ROAD(Talent.ICE_SAW, Talent.ICE_ROADS),
    OLD_ROOF(Talent.PATCHWORK, Talent.ONE_STROKE), CLIMBING_VINES(Talent.MOSS, Specialty.MASONS_TROWEL), WHOLE_WALL(Talent.LONG_BRUSH, Talent.FILLS_GAPS),
    QUICK_FITTING(Talent.QUICK_HAMMER, Talent.YOUR_GEAR), FROM_THE_SCRAP_HEAP(Talent.NUGGETS, Specialty.SCRAP_HAMMER), NOTHING_LOST(Talent.EVERY_SCREW, Talent.SAVES_BOOKS),
    CHANGED_FROM_HERE(Talent.LONG_REACH, Talent.LAST_TOUCH), BOTH_SIDES(Talent.FILTER_COPY, Talent.MIRROR), ONE_BUTTON(Talent.GOOD_MEMORY, Talent.STEP_BY_STEP),
    NO_PAUSE(Talent.SOFT_CHANGE, Talent.STEP_BY_STEP), ALL_ITS_MIGHT(Talent.FORESIGHT, Talent.EMERGENCY), SHORT_STOPS(Talent.QUICK_SIP, Talent.FRESH_START),
    BACK_IN_TIME(Talent.QUICK_SIP, Talent.LONG_SWING), FULL_SWING(Talent.HEAVY_WHEEL, Talent.TWO_CRANKS), GLOWING_COALS(Talent.HOT_HANDS, Talent.SPARKS),
    ASH_HEAP(Talent.ODDS_AND_ENDS, Talent.ASHES), JUST_THE_HEAT(Talent.HOT_SPOT, Talent.STEAM_SENSE), FULL_CUPBOARD(Talent.NIGHT_SHIFT, Talent.PACKS_BLOCKS),
    NEVER_OUT(Talent.ON_THE_DOT, Talent.BEST_SELLERS), THE_USUAL(Talent.PATTERN_BOOK, Talent.HAND_DELIVERY), WELL_EQUIPPED(Talent.THINKS_AHEAD, Talent.SPARE_TOOL),
    // deliver and serve
    SPRUNG_FLOOR(Talent.IN_STRIDE, Talent.SPRING_STEP), HARVEST_IN_THE_AIR(Talent.FIELD_CATCH, Specialty.WICKER_BASKET),
    FULL_ROUND(Talent.TWO_STOPS, Talent.DEEP_POCKETS), TIDY_STORE(Talent.PUTS_RIGHT, Talent.SHORT_WAY),
    WHOLE_ROW(Talent.WIDE_NOZZLE, Talent.STRONG_PUMP), OVER_THE_DITCH(Talent.HOSE, Talent.BIG_TANK),
    EMPTY_OUTBOX(Talent.TWO_PARCELS, Talent.QUICK_KNOT), ONE_FOR_ALL(Talent.UNPACKS, Talent.ADDRESS_BOOK),
    AIR_LINE(Talent.MAIL_DROP, Talent.TAILWIND), FAR_RESCUE(Talent.LONG_FLIGHT, Talent.AIR_RESCUE),
    GOOD_AS_NEW(Talent.JUST_IN_TIME, Talent.WHETSTONE), READY_FOR_ANYTHING(Talent.FIRST_AID, Talent.DEEP_POCKETS),
    HOME_BY_DUSK(Talent.OLD_CAMPS, Talent.GOOD_PACE), INTO_THE_DARK(Talent.TORCH_BEARER, Talent.SAFETY_LINE),
    GOOD_COOKING(Talent.PASS_IT_ROUND, Talent.WELL_SEASONED), ALWAYS_HOT(Talent.SIMMERING, Talent.QUICK_FLAME),
    ALL_ABOARD(Talent.TOUR_GROUP, Talent.GOOD_PACE), PROPER_TOUR(Talent.STORYTELLER, Talent.TEA_BREAK),
    WARM_WELCOME(Talent.ROOM_SERVICE, Talent.HOT_SERVICE), FROM_THE_LARDER(Talent.FAVOURITES, Specialty.RECIPE_BOX),
    WHOLE_MARKET(Talent.BARGAIN_HUNTER, Talent.KNOWS_EVERYONE), BOOK_CLUB(Talent.TWO_PRICES, Talent.REGULAR),
    CHEFS_CHOICE(Talent.DISH_OF_THE_DAY, Talent.WELL_SEASONED), NO_SURPRISES(Talent.RUSH_ORDER, Talent.FORECAST),
    CALLS_THE_WORKSHOP(Talent.HAS_IT_MADE, Specialty.TALLY_BOARD),
    // medics
    ONE_DASH(Talent.ON_THE_DOUBLE, Talent.GAUZE),
    COZY_CHAIR(Talent.HOT_COCOA, Talent.DEEP_REST), WARM_WORKSHOP(Talent.WARM_GEARS, Talent.WARM_ROOM), BEHIND_THE_LINES(Talent.WARM_GEARS, Specialty.BULWARK),
    DOUBLE_DOSE(Talent.BITTER_PILL, Talent.HALF_FLASKS),
    // tide watchers and deckhands
    SEA_ROOM(Talent.BUBBLE_CURTAIN, Talent.BIG_BELL), FAR_DIVE(Talent.GOOD_FINS, Talent.SPARE_AIR),
    LONG_ARM(Talent.SOFT_LANDING, Talent.LONG_LINE), DRY_AGAIN(Talent.FISH_IT_OUT, Talent.WARM_TOWEL),
    // transport
    CHANGE_HERE(Talent.HOP_OFF, Talent.LAST_CALL), WELL_RESTED(Talent.SOFT_SEATS, Specialty.HOT_WATER_BOTTLE),
    BIG_LOADS(Talent.TWO_AT_A_TIME, Talent.FULL_ARMS), ALL_ALONG_THE_ROAD(Talent.FAIR_SHARES, Talent.LONG_TOSS),
    DRIVE_BY(Talent.BULL_BAR, Talent.CLEAR_SHOT), WHOLE_ROAD(Talent.ROAD_SWEEPER, Talent.CLEAR_WAY),
    ANY_WEATHER(Talent.SHANTY, Talent.HOLD_FAST), OVER_THE_SIDE(Talent.REPEL_BOARDERS, Specialty.LIFE_RING),
    OFF_AND_AWAY(Talent.HOP_OFF, Talent.TURNING_WHEELS),
    PIT_STOP(Specialty.STARTING_HANDLE, Specialty.LOADING_LIST), HANDS_ON_DECK(Talent.RINGS_IN, Specialty.CATCHERS_MITT),
    ;

    private final Object a, b;

    Combo(Object a, Object b) {
        this.a = a;
        this.b = b;
    }

    public static List<Combo> of(Object x) { return Stream.of(values()).filter(c -> c.a == x || c.b == x).toList(); }

    /** What it takes besides this one. */
    public Object other(Object x) { return a == x ? b : a; }

    public MutableComponent text() { return Component.translatable("create_coglings.combo." + name().toLowerCase(java.util.Locale.ROOT)); }

    /** What a partner is called: a specialty goes by the name of the worker, because that is somebody else of the crew. */
    public static Component name(Object x) {
        return x instanceof Talent t ? t.title() : x instanceof Specialty s ? s.calling(s.trades.get(0)) : ((Upgrade) x).item().getDescription();
    }
}
