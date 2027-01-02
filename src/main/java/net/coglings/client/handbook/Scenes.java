package net.coglings.client.handbook;

import com.simibubi.create.AllBlocks;
import com.simibubi.create.AllItems;
import javax.annotation.Nullable;
import net.coglings.Hat;
import net.coglings.Look;
import net.coglings.ModRegistry;
import net.coglings.Upgrade;
import net.coglings.card.PointMode;
import net.coglings.card.Trade;
import net.coglings.entity.Cogling;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ItemLike;

/** The pictures of the handbook, one for each entry that has one. */
final class Scenes {
    private static final String WOOD = "minecraft:spruce_planks", GRASS = "minecraft:grass_block", STONE = "minecraft:smooth_stone", CHEST = "minecraft:chest[facing=south]", BARREL = "minecraft:barrel[facing=up]",
        DOCK = "create_coglings:winding_dock[facing=south,lit=true]";

    private Scenes() {}

    private static Diorama on(String block) { return new Diorama().floor(0, 0, 4, 2, block); }

    /** Close up, with one Cogling in the middle. */
    private static Diorama one(float yaw, java.util.function.Consumer<Cogling> dress) { return on(WOOD).cogling(2.5, 0, 1.5, yaw, false, dress).zoom(40, -8); }

    private static java.util.function.Consumer<Cogling> as(Trade t, @Nullable ItemLike tool) {
        return c -> {
            c.showTrade(t);
            if (tool != null) c.setTool(new ItemStack(tool));
        };
    }

    /** A specialist of its first trade, armed for it. */
    private static java.util.function.Consumer<Cogling> special(Upgrade u) {
        return c -> {
            c.showTrade(net.coglings.Specialty.of(u).trades.get(0));
            c.setUpgrade(u, true);
            c.setTool(new ItemStack(Items.IRON_SWORD));
        };
    }

    private static java.util.function.Consumer<Cogling> with(Trade t, Item load) {
        return c -> {
            c.showTrade(t);
            c.showItem(new ItemStack(load));
        };
    }

    private static java.util.function.Consumer<Cogling> like(Look l, Hat h, int paint) {
        return c -> {
            c.setLook(l);
            c.setHat(h);
            if (paint >= 0) c.setPaint(paint);
        };
    }

