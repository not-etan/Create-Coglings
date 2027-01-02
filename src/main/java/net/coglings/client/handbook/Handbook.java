package net.coglings.client.handbook;

import com.simibubi.create.AllBlocks;
import com.simibubi.create.AllItems;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import javax.annotation.Nullable;
import net.coglings.Coglings;
import net.coglings.CoglingsConfig;
import net.coglings.ModRegistry;
import net.coglings.Specialty;
import net.coglings.Upgrade;
import net.coglings.card.Trade;
import net.coglings.entity.CoglingStatus;
import net.coglings.record.Records;
import net.minecraft.locale.Language;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ItemLike;
import net.neoforged.fml.ModList;

/**
 * What stands in the handbook, and in which order. The words are all in the language file, under create_coglings.handbook.&lt;entry&gt;:
 * title, line (next to its name in a list), text, step1 and so on, tip, and more1 and so on for whoever wants to know everything. What isn't there isn't shown.
 */
public final class Handbook {
    static final String KEY = "create_coglings.handbook.";

    /** The eight groups of trades come first after the first steps, in the order they are easy to begin with. */
    public enum Chapter {
        START, DELIVER, FARM, MACHINES, UPKEEP, GUARD, BUILD, TRANSPORT, SERVE, UPGRADES, CREWS, FUN, HELP;

        public final List<Entry> entries = new ArrayList<>();

        boolean isWork() { return ordinal() >= DELIVER.ordinal() && ordinal() <= SERVE.ordinal(); }
        String key() { return KEY + "chapter." + name().toLowerCase(java.util.Locale.ROOT); }
        Component title() { return Component.translatable(key()); }
    }

    /** One subject: a picture and what it is on the left, how it is done on the right. */
    public static final class Entry {
        final String id;
        final Chapter chapter;
        @Nullable Trade trade;
        @Nullable Upgrade upgrade;
        ItemStack icon = ItemStack.EMPTY;
        @Nullable Diorama scene;
        /** What to have at hand. */
        List<ItemStack> needs = List.of();
        /** The scene of the Ponder menu that shows it, and the recipe drawn on its page. */
        @Nullable String ponder, recipe;
        List<String> see = List.of();

        Entry(String id, Chapter chapter) {
            this.id = id;
            this.chapter = chapter;
        }

        Entry trade(Trade t) { trade = t; return this; }
        /** What to choose on the card. Engineers and Deckhands are Operators and Haulers that are aboard. Null for those that need no card. */
        @Nullable Trade choice() { return trade == null || trade.job == null ? null : trade == Trade.ENGINEER ? Trade.OPERATOR : trade == Trade.DECKHAND ? Trade.HAULER : trade; }
        Entry icon(ItemLike i) { icon = new ItemStack(i); return this; }
        Entry needs(ItemLike... i) { needs = Arrays.stream(i).map(ItemStack::new).toList(); return this; }
        Entry ponder(String scene) { ponder = scene; return this; }
        Entry recipe(String id) { recipe = id; return this; }
        Entry see(String... ids) { see = List.of(ids); return this; }

        String key() { return KEY + id + "."; }
        Component title() { return trade != null ? trade.title() : upgrade != null ? upgrade.item().getDescription() : Component.translatable(key() + "title"); }
        Component line() { return Component.translatable(key() + "line"); }
        boolean has(String what) { return Language.getInstance().has(key() + what); }
        /** All texts of a numbered kind. */
        List<String> all(String kind) {
            List<String> l = new ArrayList<>();
            for (int i = 1; has(kind + i); i++) l.add(text(kind + i));
            if (trade != null && kind.equals("more")) for (Specialty s : Specialty.of(trade)) // written by itself, so no page can forget one
                l.add(Component.translatable(KEY + "specialty", s.calling(trade), s.item.item().getDescription(), s.item.effect()).getString());
            return l;
        }
        String text(String what) { return has(what) ? Words.fill(Language.getInstance().getOrDefault(key() + what), this) : ""; }
    }

    private static final List<Entry> ALL = new ArrayList<>();

    private Handbook() {}

    static List<Entry> all() {
        if (ALL.isEmpty()) write();
        return ALL;
    }

