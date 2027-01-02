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
    // deliver and serve
    // medics
    ONE_DASH(Talent.ON_THE_DOUBLE, Talent.GAUZE),
    COZY_CHAIR(Talent.HOT_COCOA, Talent.DEEP_REST), WARM_WORKSHOP(Talent.WARM_GEARS, Talent.WARM_ROOM), BEHIND_THE_LINES(Talent.WARM_GEARS, Specialty.BULWARK),
    DOUBLE_DOSE(Talent.BITTER_PILL, Talent.HALF_FLASKS),
    // tide watchers and deckhands
    SEA_ROOM(Talent.BUBBLE_CURTAIN, Talent.BIG_BELL), FAR_DIVE(Talent.GOOD_FINS, Talent.SPARE_AIR),
    LONG_ARM(Talent.SOFT_LANDING, Talent.LONG_LINE), DRY_AGAIN(Talent.FISH_IT_OUT, Talent.WARM_TOWEL),
    // transport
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
