package net.coglings.card;

import com.simibubi.create.AllBlocks;
import com.simibubi.create.AllItems;
import java.util.List;
import java.util.function.Supplier;
import java.util.stream.Stream;
import javax.annotation.Nullable;
import net.coglings.Upgrade;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.tags.ItemTags;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ItemLike;

/**
 * What a Cogling is called for its work, and whose hat it wears: a job says what it does, a trade what it does it with. The card offers them in groups.
 * Cards and the crew list save the ids, so they stay as they are.
 */
public enum Trade implements StringRepresentable {
    FARMER("farmer", Group.FARM, Job.HARVEST), HERDER("herder", Group.FARM, Job.HERD), WRANGLER("wrangler", Group.FARM, Job.HERD), ANGLER("angler", Group.FARM, Job.FISH), FORESTER("forester", Group.FARM, Job.HARVEST), REEFKEEPER("reefkeeper", Group.FARM, Job.HARVEST),
    BUILDER("builder", Group.BUILD, Job.MAINTAIN), WRECKER("wrecker", Group.BUILD, Job.MAINTAIN), MINER("miner", Group.BUILD, Job.HARVEST), PAVER("paver", Group.BUILD, Job.ROUTE), RELIC_HUNTER("relic_hunter", Group.BUILD, Job.HARVEST),
    MECHANIC("mechanic", Group.UPKEEP, Job.MAINTAIN), SWEEPER("sweeper", Group.UPKEEP, Job.GATHER), LAMPLIGHTER("lamplighter", Group.UPKEEP, Job.MAINTAIN), FIREFIGHTER("firefighter", Group.UPKEEP, Job.MAINTAIN), GARDENER("gardener", Group.UPKEEP, Job.MAINTAIN), POLISHER("polisher", Group.UPKEEP, Job.MAINTAIN), MOPPER("mopper", Group.UPKEEP, Job.MAINTAIN), QUARTERMASTER("quartermaster", Group.UPKEEP, Job.MAINTAIN),
    STEWARD("steward", Group.SERVE, Job.HAUL), COOK("cook", Group.SERVE, Job.HAUL), MERCHANT("merchant", Group.SERVE, Job.HAUL), STOCK_KEEPER("stock_keeper", Group.SERVE, null),
    CONDUCTOR("conductor", Group.TRANSPORT, null), DRIVER("driver", Group.TRANSPORT, Job.ROUTE), ROWER("rower", Group.TRANSPORT, Job.ROUTE), CAPTAIN("captain", Group.TRANSPORT, Job.ROUTE), ENGINEER("engineer", Group.TRANSPORT, Job.OPERATE), DECKHAND("deckhand", Group.TRANSPORT, Job.HAUL), YARDMASTER("yardmaster", Group.TRANSPORT, Job.MAINTAIN),
    GUARD("guard", Group.GUARD, Job.GUARD), SPUDSLINGER("spudslinger", Group.GUARD, Job.GUARD), TIDE_WATCHER("tide_watcher", Group.GUARD, Job.MAINTAIN), MEDIC("medic", Group.GUARD, Job.MAINTAIN),
    HAULER("hauler", Group.DELIVER, Job.HAUL), POSTIE("postie", Group.DELIVER, Job.HAUL), PORTER("porter", Group.DELIVER, null), RUNNER("runner", Group.DELIVER, Job.ROUTE),
    OPERATOR("operator", Group.MACHINES, Job.OPERATE), CRANKER("cranker", Group.MACHINES, Job.CRANK), STOKER("stoker", Group.MACHINES, Job.HAUL), CRAFTER("crafter", Group.MACHINES, Job.HAUL);

    /** The departments on the card, each with the thing that stands for it. */
    public enum Group {
        FARM("farm", () -> Items.WHEAT), BUILD("build", () -> Items.BRICKS), UPKEEP("upkeep", () -> AllItems.WRENCH.get()), SERVE("serve", () -> Items.BREAD),
        TRANSPORT("transport", () -> Items.OAK_BOAT), GUARD("guard", () -> Items.IRON_SWORD), DELIVER("deliver", () -> Items.CHEST), MACHINES("machines", () -> AllBlocks.COGWHEEL.get());