    @Nullable
    static Entry find(String id) {
        for (Entry e : all()) if (e.id.equals(id)) return e;
        return null;
    }

    /** The page for a trade, or the first job for somebody without one. */
    static Entry of(@Nullable Trade t) {
        if (t != null) for (Entry e : all()) if (e.trade == t) return e;
        return find("first_job");
    }

    /** What to read when a Cogling says this, if it needs somebody. */
    @Nullable
    static Entry of(CoglingStatus s) {
        return switch (s) {
            case UNWOUND, WAITING -> find("run_down");
            case PAUSED, AT_EASE -> find("paused");
            case OFF_SHIFT -> find("job_board");
            case BLOCKED, UNREACHABLE, GONE, ADRIFT, AWAY -> find("cant_reach");
            case UNFIT, STUCK, NO_ROD, DRY, FORBIDDEN -> find("missing");
            case NOTHING, YIELDING -> find("nothing_to_do");
            default -> null;
        };
    }

    private static Entry add(Chapter c, String id) {
        Entry e = new Entry(id, c);
        ALL.add(e);
        c.entries.add(e);
        return e;
    }

    private static Entry add(Chapter c, Trade t) { return add(c, t.id).trade(t); }

    /** Only there with the mod it needs, so that nobody reads about things they can't have. */
    private static void with(String mod, Chapter c, Trade... trades) { if (ModList.get().isLoaded(mod)) trades(c, trades); }

    private static void trades(Chapter c, Trade... trades) { for (Trade t : trades) add(c, t).needs(tools(t)); }

    private static ItemLike[] tools(Trade t) {
        ItemLike card = ModRegistry.PUNCH_CARD.get(), seals = Upgrade.SEALS.item(), plates = Upgrade.PLATING.item();
        return switch (t) {
            case PORTER -> new ItemLike[] {Upgrade.FRAME.item(), Items.LEAD};
            case POSTIE -> new ItemLike[] {card, AllBlocks.PACKAGER.get()};
            case FORESTER -> new ItemLike[] {card, Items.IRON_AXE};
            case HERDER -> new ItemLike[] {card, Items.WHEAT, Items.SHEARS};
            case ANGLER -> new ItemLike[] {card, Items.FISHING_ROD};
            case CRANKER -> new ItemLike[] {card, AllBlocks.HAND_CRANK.get(), ModRegistry.WINDING_DOCK_ITEM.get()};
            case STOKER -> new ItemLike[] {card, Items.COAL};
            case MECHANIC -> new ItemLike[] {card, AllItems.ANDESITE_ALLOY.get()};
            case LAMPLIGHTER -> new ItemLike[] {card, Items.TORCH};
            case TIDE_WATCHER -> new ItemLike[] {card, seals, AllItems.COPPER_BACKTANK.get()};
            case CRAFTER -> new ItemLike[] {card, Upgrade.KIT.item(), ModRegistry.ORDER_PAD.get(), AllBlocks.PACKAGER.get(), Items.CRAFTING_TABLE};
            case CONDUCTOR -> new ItemLike[] {AllBlocks.TRAIN_CONTROLS.get(), AllBlocks.SEATS.get(DyeColor.RED).get(), Items.LEAD, AllItems.SCHEDULE.get()};
            case STOCK_KEEPER -> new ItemLike[] {AllBlocks.STOCK_TICKER.get(), AllBlocks.SEATS.get(DyeColor.RED).get(), Items.LEAD};
            case MOPPER -> new ItemLike[] {card, seals, Items.SPONGE};
            case GUARD -> new ItemLike[] {card, plates, Items.IRON_SWORD};
            case SPUDSLINGER -> new ItemLike[] {card, plates, AllItems.POTATO_CANNON.get(), Items.POTATO};
            case BUILDER -> new ItemLike[] {card, AllItems.SCHEMATIC.get(), Items.SCAFFOLDING};
            case MINER -> new ItemLike[] {card, Items.IRON_PICKAXE};
            case RELIC_HUNTER -> new ItemLike[] {card, Items.BRUSH};
            case PAVER -> new ItemLike[] {card, Items.STONE_BRICKS};
            case WRECKER -> new ItemLike[] {card, AllItems.SCHEMATIC.get(), Items.SCAFFOLDING};
            case GARDENER -> new ItemLike[] {card, Items.COMPOSTER};
            case POLISHER -> new ItemLike[] {card, Items.HONEYCOMB};
            case YARDMASTER -> new ItemLike[] {card, Items.OAK_CHEST_BOAT};
            case QUARTERMASTER -> new ItemLike[] {card, Items.ANVIL};
            case REEFKEEPER -> new ItemLike[] {card, seals, Items.IRON_PICKAXE};
            case ROWER -> new ItemLike[] {card, Items.OAK_CHEST_BOAT};
            case COOK -> new ItemLike[] {card, Upgrade.KIT.item(), Items.SMOKER};
            case MERCHANT -> new ItemLike[] {card, Upgrade.FRAME.item(), Items.EMERALD};
            default -> new ItemLike[] {card};
        };
    }