    @Nullable
    static Diorama of(String id) {
        for (Upgrade u : Upgrade.values())
            if (u.id.equals(id)) return one(u == Upgrade.TANK || u == Upgrade.BATTERY || u == Upgrade.FRAME || u == Upgrade.PRECISION_FRAME || u == Upgrade.RACK || u == Upgrade.HEELS || u == Upgrade.ANTENNA || u == Upgrade.MAINSPRING || u == Upgrade.HASTY || u == Upgrade.TETHER || u == Upgrade.WATER_WHEEL || u == Upgrade.ROD || u == Upgrade.TOOLBOX || u == Upgrade.SPRING || u == Upgrade.BOILER || u == Upgrade.SCRAP || u == Upgrade.PARASOL || u == Upgrade.BELLOWS || u == Upgrade.CAT ? 215 : 15, c -> {
                c.setUpgrade(u, true);
                if (u == Upgrade.TANK) c.showPacks(new net.neoforged.neoforge.fluids.FluidStack(net.minecraft.world.level.material.Fluids.WATER, 1000), 0.7F, 0);
                if (u == Upgrade.LAMPS) c.showLights(1);
                if (u.plain() == Upgrade.FURNACE || u == Upgrade.BOILER) c.showFire(8, true, true);
                if (u == Upgrade.BATTERY) c.showPacks(net.neoforged.neoforge.fluids.FluidStack.EMPTY, 0, 0.8F);
            });
        return switch (id) {
            case "first_cogling" -> one(20, c -> {});
            case "wind" -> one(205, c -> {});
            case "card" -> on(WOOD).put(1, 0, 1, CHEST).put(3, 0, 1, BARREL).mark(1, 0, 1, PointMode.TAKE).mark(3, 0, 1, PointMode.DEPOSIT);
            case "first_job" -> haul(CHEST, CHEST, Trade.HAULER, Items.WHEAT);
            case "goggles" -> one(15, as(Trade.HAULER, null)).item(1.1, 1, 1.5, 0.7F, AllItems.GOGGLES.asStack());
            case "dock" -> on(WOOD).put(2, 0, 0, DOCK).cogling(2.5, 1.5, 0, Trade.HAULER).zoom(30, -4);
            case "hauler" -> haul(CHEST, BARREL, Trade.HAULER, Items.IRON_INGOT);
            case "runner" -> new Diorama().floor(0, 0, 4, 2, GRASS).put(0, 0, 0, CHEST).put(4, 0, 0, CHEST).put(0, 0, 1, "minecraft:torch").put(4, 0, 2, "minecraft:torch").mark(0, 0, 0, PointMode.TAKE).mark(4, 0, 0, PointMode.DEPOSIT)
                .cogling(2.5, 0, 1.5, 270, true, with(Trade.RUNNER, Items.BREAD));
            case "porter" -> on(GRASS).cogling(2.5, 0, 1.5, 290, true, c -> { c.showTrade(Trade.PORTER); c.setUpgrade(Upgrade.FRAME, true); c.showItem(new ItemStack(Items.COBBLESTONE)); }).zoom(36, -6);
            case "postie" -> on(WOOD).put(0, 0, 1, "create:packager[facing=south]").put(4, 0, 1, "minecraft:oak_sign[rotation=0]").mark(0, 0, 1, PointMode.TAKE).cogling(2.5, 0, 1.5, 300, true, with(Trade.POSTIE, com.simibubi.create.content.logistics.box.PackageStyles.STANDARD_BOXES.getFirst()));
            case "order_pad" -> on(WOOD).put(1, 0, 0, "create:packager[facing=south]").put(1, 1, 0, CHEST).cogling(3, 1.5, 15, Trade.POSTIE).item(2, 0.55, 2.3, 0.8F, new ItemStack(ModRegistry.ORDER_PAD.get())).zoom(22, -9);
            case "farmer" -> field().put(4, 0, 0, CHEST).mark(4, 0, 0, PointMode.DEPOSIT).mark(1, -1, 1, PointMode.WORK).cogling(3.4, 0, 1.6, 75, false, with(Trade.FARMER, Items.WHEAT));
            case "forester" -> on(GRASS).put(1, 0, 1, "minecraft:oak_log").put(1, 1, 1, "minecraft:oak_log").put(1, 2, 1, "minecraft:oak_leaves").put(0, 2, 1, "minecraft:oak_leaves").put(2, 2, 1, "minecraft:oak_leaves").put(1, 2, 0, "minecraft:oak_leaves").put(1, 2, 2, "minecraft:oak_leaves").put(1, 3, 1, "minecraft:oak_leaves")
                .put(4, 0, 0, CHEST).mark(4, 0, 0, PointMode.DEPOSIT).put(3, 0, 1, "minecraft:oak_sapling").cogling(2.5, 0, 2, 75, false, as(Trade.FORESTER, Items.IRON_AXE)).zoom(19, -20);
            case "reefkeeper" -> on("minecraft:sand").put(0, 0, 1, "minecraft:brain_coral_block").put(1, 0, 0, "minecraft:fire_coral_block").put(0, 0, 0, "minecraft:tube_coral_block").put(0, 1, 1, "minecraft:fire_coral[waterlogged=false]").put(1, 1, 0, "minecraft:bubble_coral[waterlogged=false]").put(4, 0, 0, CHEST)
                .mark(4, 0, 0, PointMode.DEPOSIT).mark(0, 0, 1, PointMode.WORK).cogling(2.6, 0, 1.6, 80, false, as(Trade.REEFKEEPER, Items.IRON_PICKAXE)).zoom(22, -4);
            case "herder" -> on(GRASS).put(0, 0, 0, "minecraft:oak_fence[east=true]").put(1, 0, 0, "minecraft:oak_fence[east=true,west=true]").put(2, 0, 0, "minecraft:oak_fence[east=true,west=true]").put(3, 0, 0, "minecraft:oak_fence[west=true]").put(4, 0, 0, CHEST)
                .mark(4, 0, 0, PointMode.TAKE).mob(1.2, 1.7, 30, EntityType.SHEEP).cogling(3, 0, 1.8, 90, false, as(Trade.HERDER, Items.SHEARS)).zoom(24, -4);
            case "wrangler" -> on(GRASS).put(0, 0, 0, "minecraft:oak_fence[east=true]").put(1, 0, 0, "minecraft:oak_fence[east=true,west=true]").put(2, 0, 0, "minecraft:oak_fence_gate[facing=south,open=true]").put(3, 0, 0, "minecraft:oak_fence[east=true,west=true]").put(4, 0, 0, "minecraft:oak_fence[west=true]")
                .mob(1.1, 1.8, 290, EntityType.COW).cogling(3.1, 0, 1.6, 200, true, with(Trade.WRANGLER, Items.LEAD)).zoom(24, -6);
            case "angler" -> new Diorama().floor(0, 0, 2, 2, WOOD).water(3, 0, 4, 2).put(0, 0, 0, CHEST).mark(0, 0, 0, PointMode.DEPOSIT).mark(2, -1, 1, PointMode.WORK).cogling(2.3, 0, 1.5, 290, false, as(Trade.ANGLER, Items.FISHING_ROD)).zoom(24, -4);
            case "cranker" -> on(STONE).put(3, 0, 1, "create:shaft[axis=x]").put(4, 0, 1, "create:mechanical_drill[facing=east]").put(2, 0, 1, "create:hand_crank[facing=west]").mark(2, 0, 1, PointMode.WORK).cogling(1.4, 0, 1.5, 270, false, as(Trade.CRANKER, null)).zoom(26, -4);
            case "operator" -> on(STONE).put(3, 0, 1, "create:andesite_casing").put(3, 1, 1, "minecraft:lever[face=floor,facing=north,powered=true]").mark(3, 1, 1, PointMode.WORK).cogling(1.9, 0, 1.6, 275, false, c -> { c.showTrade(Trade.OPERATOR); c.setStatus(net.coglings.entity.CoglingStatus.WORKING); }).zoom(26, -6);
            case "lookout" -> on(STONE).put(1, 0, 1, "minecraft:daylight_detector").mark(1, 0, 1, PointMode.WATCH).put(4, 0, 0, CHEST).cogling(2.9, 0, 1.6, 60, false, as(Trade.HAULER, null)).zoom(26, -4);
            case "stoker" -> on(STONE).put(0, 0, 1, CHEST).put(4, 0, 1, "minecraft:furnace[facing=south,lit=true]").mark(0, 0, 1, PointMode.TAKE).mark(4, 0, 1, PointMode.DEPOSIT).cogling(2.5, 0, 1.5, 270, true, with(Trade.STOKER, Items.COAL));
            case "mechanic" -> on(WOOD).put(4, 0, 0, CHEST).mark(4, 0, 0, PointMode.TAKE).put(0, 0, 0, DOCK).cogling(2.9, 0, 1.6, 80, false, c -> { c.showTrade(Trade.MECHANIC); c.setUpgrade(Upgrade.BATTERY, true); c.showPacks(net.neoforged.neoforge.fluids.FluidStack.EMPTY, 0, 0.8F); }).cogling(1.9, 0, 1.6, 80, false, as(Trade.HAULER, null)).zoom(28, -4);
            case "sweeper" -> on(WOOD).put(4, 0, 0, CHEST).mark(4, 0, 0, PointMode.DEPOSIT).mark(1, -1, 1, PointMode.WORK).item(0.6, 0.25, 1, 0.5F, new ItemStack(Items.APPLE)).item(1.6, 0.25, 1.9, 0.5F, new ItemStack(Items.BONE)).item(1.5, 0.25, 0.6, 0.5F, new ItemStack(Items.EGG)).cogling(3, 0, 1.6, 75, true, as(Trade.SWEEPER, null));
            case "lamplighter" -> on(STONE).put(0, 0, 0, "minecraft:torch").put(4, 0, 0, CHEST).mark(4, 0, 0, PointMode.TAKE).cogling(2.2, 0, 1.5, 300, true, with(Trade.LAMPLIGHTER, Items.TORCH)).put(3, 0, 2, "minecraft:torch").zoom(26, -4);
            case "firefighter" -> on(GRASS).put(1, 0, 1, "minecraft:fire").put(0, 0, 0, "minecraft:fire").mark(3, -1, 1, PointMode.WORK).cogling(2.5, 0, 1.6, 75, true, as(Trade.FIREFIGHTER, null)).zoom(26, -4);
            case "tide_watcher" -> new Diorama().floor(0, 0, 2, 2, "minecraft:sand").water(3, 0, 4, 2).put(0, 0, 0, "create:copper_backtank[facing=south]").mark(1, -1, 1, PointMode.WORK).cogling(2.1, 0, 1.5, 290, false, as(Trade.TIDE_WATCHER, null)).zoom(26, -4);
            case "crafter" -> on(WOOD).put(0, 0, 0, CHEST).put(0, 0, 1, "create:packager[facing=south]").mark(0, 0, 1, PointMode.TAKE).put(3, 0, 1, "minecraft:crafting_table").mark(3, 0, 1, PointMode.WORK).put(4, 0, 1, "minecraft:furnace[facing=south,lit=true]").mark(4, 0, 1, PointMode.WORK).cogling(1.9, 0, 1.7, 290, true, with(Trade.CRAFTER, AllItems.IRON_SHEET.get()));
            case "mopper" -> new Diorama().floor(0, 0, 4, 2, "minecraft:dark_prismarine").put(4, 0, 0, CHEST).mark(4, 0, 0, PointMode.TAKE).mark(2, -1, 1, PointMode.WORK).cogling(2.5, 0, 1.6, 20, false, with(Trade.MOPPER, Items.SPONGE)).zoom(28, -4);
            case "guard" -> on(GRASS).mark(2, -1, 1, PointMode.WORK).cogling(1.8, 0, 1.5, 285, false, c -> { c.setUpgrade(Upgrade.PLATING, true); c.showTrade(Trade.GUARD); c.setTool(new ItemStack(Items.IRON_SWORD)); }).mob(3.9, 1, 75, EntityType.ZOMBIE).zoom(23, -10);
            case "spudslinger" -> on("minecraft:stone_bricks").put(0, 0, 0, CHEST).mark(0, 0, 0, PointMode.TAKE).cogling(2, 0, 1.5, 285, false, c -> { c.setUpgrade(Upgrade.PLATING, true); c.showTrade(Trade.SPUDSLINGER); c.setTool(AllItems.POTATO_CANNON.asStack()); }).item(4, 0.7, 1.4, 0.5F, new ItemStack(Items.POTATO)).zoom(28, -4);
            case "yardmaster" -> new Diorama().floor(0, 0, 4, 1, "minecraft:spruce_planks").water(0, 2, 4, 3).mark(0, -1, 1, PointMode.WORK).mark(4, -1, 1, PointMode.WORK).cogling(2.5, 0, 0.9, 330, false, as(Trade.YARDMASTER, null)).mob(0.9, 2.9, 0, EntityType.BOAT).zoom(22, -7);
            case "quartermaster" -> on(WOOD).put(1, 0, 1, "minecraft:anvil[facing=east]").put(4, 0, 0, CHEST).mark(1, 0, 1, PointMode.WORK).mark(4, 0, 0, PointMode.TAKE).cogling(2.6, 0, 1.6, 80, false, with(Trade.QUARTERMASTER, Items.IRON_PICKAXE)).zoom(26, -7);
            case "paver" -> on(GRASS).put(0, -1, 1, "minecraft:stone_bricks").put(1, -1, 1, "minecraft:stone_bricks").put(2, -1, 1, "minecraft:stone_bricks").put(0, -1, 2, "minecraft:cobblestone").put(1, -1, 2, "minecraft:stone_bricks").put(2, -1, 2, "minecraft:cobblestone")
                .put(1, 0, 0, "minecraft:oak_fence").put(1, 1, 0, "minecraft:lantern").put(4, 0, 0, CHEST).mark(4, 0, 0, PointMode.TAKE).cogling(3.2, 0, 1.7, 80, false, with(Trade.PAVER, Items.STONE_BRICKS)).zoom(24, -6);
            case "medic" -> on(GRASS).put(0, 0, 0, CHEST).mark(0, 0, 0, PointMode.TAKE).mark(2, -1, 1, PointMode.WORK).cogling(2.3, 0, 1.6, 290, false, with(Trade.MEDIC, Items.PAPER)).mob(3.9, 1.3, 60, EntityType.VILLAGER).zoom(21, -8);
            case "builder" -> on(GRASS).put(0, 0, 0, "minecraft:bricks").put(1, 0, 0, "minecraft:bricks").put(2, 0, 0, "minecraft:bricks").put(0, 1, 0, "minecraft:bricks").put(4, 0, 0, CHEST).mark(4, 0, 0, PointMode.TAKE).cogling(2.3, 0, 1.6, 120, false, c -> { c.showTrade(Trade.BUILDER); c.setTool(AllItems.SCHEMATIC.asStack()); }).zoom(25, -6);
            case "wrecker" -> on(GRASS).put(0, 0, 0, "minecraft:bricks").put(1, 0, 0, "minecraft:bricks").put(0, 1, 0, "minecraft:bricks").put(4, 0, 0, CHEST).mark(4, 0, 0, PointMode.DEPOSIT).cogling(2.4, 0, 1.6, 100, false, c -> { c.showTrade(Trade.WRECKER); c.setTool(AllItems.SCHEMATIC.asStack()); }).item(1.5, 1.3, 1.2, 0.6F, new ItemStack(Items.BRICKS)).zoom(25, -6);
            case "gardener" -> on(GRASS).put(0, 0, 0, "minecraft:poppy").put(1, 0, 0, "minecraft:oxeye_daisy").put(0, 0, 1, "minecraft:cornflower").put(3, 0, 0, "minecraft:composter[level=5]").put(4, 0, 0, CHEST).mark(2, -1, 1, PointMode.WORK).mark(4, 0, 0, PointMode.TAKE).cogling(2.6, 0, 1.6, 330, false, with(Trade.GARDENER, Items.POPPY)).zoom(24, -6);
            case "polisher" -> on(STONE).put(0, 0, 0, "minecraft:copper_block").put(1, 0, 0, "minecraft:exposed_copper").put(0, 1, 0, "minecraft:weathered_copper").put(1, 1, 0, "minecraft:oxidized_copper").put(4, 0, 0, CHEST).mark(2, -1, 1, PointMode.WORK).mark(4, 0, 0, PointMode.TAKE).cogling(2.5, 0, 1.5, 110, false, with(Trade.POLISHER, Items.HONEYCOMB)).zoom(25, -5);
            case "miner" -> on("minecraft:stone").put(1, 0, 1, "minecraft:cobblestone").mark(1, 0, 1, PointMode.WORK).put(4, 0, 0, CHEST).mark(4, 0, 0, PointMode.DEPOSIT).cogling(2.6, 0, 1.6, 80, false, as(Trade.MINER, Items.IRON_PICKAXE)).zoom(25, -4);
            case "relic_hunter" -> on("minecraft:sand").put(1, -1, 1, "minecraft:suspicious_sand[dusted=2]").mark(1, -1, 1, PointMode.WORK).put(4, 0, 0, CHEST).mark(4, 0, 0, PointMode.DEPOSIT).cogling(2.5, 0, 1.6, 80, false, as(Trade.RELIC_HUNTER, Items.BRUSH)).zoom(25, -4);
            case "rower" -> new Diorama().water(0, 0, 4, 2).mob(2.5, 1.3, 290, EntityType.CHEST_BOAT).cogling(2.75, 0.05, 1.15, 290, false, as(Trade.ROWER, null)).zoom(30, -4);
            case "driver" -> one(20, as(Trade.DRIVER, null));
            case "captain" -> one(20, as(Trade.CAPTAIN, null));
            case "engineer" -> one(20, as(Trade.ENGINEER, null));
            case "deckhand" -> one(20, with(Trade.DECKHAND, Items.BARREL));
            case "conductor" -> on(STONE).put(1, 0, 0, "create:track[shape=xo]").put(2, 0, 0, "create:track[shape=xo]").put(3, 0, 0, "create:track[shape=xo]").put(0, 0, 0, "create:track[shape=xo]").put(4, 0, 0, "create:track[shape=xo]").cogling(2.5, 0, 1.8, 15, false, as(Trade.CAPTAIN, null)).item(1.3, 0.8, 1.9, 0.7F, AllItems.SCHEDULE.asStack()).zoom(28, -4);
            case "steward" -> on(WOOD).put(0, 0, 1, CHEST).mark(0, 0, 1, PointMode.TAKE).put(3, 0, 1, "minecraft:oak_fence").put(3, 1, 1, "minecraft:oak_pressure_plate").mark(3, 0, 1, PointMode.WORK).put(4, 0, 1, "minecraft:spruce_stairs[facing=east]").cogling(2, 0, 1.6, 290, true, with(Trade.STEWARD, Items.PUMPKIN_PIE));
            case "cook" -> on(WOOD).put(0, 0, 1, CHEST).mark(0, 0, 1, PointMode.TAKE).put(3, 0, 1, "minecraft:smoker[facing=south,lit=true]").mark(3, 0, 1, PointMode.WORK).put(4, 0, 1, "minecraft:crafting_table").mark(4, 0, 1, PointMode.WORK).cogling(2, 0, 1.7, 290, true, with(Trade.COOK, Items.BEEF));
            case "merchant" -> on(GRASS).mob(4, 1.3, 60, EntityType.VILLAGER).put(0, 0, 0, CHEST).mark(0, 0, 0, PointMode.TAKE).cogling(2.3, 0, 1.5, 290, false, as(Trade.MERCHANT, Items.EMERALD)).zoom(25, -10);
            case "stock_keeper" -> on(WOOD).put(2, 0, 1, "create:red_seat").put(3, 0, 1, "create:stock_ticker[facing=south]").cogling(2.5, 0.4, 1.5, 15, false, like(Look.ORIGINAL, Hat.NONE, -1)).zoom(34, -4);
            case "job_board" -> on(WOOD).floor(0, 0, 4, 0, WOOD).put(1, 0, 0, "minecraft:stripped_spruce_log").put(2, 0, 0, "minecraft:stripped_spruce_log").put(3, 0, 0, "minecraft:stripped_spruce_log").put(1, 1, 0, "minecraft:stripped_spruce_log").put(2, 1, 0, "minecraft:stripped_spruce_log").put(3, 1, 0, "minecraft:stripped_spruce_log")
                .put(2, 1, 1, "create_coglings:job_board[facing=south]").cogling(1.2, 1.9, 200, null).cogling(3.4, 1.9, 160, null).zoom(26, -16);
            case "party" -> on(GRASS).put(0, 0, 0, "minecraft:poppy").put(4, 0, 0, "minecraft:short_grass").cogling(0.9, 0, 1.6, 290, true, c -> {}).cogling(2.1, 0, 1.4, 290, true, c -> { c.setUpgrade(Upgrade.PLATING, true); c.showTrade(Trade.GUARD); c.setTool(new ItemStack(Items.IRON_SWORD)); }).cogling(3.3, 0, 1.6, 290, true, c -> { c.showTrade(Trade.PORTER); c.setUpgrade(Upgrade.FRAME, true); c.showItem(new ItemStack(Items.BREAD)); }).zoom(28, -4);
            case "specialties" -> on(GRASS).cogling(1.1, 0, 1.5, 335, false, special(Upgrade.BULWARK)).cogling(2.5, 0, 1.7, 345, false, special(Upgrade.RAM_PLATE)).cogling(3.9, 0, 1.5, 355, false, special(Upgrade.WHIRLIGIG)).zoom(28, -4);
            case "my_crew" -> on(WOOD).cogling(1.2, 1.3, 20, Trade.HAULER).cogling(2.5, 1.6, 15, Trade.GUARD).cogling(3.8, 1.3, 10, Trade.FARMER).zoom(28, -4);
            case "cubby" -> on(WOOD).put(1, 0, 1, "create_coglings:cubby[facing=south,occupied=true]").cogling(3.2, 1.6, 50, null).zoom(32, -4);
            case "teams" -> on(WOOD).cogling(1, 0, 1.4, 20, false, like(Look.ORIGINAL, Hat.AUTO, 0xB02E26)).cogling(2, 0, 1.7, 15, false, like(Look.ORIGINAL, Hat.AUTO, 0xB02E26)).cogling(3, 0, 1.7, 15, false, like(Look.ORIGINAL, Hat.AUTO, 0x3C44AA)).cogling(4, 0, 1.4, 10, false, like(Look.ORIGINAL, Hat.AUTO, 0x3C44AA)).zoom(27, -4);
            case "bell" -> on(WOOD).put(2, 0, 0, "minecraft:bell[attachment=floor,facing=south]").cogling(0.9, 1.6, 20, Trade.HAULER).cogling(2, 1.8, 10, Trade.GUARD).cogling(3.1, 1.8, 5, Trade.FARMER).cogling(4.2, 1.6, 0, Trade.MECHANIC).zoom(27, -4);
            case "getting_around" -> on(WOOD).put(3, 0, 1, "create_coglings:brass_pole").put(3, 1, 1, "create_coglings:brass_pole").put(3, 2, 1, "create_coglings:brass_pole").put(0, 0, 0, "minecraft:stone_bricks").put(1, 0, 0, "minecraft:stone_bricks").put(0, 1, 0, "minecraft:stone_bricks").put(1, 1, 0, "minecraft:stone_bricks").put(1, 0, 1, "minecraft:ladder[facing=south]").put(1, 1, 1, "minecraft:ladder[facing=south]")
                .cogling(2.2, 1.9, 15, Trade.RUNNER).zoom(24, -14);
            case "looks" -> on(WOOD).cogling(0.8, 0, 1.4, 20, false, like(Look.FOREMAN, Hat.NONE, -1)).cogling(2, 0, 1.6, 15, false, like(Look.BEAR, Hat.NONE, -1)).cogling(3.1, 0, 1.6, 10, false, like(Look.MINECART, Hat.NONE, -1)).cogling(4.3, 0, 1.4, 5, false, like(Look.OWL, Hat.NONE, -1)).zoom(27, -4);
            case "hats" -> on(WOOD).cogling(0.9, 0, 1.4, 20, false, like(Look.ORIGINAL, Hat.TOP, -1)).cogling(2.5, 0, 1.6, 15, false, c -> c.setOnHead(new ItemStack(Items.POPPY))).cogling(4, 0, 1.4, 5, false, like(Look.ORIGINAL, Hat.NONE, 0x80C71F)).zoom(30, -4);
            case "music" -> on(WOOD).put(1, 0, 0, "minecraft:jukebox[has_record=true]").cogling(3, 0, 1.5, 20, false, c -> c.setUpgrade(Upgrade.JUKEBOX, true)).item(1.5, 1.3, 1.2, 0.6F, new ItemStack(net.coglings.record.Records.RECORD.get())).zoom(30, -6);
            case "run_down" -> one(205, c -> { c.showWound(0); c.setStatus(net.coglings.entity.CoglingStatus.UNWOUND); });
            case "cant_reach" -> on(STONE).put(4, 0, 1, CHEST).put(3, 0, 0, "minecraft:stone_bricks").put(3, 0, 1, "minecraft:stone_bricks").put(3, 0, 2, "minecraft:stone_bricks").put(3, 1, 0, "minecraft:stone_bricks").put(3, 1, 1, "minecraft:stone_bricks").mark(4, 0, 1, PointMode.DEPOSIT).cogling(1.6, 1.6, 300, Trade.HAULER).zoom(25, -8);
            case "missing" -> one(15, as(Trade.ANGLER, null)).item(1.1, 1, 1.5, 0.7F, new ItemStack(Items.FISHING_ROD));
            case "nothing_to_do" -> on(WOOD).put(0, 0, 1, CHEST).put(4, 0, 1, CHEST).mark(0, 0, 1, PointMode.TAKE).mark(4, 0, 1, PointMode.DEPOSIT).cogling(2.5, 1.5, 15, Trade.HAULER);
            case "paused" -> one(15, as(Trade.HAULER, null)).item(1.1, 0.8, 1.5, 0.7F, AllItems.WRENCH.asStack());
            case "where" -> on(GRASS).cogling(2.5, 1.5, 200, Trade.RUNNER).zoom(30, -4);
            case "take_back" -> one(15, as(Trade.FORESTER, Items.IRON_AXE));
            default -> null;
        };
    }

    private static Diorama haul(String from, String to, Trade t, Item load) {
        return on(WOOD).put(0, 0, 1, from).put(4, 0, 1, to).mark(0, 0, 1, PointMode.TAKE).mark(4, 0, 1, PointMode.DEPOSIT).cogling(2.5, 0, 1.5, 300, true, with(t, load));
    }

    private static Diorama field() {
        Diorama d = new Diorama().floor(0, 0, 2, 2, "minecraft:farmland[moisture=7]").floor(3, 0, 4, 2, GRASS);
        for (int x = 0; x < 3; x++) for (int z = 0; z < 3; z++) d.put(x, -0.0625, z, "minecraft:wheat[age=" + (x == 2 && z == 1 ? 0 : x == 2 ? 3 : 7) + "]");
        return d;
    }
}