        public final String id;
        private final Supplier<ItemLike> icon;

        Group(String id, Supplier<ItemLike> icon) {
            this.id = id;
            this.icon = icon;
        }

        public MutableComponent title() { return Component.translatable("create_coglings.group." + id); }
        public ItemStack icon() { return new ItemStack(icon.get()); }
        /** Those that the card shows. */
        public List<Trade> trades() { return Stream.of(VALUES).filter(t -> t.group == this && t.isListed()).toList(); }
    }

    private static final Trade[] VALUES = values();
    public static final StringRepresentable.EnumCodec<Trade> CODEC = StringRepresentable.fromEnum(Trade::values);
    public final String id;
    public final Group group;
    /** The job that its card is written for. Null for those that need no card. */
    @Nullable public final Job job;

    Trade(String id, Group group, @Nullable Job job) {
        this.id = id;
        this.group = group;
        this.job = job;
    }

    @Override public String getSerializedName() { return id; }
    public MutableComponent title() { return Component.translatable("create_coglings.trade." + id); }
    /** What it does, and what it needs for that. */
    public MutableComponent needs() { return Component.translatable("create_coglings.trade." + id + ".needs"); }

    @Nullable public static Trade byNumber(int i) { return i < 0 || i >= VALUES.length ? null : VALUES[i]; }
    @Nullable public static Trade byId(String id) { return CODEC.byName(id); }

    /** Those that look after one thing only. A mechanic does all of it. */
    public boolean isSpecialist() { return this == LAMPLIGHTER || this == FIREFIGHTER || this == MOPPER || this == TIDE_WATCHER || this == MEDIC || this == QUARTERMASTER || this == YARDMASTER || this == GARDENER || this == POLISHER || this == WRECKER; }
    /** Those whose cards have to sort. */
    public boolean sorts() { return this == STEWARD || this == COOK || this == POSTIE || this == CRAFTER; }

    /** The equipment without which it can do nothing at all. Null for everyone else, also where a part only helps. */
    @Nullable
    public Upgrade part() {
        return switch (this) {
            case GUARD, SPUDSLINGER -> Upgrade.PLATING;
            case COOK, CRAFTER -> Upgrade.KIT;
            case MOPPER -> net.coglings.CoglingsConfig.get(net.coglings.CoglingsConfig.SPONGES) ? Upgrade.SEALS : null;
            case TIDE_WATCHER -> net.coglings.CoglingsConfig.get(net.coglings.CoglingsConfig.BREATH) ? Upgrade.SEALS : null;
            default -> null;
        };
    }

    /** What whoever works on this card needs: by what was chosen on it, never by what it only seems to be. */
    @Nullable
    public static Upgrade part(WorkCard card) { return card.job() == Job.GUARD ? Upgrade.PLATING : card.trade() == null ? null : card.trade().part(); }

    /** The card leaves out what follows from the place someone works at, who comes along without a card, and what needs a mod that is not there. */
    public boolean isListed() {
        return switch (this) {
            case PORTER, ENGINEER, DECKHAND -> false;
            case DRIVER -> net.coglings.route.Cars.areThere();
            case ROWER -> net.coglings.CoglingsConfig.get(net.coglings.CoglingsConfig.FERRY);
            case CAPTAIN -> net.coglings.ships.Ships.exist();
            default -> true;
        };
    }

    /** These two wear a cap of Create's in their seat. */
    public boolean hasHat() { return this != CONDUCTOR && this != STOCK_KEEPER; }

    /** Whoever has a Crafting Kit cooks in a kitchen and crafts everywhere else, unless the card says which. */
    public static Trade withKit(WorkCard card) {
        return card.trade() == COOK || card.trade() != CRAFTER && has(card, PointMode.WORK, "smoker", "cooking_pot", "skillet", "stove", "campfire") ? COOK : CRAFTER;
    }

