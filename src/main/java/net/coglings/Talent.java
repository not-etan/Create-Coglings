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
    TOUGH(() -> Items.IRON_CHESTPLATE), BRISK(() -> Items.FEATHER), THRIFTY(() -> AllItems.PRECISION_MECHANISM.get()), TINKERER(() -> AllItems.ANDESITE_ALLOY.get()), DEEP_POCKETS(() -> Items.BUNDLE), FIREPROOF(() -> Items.MAGMA_CREAM),
    // for its crew
    TEACHER(() -> Items.WRITABLE_BOOK), RESCUE(() -> Items.BELL), WATCHFUL(() -> Items.GLOWSTONE_DUST), HELPING_HAND(() -> AllBlocks.HAND_CRANK.get()), TIDY(() -> Items.HOPPER), ALARM(() -> AllBlocks.STEAM_WHISTLE.get()), SPEAKS_UP(() -> Items.PAPER),
    // guards
    SPIKED_RIM(() -> Items.CACTUS), WIDE_RIM(() -> Items.SHIELD), SHIELD_SLAM(() -> Items.ANVIL),
    LONG_RUN(() -> Items.RAIL), SECOND_WIND(() -> AllItems.PROPELLER.get()), STRIKE(() -> Items.SLIME_BALL),
    LONG_FINS(() -> Items.IRON_SWORD), STEADY_TOP(() -> AllBlocks.FLYWHEEL.get()), ARROW_BOUNCER(() -> Items.ARROW),
    // spudslingers
    LONG_SCOPE(() -> Items.SPYGLASS), SPUD_SAVER(() -> Items.POTATO), SKEWER(() -> Items.BLAZE_ROD),
    FULL_LOAD(() -> Items.BAKED_POTATO), BLAST_BACK(() -> Items.GUNPOWDER),
    THICK_GLUE(() -> Items.HONEY_BOTTLE), EASY_TARGET(() -> Items.TARGET), SPLASH(() -> Items.SLIME_BLOCK),
    // farm, build and dig
    // upkeep and machines
    FILTER_COPY(() -> AllItems.FILTER.get()), LAST_TOUCH(() -> Items.LEVER), ALL_AT_ONCE(() -> AllBlocks.ROTATION_SPEED_CONTROLLER.get()),
    FIRST_TO_LAST(() -> Items.COMPARATOR), GOOD_MEMORY(() -> Items.REDSTONE_TORCH), LONG_ARM(() -> AllItems.EXTENDO_GRIP.get()),
    FORESIGHT(() -> AllItems.GOGGLES.get()), QUICK_BACK(() -> Items.CLOCK), JUST_ENOUGH(() -> AllBlocks.STRESSOMETER.get()),
    LAST_DROP(() -> Items.HONEY_BOTTLE), QUICK_SIP(() -> Items.GLASS_BOTTLE), HAND_OVER(() -> AllBlocks.HAND_CRANK.get()), HEAVY_WHEEL(() -> Items.IRON_BLOCK), LONG_SWING(() -> AllBlocks.FLYWHEEL.get()),
    BIG_BATCH(() -> Items.RAW_IRON_BLOCK), HOT_HANDS(() -> Items.IRON_INGOT), CHARCOAL(() -> Items.CHARCOAL), LEFTOVERS(() -> Items.STICK), GOOD_AIM(() -> Items.COAL), STEAM_SENSE(() -> AllBlocks.STEAM_ENGINE.get()),
    ON_THE_DOT(() -> Items.TARGET), KEEPS_SOME(() -> Items.BARREL), PACKS_BLOCKS(() -> Items.COAL_BLOCK), THINKS_AHEAD(() -> Items.BOOKSHELF), HAND_DELIVERY(() -> AllBlocks.CARDBOARD_BLOCK.get()),
    // deliver and serve
    // transport
    ;

    private final Supplier<ItemLike> icon;

    Talent(Supplier<ItemLike> icon) { this.icon = icon; }

    public String id() { return name().toLowerCase(Locale.ROOT); }
    public MutableComponent title() { return Component.translatable("create_coglings.talent." + id()); }
    public MutableComponent text() { return Component.translatable("create_coglings.talent." + id() + ".text"); }
    public ItemStack icon() { return new ItemStack(icon.get()); }
}
