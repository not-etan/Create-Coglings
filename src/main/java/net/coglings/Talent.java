package net.coglings;

import com.simibubi.create.AllBlocks;
import com.simibubi.create.AllItems;
import java.util.Locale;
import java.util.function.Supplier;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ItemLike;

/**
 * What a specialist learns as it moves up. Those on rank II are for itself, on rank III for its specialty, on rank IV for its crew; on rank V comes the masterstroke of its specialty.
 * Cards and items don't know these names: they save which side of each rank was picked, so an entry can be renamed, but the order within a {@link Specialty} has to stay.
 */
public enum Talent {
    // for itself
    TINKERER(() -> AllItems.ANDESITE_ALLOY.get()), DEEP_POCKETS(() -> Items.BUNDLE),
    // for its crew
    TEACHER(() -> Items.WRITABLE_BOOK), RESCUE(() -> Items.BELL), WATCHFUL(() -> Items.GLOWSTONE_DUST), HELPING_HAND(() -> AllBlocks.HAND_CRANK.get()), TIDY(() -> Items.HOPPER), ALARM(() -> AllBlocks.STEAM_WHISTLE.get()), SPEAKS_UP(() -> Items.PAPER),
    // guards
    COUNTERBLOW(() -> AllItems.CRAFTER_SLOT_COVER.get()), SPIKED_RIM(() -> Items.CACTUS), WIDE_RIM(() -> Items.SHIELD), SHIELD_SLAM(() -> Items.ANVIL),
    HARD_HEAD(() -> Items.IRON_HELMET), LIGHT_FEET(() -> Items.FEATHER), LONG_RUN(() -> Items.RAIL), SECOND_WIND(() -> AllItems.PROPELLER.get()), STRIKE(() -> Items.SLIME_BALL),
    FREE_WHEEL(() -> AllBlocks.FLYWHEEL.get()), HARD_TO_HIT(() -> Items.IRON_CHESTPLATE), LONG_FINS(() -> Items.IRON_SWORD), ONE_MORE_TURN(() -> AllItems.WHISK.get()), ARROW_BOUNCER(() -> Items.ARROW),
    // spudslingers
    OPENING_SHOT(() -> Items.FIREWORK_ROCKET), CLEAR_SHOT(() -> Items.SPECTRAL_ARROW), LONG_SCOPE(() -> Items.SPYGLASS), SPUD_SAVER(() -> Items.POTATO), SKEWER(() -> Items.BLAZE_ROD),
    POINT_BLANK(() -> Items.FIRE_CHARGE), QUICK_HANDS(() -> AllBlocks.MECHANICAL_ARM.get()), FULL_LOAD(() -> Items.BAKED_POTATO), BLAST_BACK(() -> Items.GUNPOWDER),
    GUMMED_UP(() -> Items.CREEPER_HEAD), GROUNDED(() -> Items.PHANTOM_MEMBRANE), THICK_GLUE(() -> Items.HONEY_BOTTLE), EASY_TARGET(() -> Items.TARGET), SPLASH(() -> Items.SLIME_BLOCK),
    // farm, build and dig
    SPROUTED(() -> Items.WHEAT_SEEDS), STRAIGHT_ROWS(() -> Items.BEETROOT_SEEDS), WELL_WATERED(() -> Items.WATER_BUCKET), SEED_BAG(() -> Items.MELON_SEEDS), WIDE_DRILL(() -> AllBlocks.MECHANICAL_PLOUGH.get()),
    WARM_HEAP(() -> Items.CAMPFIRE), LEFTOVERS(() -> Items.COMPOSTER), WELL_FED(() -> Items.GOLDEN_CARROT), BONE_BAG(() -> Items.BONE), GREEN_THUMB(() -> Items.BONE_MEAL),
    SPREADER(() -> Items.RED_MUSHROOM), HANDFUL(() -> Items.SWEET_BERRIES), LUCKY_FIND(() -> Items.CORNFLOWER), BUMPER_BASKET(() -> Items.PUMPKIN),
    WELL_RAISED(() -> Items.MILK_BUCKET), MANY_SPOUTS(() -> Items.GLASS_BOTTLE), SECOND_HELPING(() -> Items.WHEAT), HOMEBODY(() -> Items.OAK_FENCE_GATE), TWINS(() -> Items.EGG),
    KIND_BELL(() -> Items.GLISTERING_MELON_SLICE), WARNING_BELL(() -> Items.SPECTRAL_ARROW), DINNER_BELL(() -> Items.HAY_BLOCK), LULLABY(() -> Items.NOTE_BLOCK), EVENING_BELL(() -> Items.CLOCK),
    SWEET_TALK(() -> Items.POPPY), ONE_OF_EACH(() -> Items.ORANGE_WOOL), TWO_BY_TWO(() -> Items.OAK_BOAT), LONG_ROPE(() -> Items.LEAD), DOUBLE_LOOP(() -> Items.NAME_TAG),
    CHUM(() -> Items.BREAD), ICE_HOLE(() -> Items.ICE), FINE_MESH(() -> Items.STRING), SET_NET(() -> Items.LILY_PAD), FULL_NET(() -> Items.COD),
    TAKE_APART(() -> Items.LEATHER_BOOTS), GETTING_WARMER(() -> Items.BLAZE_POWDER), MAGNET(() -> Items.IRON_NUGGET), SAME_SPOT(() -> Items.NAUTILUS_SHELL), SUNKEN_CHEST(() -> Items.CHEST),
    SHAKE_DOWN(() -> Items.APPLE), EASY_LOAD(() -> Items.CHAIN), NURSERY(() -> Items.OAK_SAPLING), WHOLE_GROVE(() -> Items.IRON_AXE), TIMBER(() -> AllBlocks.MECHANICAL_SAW.get()),
    HOIST(() -> AllBlocks.ROPE_PULLEY.get()), IN_THE_SWING(() -> AllBlocks.FLYWHEEL.get()), LONG_JIB(() -> AllBlocks.PISTON_EXTENSION_POLE.get()), CRANE_CREW(() -> Items.LEAD), THREE_HOOKS(() -> Items.TRIPWIRE_HOOK),
    FILL_IN(() -> Items.DIRT), SIFTER(() -> Items.FLINT), PIT_LAMPS(() -> Items.TORCH), PAY_DIRT(() -> Items.IRON_ORE), WIDE_SCOOP(() -> Items.IRON_SHOVEL),
    DEEP_NEEDLE(() -> Items.DEEPSLATE), FULL_VEIN(() -> Items.RAW_COPPER), LUCKY_STRIKE(() -> Items.EMERALD), TUNNELS(() -> Items.RAIL),
    HARD_BIT(() -> Items.OBSIDIAN), GRAVEL(() -> Items.GRAVEL), AIR_HOSE(() -> AllBlocks.FLUID_PIPE.get()), FULL_STEAM(() -> AllBlocks.STEAM_ENGINE.get()),
    CLEAN_BREAK(() -> Items.WHITE_WOOL), STAND_BACK(() -> Items.SHIELD), BIG_SWING(() -> Items.ANVIL),
    STRIP_DOWN(() -> Items.LANTERN), BEHIND_THE_WALL(() -> Items.BRICK), WHOLE_WALL(() -> Items.BRICK_WALL),
    CARPENTER(() -> Items.OAK_STAIRS), WEATHERED(() -> Items.MOSSY_STONE_BRICKS), SECOND_CUT(() -> Items.STONE_BRICK_SLAB), TWO_HANDS(() -> Items.STONE_BRICKS),
    // upkeep and machines
    FILTER_COPY(() -> AllItems.FILTER.get()), LONG_REACH(() -> Items.FISHING_ROD), MIRROR(() -> Items.GLASS_PANE), LAST_TOUCH(() -> Items.LEVER), ALL_AT_ONCE(() -> AllBlocks.ROTATION_SPEED_CONTROLLER.get()),
    FIRST_TO_LAST(() -> Items.COMPARATOR), GOOD_MEMORY(() -> Items.REDSTONE_TORCH), SOFT_CHANGE(() -> AllBlocks.CLUTCH.get()), STEP_BY_STEP(() -> Items.REPEATER), LONG_ARM(() -> AllItems.EXTENDO_GRIP.get()),
    FORESIGHT(() -> AllItems.GOGGLES.get()), QUICK_BACK(() -> Items.CLOCK), FAIR_TURNS(() -> AllBlocks.GEARSHIFT.get()), EMERGENCY(() -> Items.REDSTONE_LAMP), JUST_ENOUGH(() -> AllBlocks.STRESSOMETER.get()),
    LAST_DROP(() -> Items.HONEY_BOTTLE), QUICK_SIP(() -> Items.GLASS_BOTTLE), RUN_UP(() -> Items.RABBIT_FOOT), FRESH_START(() -> Items.SUGAR), HAND_OVER(() -> AllItems.BELT_CONNECTOR.get()), HEAVY_WHEEL(() -> Items.IRON_BLOCK), PEAK_POWER(() -> Items.PISTON), TWO_CRANKS(() -> AllBlocks.LARGE_COGWHEEL.get()), LONG_SWING(() -> AllBlocks.FLYWHEEL.get()),
    BIG_BATCH(() -> Items.RAW_IRON_BLOCK), HOT_HANDS(() -> Items.IRON_INGOT), SPARKS(() -> Items.EXPERIENCE_BOTTLE), SCRAPS(() -> Items.IRON_NUGGET), CHARCOAL(() -> Items.CHARCOAL), ODDS_AND_ENDS(() -> Items.STICK), GOOD_AIM(() -> Items.COAL), ASHES(() -> Items.BONE_MEAL), HOT_SPOT(() -> AllItems.BLAZE_CAKE.get()), STEAM_SENSE(() -> AllBlocks.STEAM_ENGINE.get()),
    ON_THE_DOT(() -> Items.TARGET), KEEPS_SOME(() -> Items.BARREL), BEST_SELLERS(() -> Items.EMERALD), NIGHT_SHIFT(() -> Items.LANTERN), PACKS_BLOCKS(() -> Items.COAL_BLOCK), THINKS_AHEAD(() -> Items.BOOKSHELF), SPARE_TOOL(() -> Items.IRON_PICKAXE), PATTERN_BOOK(() -> Items.BOOK), HAND_DELIVERY(() -> AllBlocks.CARDBOARD_BLOCK.get()),
    QUICK_KEY(() -> Items.SUGAR), LONG_KEY(() -> Items.TRIPWIRE_HOOK), ON_CALL(() -> Items.BELL), GOOD_START(() -> Items.RABBIT_FOOT), TWO_KEYS(() -> AllBlocks.LARGE_COGWHEEL.get()),
    FAR_SHOT(() -> Items.SPYGLASS), RICOCHET(() -> Items.SLIME_BALL), OVERPLATE(() -> AllItems.IRON_SHEET.get()), GOLEMS(() -> Items.IRON_BLOCK), PIN_DOWN(() -> Items.ARROW),
    WINCH(() -> Items.LEAD), BANDAGES(() -> Items.WHITE_WOOL), WET_BLANKET(() -> Items.BLUE_WOOL), SAFETY_NET(() -> Items.COBWEB),
    LONG_HOSE(() -> AllBlocks.HOSE_PULLEY.get()), DRENCH(() -> Items.WATER_BUCKET), SHOWER(() -> Items.BUCKET), WATER_JET(() -> Items.HEART_OF_THE_SEA), FIRE_WATCH(() -> Items.LAVA_BUCKET),
    DRAWS_IN(() -> Items.IRON_NUGGET), NEAT_BLOCKS(() -> AllBlocks.EXPERIENCE_BLOCK.get()), FOR_YOU(() -> Items.EMERALD), MENDS_TOOLS(() -> Items.IRON_PICKAXE), BOTTLES(() -> Items.EXPERIENCE_BOTTLE),
    LOST_AND_FOUND(() -> Items.NAME_TAG), SAFE_KEEPING(() -> Items.ENDER_CHEST),
    DEEP_CAVES(() -> Items.POINTED_DRIPSTONE), FLARE(() -> Items.BLAZE_POWDER), PROSPECTOR(() -> Items.RAW_GOLD), LAVA_LID(() -> Items.COBBLESTONE), OWN_TORCHES(() -> Items.COAL),
    LONG_CHAIN(() -> Items.CHAIN), TALL_POSTS(() -> Items.OAK_FENCE), CANDLES(() -> Items.CANDLE), FLOWER_BEDS(() -> Items.POPPY), SEARCHLIGHT(() -> Items.SEA_LANTERN),
    WIDE_PLUGS(() -> Items.OAK_PLANKS), BIG_SPONGE(() -> Items.SPONGE), AIR_LINE(() -> AllItems.COPPER_BACKTANK.get()), DOORMAN(() -> Items.OAK_DOOR), STEAM_DRY(() -> Items.BLAZE_ROD),
    DEEP_RAKE(() -> Items.KELP), ICE_SAW(() -> Items.ICE), DOLPHINS(() -> Items.COD), MUDLARK(() -> Items.NAUTILUS_SHELL), ICE_ROADS(() -> Items.PACKED_ICE),
    DRIP(() -> Items.DRIPSTONE_BLOCK), LONG_BRUSH(() -> Items.BRUSH), MOSS(() -> Items.MOSS_BLOCK), PATCHWORK(() -> Items.EXPOSED_COPPER), ONE_STROKE(() -> Items.COPPER_BLOCK),
    SCRAPINGS(() -> Items.VINE), FILLS_GAPS(() -> Items.BRICKS), MENDS_ANVILS(() -> Items.CHIPPED_ANVIL),
    QUICK_HAMMER(() -> Items.SUGAR), DENTS(() -> AllItems.ANDESITE_ALLOY.get()), YOUR_GEAR(() -> Items.DIAMOND_CHESTPLATE), NUGGETS(() -> Items.IRON_NUGGET), NEW_FOR_OLD(() -> Items.SMITHING_TABLE),
    EVERY_SCREW(() -> Items.IRON_INGOT), HANDLES(() -> Items.STICK), SAVES_BOOKS(() -> Items.ENCHANTED_BOOK), CREW_FIRST(() -> Items.CHEST), TWO_INTO_ONE(() -> Items.GRINDSTONE),
    // deliver and serve
    FAR_THROW(() -> Items.SNOWBALL), IN_STRIDE(() -> Items.LEATHER_BOOTS), FIELD_CATCH(() -> Items.HAY_BLOCK), TWO_STOPS(() -> Items.CHEST),
    SHORT_WAY(() -> Items.MAP), PUTS_RIGHT(() -> AllItems.FILTER.get()), BIG_TANK(() -> AllBlocks.FLUID_TANK.get()), WIDE_NOZZLE(() -> AllBlocks.SPOUT.get()),
    FIRE_BUCKET(() -> Items.WATER_BUCKET), HOSE(() -> AllBlocks.HOSE_PULLEY.get()), TWO_PARCELS(() -> AllBlocks.PACKAGER.get()), ADDRESS_BOOK(() -> Items.OAK_SIGN),
    UNPACKS(() -> AllItems.CARDBOARD.get()), MAIL_DROP(() -> Items.BARREL), CLEAR_VIEW(() -> Items.GLASS_PANE), LONG_FLIGHT(() -> Items.PHANTOM_MEMBRANE),
    BOTH_HANDS(() -> Items.TORCH), JUST_IN_TIME(() -> Items.CLOCK), FIELD_REPAIRS(() -> AllItems.WRENCH.get()), FIRST_AID(() -> Items.GOLDEN_APPLE),
    TORCH_BEARER(() -> Items.LANTERN), OLD_CAMPS(() -> Items.CAMPFIRE), GLOWING_TRAIL(() -> Items.END_ROD), BIG_PAN(() -> Items.COOKED_BEEF),
    SIMMERING(() -> Items.MUSHROOM_STEW), PASS_IT_ROUND(() -> Items.BREAD), WARM_STOVE(() -> Items.FURNACE), PATIENT(() -> AllBlocks.CUCKOO_CLOCK.get()),
    STORYTELLER(() -> Items.BOOK), TOUR_GROUP(() -> Items.EMERALD),
    SPRING_STEP(() -> Items.RABBIT_FOOT), HIGH_BALL(() -> Items.OAK_FENCE), GOOD_RHYTHM(() -> Items.NOTE_BLOCK), STRONG_PUMP(() -> AllBlocks.MECHANICAL_PUMP.get()),
    LIGHT_WAY_BACK(() -> Items.BUCKET), QUICK_KNOT(() -> Items.STRING), EXPRESS(() -> Items.FIREWORK_ROCKET), TAILWIND(() -> Items.WIND_CHARGE),
    AIR_RESCUE(() -> Items.ELYTRA), GOOD_PACE(() -> Items.SUGAR), QUICK_FLAME(() -> Items.BLAZE_POWDER), WELL_SEASONED(() -> Items.GLISTERING_MELON_SLICE),
    WHETSTONE(() -> Items.GRINDSTONE), SAFETY_LINE(() -> Items.LEAD), TEA_BREAK(() -> AllItems.BUILDERS_TEA.get()),
    HOT_SERVICE(() -> Items.RABBIT_STEW), ROOM_SERVICE(() -> Items.BELL), SECOND_PLATE(() -> Items.PUMPKIN_PIE), FAVOURITES(() -> Items.CAKE),
    KNOWS_EVERYONE(() -> Items.PLAYER_HEAD), REGULAR(() -> Items.POPPY), BARGAIN_HUNTER(() -> Items.EMERALD), WANDERERS(() -> Items.LEAD), TWO_PRICES(() -> Items.ENCHANTED_BOOK),
    USE_IT_UP(() -> Items.MELON), DISH_OF_THE_DAY(() -> Items.SUSPICIOUS_STEW), FULL_MENU(() -> Items.COOKED_CHICKEN),
    FORECAST(() -> Items.RECOVERY_COMPASS), MORNING_REPORT(() -> Items.PAPER), RUSH_ORDER(() -> Items.MINECART), SHARP_EYE(() -> Items.ENDER_EYE), HAS_IT_MADE(() -> Items.CRAFTING_TABLE),
    // medics
    ON_THE_DOUBLE(() -> Items.GOLDEN_BOOTS), GAUZE(() -> Items.WHITE_WOOL), ANTIDOTE(() -> Items.MILK_BUCKET), SMELLING_SALTS(() -> Items.TOTEM_OF_UNDYING),
    HOT_COCOA(() -> Items.COCOA_BEANS), WARM_GEARS(() -> AllBlocks.COGWHEEL.get()), WARM_ROOM(() -> Items.CAMPFIRE), DEEP_REST(() -> Items.RED_BED), GOLDEN_GLOW(() -> Items.GOLDEN_APPLE),
    BITTER_PILL(() -> Items.ZOMBIE_HEAD), SWEET_AFTERTASTE(() -> Items.SUGAR), STRONG_ARM(() -> Items.BOW), HALF_FLASKS(() -> Items.GLASS_BOTTLE), BATTLE_BREW(() -> Items.BREWING_STAND),
    // tide watchers and deckhands
    BUBBLE_CURTAIN(() -> Items.NAUTILUS_SHELL), GOOD_FINS(() -> Items.TROPICAL_FISH), BIG_BELL(() -> AllBlocks.PECULIAR_BELL.get()), SPARE_AIR(() -> AllItems.COPPER_BACKTANK.get()), CLEAR_WATER(() -> Items.CONDUIT),
    SOFT_LANDING(() -> Items.HAY_BLOCK), FISH_IT_OUT(() -> Items.FISHING_ROD), LONG_LINE(() -> Items.LEAD), WARM_TOWEL(() -> Items.ORANGE_WOOL), EVERY_SOUL(() -> Items.NAME_TAG),
    // transport
    SOFT_SEATS(() -> AllBlocks.SEATS.get(net.minecraft.world.item.DyeColor.RED).get()), HOP_OFF(() -> Items.OAK_TRAPDOOR), NON_STOP(() -> Items.STONE_BUTTON), LAST_CALL(() -> AllBlocks.STEAM_WHISTLE.get()), CATCH_A_RIDE(() -> Items.LEAD),
    FAIR_SHARES(() -> AllItems.ATTRIBUTE_FILTER.get()), TWO_AT_A_TIME(() -> AllItems.BRASS_HAND.get()), FULL_ARMS(() -> Items.BARREL), RINGS_IN(() -> AllBlocks.DESK_BELL.get()), LONG_TOSS(() -> AllBlocks.WEIGHTED_EJECTOR.get()),
    BULL_BAR(() -> Items.IRON_BARS), ROAD_SWEEPER(() -> Items.BRUSH), WIDE_BLADE(() -> AllBlocks.MECHANICAL_PLOUGH.get()), CLEAR_WAY(() -> Items.SNOW), ARMORED(() -> Items.IRON_BLOCK),
    SEA_LEGS(() -> Items.LEATHER_BOOTS), BIRD_SCARER(() -> Items.PHANTOM_MEMBRANE), SHANTY(() -> Items.NOTE_BLOCK), REPEL_BOARDERS(() -> Items.IRON_SWORD), HOLD_FAST(() -> Items.CHAIN),
    CALLS_OUT(() -> AllBlocks.TRACK_STATION.get()), TURNING_WHEELS(() -> AllBlocks.LARGE_COGWHEEL.get()),
    FIRST_CLASS(() -> Items.GOLD_INGOT), TUNE_UP(() -> AllItems.WRENCH.get()), GREEN_FLAG(() -> Items.GREEN_BANNER),
    ;

    private final Supplier<ItemLike> icon;

    Talent(Supplier<ItemLike> icon) { this.icon = icon; }

    public String id() { return name().toLowerCase(Locale.ROOT); }
    public MutableComponent title() { return Component.translatable("create_coglings.talent." + id()); }
    public MutableComponent text() { return Component.translatable("create_coglings.talent." + id() + ".text"); }
    /** What it means in this trade, where that is not the same as everywhere else. */
    public MutableComponent text(net.coglings.card.Trade in) {
        String own = "create_coglings.talent." + id() + "." + in.getSerializedName();
        return net.minecraft.locale.Language.getInstance().has(own) ? Component.translatable(own) : text();
    }
    public ItemStack icon() { return new ItemStack(icon.get()); }
}