    /** The one chosen on the card, unless the tool in its hand says more. Without a choice it follows from the marks. */
    public static Trade of(WorkCard card, ItemStack tool, boolean aboard) {
        Trade seems = guess(card, tool, aboard), chosen = card.trade();
        if (chosen == null) return seems;
        if (chosen == PAVER) return PAVER;
        if (card.job() == Job.ROUTE) return chosen == CAPTAIN || seems != DRIVER ? chosen == CAPTAIN ? CAPTAIN : seems : chosen == ROWER ? ROWER : DRIVER; // on foot or not is a switch of its own
        return switch (chosen) {
            case FARMER -> tool.is(ItemTags.AXES) ? FORESTER : tool.is(ItemTags.PICKAXES) ? MINER : chosen;
            case GUARD -> seems;
            case MECHANIC -> seems;
            case HAULER -> tool.is(Items.EMERALD) ? MERCHANT : aboard ? DECKHAND : chosen;
            case OPERATOR -> aboard ? seems : chosen;
            case ENGINEER -> seems == CAPTAIN ? seems : chosen;
            default -> chosen;
        };
    }

    /** Whether it just brings things from one place to another: aboard a ship, a Hauler is called a Deckhand. */
    public static boolean hauls(@Nullable Trade t) { return t == HAULER || t == DECKHAND; }

    private static Trade guess(WorkCard card, ItemStack tool, boolean aboard) {
        return switch (card.job()) {
            case HARVEST -> has(card, PointMode.WORK, "suspicious") ? RELIC_HUNTER : has(card, PointMode.WORK, "coral") ? REEFKEEPER : tool.is(ItemTags.AXES) ? FORESTER : tool.is(ItemTags.PICKAXES) ? MINER : FARMER;
            case GATHER -> SWEEPER;
            case HERD -> HERDER;
            case FISH -> ANGLER;
            case MAINTAIN -> AllItems.SCHEMATIC.isIn(tool) ? BUILDER : MECHANIC;
            case GUARD -> AllItems.POTATO_CANNON.isIn(tool) ? SPUDSLINGER : GUARD;
            case CRANK -> CRANKER;
            case ROUTE -> !card.points(PointMode.WORK).isEmpty() ? CAPTAIN : card.isWalked() ? RUNNER : DRIVER;
            case OPERATE -> !aboard ? OPERATOR
                : has(card, PointMode.WORK, "steering_wheel", "helm", "command_sub", "pilot_controls", "typewriter", "lectern_controller") ? CAPTAIN
                : has(card, PointMode.WORK, "throttle", "engine_controller", "walker_core", "connector_block", "burner", "steam_vent", "hot_air") ? ENGINEER : DECKHAND;
            case HAUL -> has(card, PointMode.DEPOSIT, BURNING) ? STOKER
                : tool.is(Items.EMERALD) ? MERCHANT : aboard ? DECKHAND
                : card.sorts() && has(card, PointMode.TAKE, "packager", "frogport", "postbox") ? POSTIE : HAULER;
        };
    }

    private static final String[] BURNING = {"burner", "engine", "furnace", "boiler", "winding_dock", "smoker"};

    /** Places that a stoker brings fuel to. */
    static boolean burnsFuel(net.minecraft.world.level.block.state.BlockState state) {
        String id = BuiltInRegistries.BLOCK.getKey(state.getBlock()).getPath();
        for (String w : BURNING) if (id.contains(w)) return true;
        return false;
    }

    private static boolean has(WorkCard card, PointMode mode, String... words) {
        List<String> at = card.points(mode).stream().map(p -> p.block().map(b -> BuiltInRegistries.BLOCK.getKey(b).getPath()).orElse("")).toList();
        for (String w : words) for (String id : at) if (id.contains(w)) return true;
        return false;
    }
}