    private static void write() {
        ItemLike cogling = ModRegistry.COGLING_ITEM.get(), card = ModRegistry.PUNCH_CARD.get(), dock = ModRegistry.WINDING_DOCK_ITEM.get(), goggles = AllItems.GOGGLES.get();
        add(Chapter.START, "first_cogling").icon(cogling).recipe("cogling");
        add(Chapter.START, "wind").icon(Items.CLOCK).ponder("winding");
        add(Chapter.START, "card").icon(card).recipe("punch_card");
        add(Chapter.START, "first_job").icon(Items.CHEST).needs(cogling, card, Items.CHEST, Items.CHEST).ponder("hauling");
        add(Chapter.START, "goggles").icon(goggles).needs(goggles).see("nothing_to_do");
        add(Chapter.START, "dock").icon(dock).recipe("winding_dock").ponder("winding");

        trades(Chapter.DELIVER, Trade.HAULER, Trade.RUNNER, Trade.PORTER, Trade.POSTIE);
        add(Chapter.DELIVER, "order_pad").icon(ModRegistry.ORDER_PAD.get()).recipe("order_pad");
        trades(Chapter.FARM, Trade.FARMER, Trade.HERDER, Trade.WRANGLER, Trade.ANGLER, Trade.FORESTER, Trade.REEFKEEPER);
        trades(Chapter.MACHINES, Trade.CRANKER, Trade.STOKER, Trade.OPERATOR, Trade.CRAFTER);
        add(Chapter.MACHINES, "lookout").icon(Items.LEVER).needs(card).ponder("lookout");
        trades(Chapter.UPKEEP, Trade.MECHANIC, Trade.SWEEPER, Trade.LAMPLIGHTER, Trade.FIREFIGHTER, Trade.GARDENER, Trade.POLISHER, Trade.MOPPER, Trade.QUARTERMASTER);
        trades(Chapter.GUARD, Trade.GUARD, Trade.SPUDSLINGER, Trade.MEDIC, Trade.TIDE_WATCHER);
        trades(Chapter.BUILD, Trade.BUILDER, Trade.WRECKER, Trade.PAVER, Trade.MINER, Trade.RELIC_HUNTER);
        trades(Chapter.TRANSPORT, Trade.ROWER, Trade.CONDUCTOR, Trade.YARDMASTER);
        with("automobility", Chapter.TRANSPORT, Trade.DRIVER);
        with("sable", Chapter.TRANSPORT, Trade.CAPTAIN, Trade.ENGINEER, Trade.DECKHAND);
        trades(Chapter.SERVE, Trade.STEWARD, Trade.COOK, Trade.MERCHANT, Trade.STOCK_KEEPER);

        add(Chapter.UPGRADES, "specialties").icon(Upgrade.BULWARK.item());
        for (Upgrade u : new Upgrade[] {Upgrade.SPRING, Upgrade.MAINSPRING, Upgrade.HASTY, Upgrade.THROTTLE, Upgrade.BOILER, Upgrade.WATER_WHEEL, Upgrade.ROD, Upgrade.GEARS, Upgrade.FLYWHEEL, Upgrade.HEELS, Upgrade.ROLLERS, Upgrade.PARASOL, Upgrade.MAGNET, Upgrade.PRECISION_MAGNET, Upgrade.ARM, Upgrade.PRECISION_ARM, Upgrade.EXTENDO, Upgrade.LAMPS, Upgrade.POUCH, Upgrade.PRECISION_POUCH, Upgrade.FURNACE, Upgrade.PRECISION_FURNACE, Upgrade.PRESS, Upgrade.SCRAP, Upgrade.ANTENNA, Upgrade.LENS, Upgrade.SEALS, Upgrade.PLATING, Upgrade.SHIELD, Upgrade.BELLOWS, Upgrade.CAT, Upgrade.SOLES, Upgrade.FRAME, Upgrade.PRECISION_FRAME, Upgrade.RACK, Upgrade.TOOLBOX, Upgrade.SPEEDOMETER, Upgrade.TANK, Upgrade.BATTERY, Upgrade.KIT, Upgrade.ROSTER, Upgrade.PRECISION_ROSTER, Upgrade.WHISTLE, Upgrade.PRECISION_WHISTLE, Upgrade.JUKEBOX, Upgrade.PRECISION_JUKEBOX, Upgrade.TETHER, Upgrade.CASING}) {
            if (!u.isOfUse()) continue;
            add(Chapter.UPGRADES, u.id).icon(u.item()).recipe(u.id).upgrade = u;
        }

        if (CoglingsConfig.get(CoglingsConfig.PORTER)) add(Chapter.CREWS, "party").icon(Items.LEAD).needs(Items.LEAD).see("porter");
        add(Chapter.CREWS, "my_crew").icon(AllBlocks.CLIPBOARD.get()).see("where");
        add(Chapter.CREWS, "job_board").icon(ModRegistry.JOB_BOARD_ITEM.get()).recipe("job_board").ponder("board");
        add(Chapter.CREWS, "bell").icon(Items.BELL).needs(Items.BELL).see("signal_whistle");
        add(Chapter.CREWS, "teams").icon(Items.RED_DYE).needs(Items.RED_DYE, Items.BLUE_DYE);
        add(Chapter.CREWS, "cubby").icon(ModRegistry.CUBBY_ITEM.get()).recipe("cubby").ponder("cubby");
        add(Chapter.CREWS, "getting_around").icon(ModRegistry.BRASS_POLE_ITEM.get()).recipe("brass_pole").ponder("rides");

        add(Chapter.FUN, "looks").icon(Items.BRUSH).needs(Items.BRUSH);
        add(Chapter.FUN, "hats").icon(Items.POPPY).needs(Items.BRUSH, Items.POPPY, Items.CARVED_PUMPKIN);
        add(Chapter.FUN, "music").icon(Items.JUKEBOX).needs(Upgrade.JUKEBOX.item(), Items.MUSIC_DISC_CAT, Records.BLANK.get()).see("pocket_jukebox");

        add(Chapter.HELP, "run_down").icon(Items.CLOCK).see("wind", "dock");
        add(Chapter.HELP, "cant_reach").icon(Items.BARRIER).see("getting_around", "farsight_lens");
        add(Chapter.HELP, "missing").icon(Items.FISHING_ROD);
        add(Chapter.HELP, "nothing_to_do").icon(Items.CHEST).see("hauler");
        add(Chapter.HELP, "paused").icon(AllItems.WRENCH.get()).see("bell");
        add(Chapter.HELP, "where").icon(Items.COMPASS).see("my_crew");
        add(Chapter.HELP, "take_back").icon(Items.SHEARS);
        for (Entry e : ALL) {
            e.scene = Scenes.of(e.id);
            if (e.trade == Trade.PORTER) e.see("party");
            if (e.trade != null && !e.trade.hasHat()) e.icon = (e.trade == Trade.CONDUCTOR ? AllItems.SCHEDULE : AllBlocks.STOCK_TICKER).asStack(); // as on the card
            if (e.trade != null) e.ponder = switch (e.trade) {
                case HAULER -> "hauling"; case CRANKER -> "cranking"; case STOKER -> "stoking"; case OPERATOR -> "operating"; case FARMER -> "fields"; case MECHANIC -> "maintain"; case GUARD, HERDER -> "trades"; case BUILDER -> "builder"; case CONDUCTOR, STOCK_KEEPER -> "seats"; default -> null;
            };
        }
    }
}
