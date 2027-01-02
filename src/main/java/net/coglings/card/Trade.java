package net.coglings.card;

import com.simibubi.create.AllItems;
import java.util.List;
import javax.annotation.Nullable;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.neoforged.neoforge.common.Tags;

/** What a Cogling is called for its work, and whose hat it wears: a job says what it does, a trade what it does it with. The Crew Ledger saves the ids, so they stay as they are. */
public enum Trade {
    FARMER("farmer"), HERDER("herder"), ANGLER("angler"), FORESTER("forester"), REEFKEEPER("reefkeeper"),
    BUILDER("builder"), MINER("miner"), RELIC_HUNTER("relic_hunter"),
    MECHANIC("mechanic"), SWEEPER("sweeper"), MOPPER("mopper"),
    STEWARD("steward"), COOK("cook"), MERCHANT("merchant"),
    DRIVER("driver"), ROWER("rower"), CAPTAIN("captain"), ENGINEER("engineer"), DECKHAND("deckhand"),
    GUARD("guard"), SPUDSLINGER("spudslinger"),
    HAULER("hauler"), POSTIE("postie"), PORTER("porter"), RUNNER("runner"),
    OPERATOR("operator"), CRANKER("cranker"), STOKER("stoker");

    private static final Trade[] VALUES = values();
    public final String id;

    Trade(String id) { this.id = id; }

    public MutableComponent title() { return Component.translatable("create_coglings.trade." + id); }

    @Nullable public static Trade byNumber(int i) { return i < 0 || i >= VALUES.length ? null : VALUES[i]; }

    @Nullable
    public static Trade byId(String id) {
        for (Trade t : VALUES) if (t.id.equals(id)) return t;
        return null;
    }

    /** It follows from the card, from the tool in its hand, and from whether it is aboard a ship. Whoever can see more than that, such as the kitchen it works in, knows better. */
    public static Trade of(WorkCard card, ItemStack tool, boolean aboard) {
        return switch (card.job()) {
            case HARVEST -> has(card, PointMode.WORK, "suspicious") ? RELIC_HUNTER : has(card, PointMode.WORK, "coral") ? REEFKEEPER : tool.is(ItemTags.AXES) ? FORESTER : tool.is(ItemTags.PICKAXES) ? MINER : FARMER;
            case GATHER -> SWEEPER;
            case HERD -> HERDER;
            case FISH -> ANGLER;
            case MAINTAIN -> AllItems.SCHEMATIC.isIn(tool) ? BUILDER : MECHANIC;
            case GUARD -> AllItems.POTATO_CANNON.isIn(tool) ? SPUDSLINGER : GUARD;
            case CRANK -> CRANKER;
            case ROUTE -> card.isWalked() ? RUNNER : card.points(PointMode.WORK).isEmpty() ? DRIVER : CAPTAIN;
            case OPERATE -> !aboard ? OPERATOR
                : has(card, PointMode.WORK, "steering_wheel", "helm", "command_sub", "pilot_controls", "typewriter", "lectern_controller") ? CAPTAIN
                : has(card, PointMode.WORK, "throttle", "engine_controller", "walker_core", "connector_block", "burner", "steam_vent", "hot_air") ? ENGINEER : DECKHAND;
            case HAUL -> has(card, PointMode.DEPOSIT, "burner", "engine", "furnace", "boiler", "winding_dock", "smoker") ? STOKER
                : tool.is(Items.EMERALD) ? MERCHANT : aboard ? DECKHAND
                : card.sorts() && has(card, PointMode.TAKE, "packager", "frogport", "postbox") ? POSTIE : HAULER;
        };
    }

    private static boolean has(WorkCard card, PointMode mode, String... words) {
        List<String> at = card.points(mode).stream().map(p -> p.block().map(b -> BuiltInRegistries.BLOCK.getKey(b).getPath()).orElse("")).toList();
        for (String w : words) for (String id : at) if (id.contains(w)) return true;
        return false;
    }
}
