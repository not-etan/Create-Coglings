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
    SEED_BAG(() -> Items.WHEAT_SEEDS), EVEN_HAND(() -> Items.BEETROOT_SEEDS), WIDE_DRILL(() -> AllBlocks.MECHANICAL_PLOUGH.get()),
    FINE_GRIND(() -> AllBlocks.MILLSTONE.get()), LEFTOVERS(() -> Items.COMPOSTER), GREEN_THUMB(() -> Items.BONE_MEAL),
    SPREADER(() -> Items.RED_MUSHROOM), HANDFUL(() -> Items.SWEET_BERRIES), BUMPER_BASKET(() -> Items.PUMPKIN),
    RICH_MILK(() -> Items.MILK_BUCKET), SMALL_SIPS(() -> Items.GLASS_BOTTLE), TWINS(() -> Items.EGG),
    LOUD_BELL(() -> Items.NOTE_BLOCK), KIND_BELL(() -> Items.GOLDEN_CARROT), EVENING_BELL(() -> Items.CLOCK),
    LONG_ROPE(() -> Items.LEAD), ONE_OF_EACH(() -> Items.ORANGE_WOOL), DOUBLE_LOOP(() -> Items.NAME_TAG),
    STRONG_MESH(() -> Items.STRING), ICE_HOLE(() -> Items.ICE), FULL_NET(() -> Items.COD),
    TAKE_APART(() -> Items.LEATHER_BOOTS), MAGNET(() -> Items.NAUTILUS_SHELL), SUNKEN_CHEST(() -> Items.CHEST),
    SHARP_AXE(() -> Items.IRON_AXE), EASY_LOAD(() -> Items.CHAIN), TIMBER(() -> AllBlocks.MECHANICAL_SAW.get()),
    // upkeep and machines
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
