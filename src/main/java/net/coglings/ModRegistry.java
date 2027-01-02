package net.coglings;

import com.simibubi.create.AllCreativeModeTabs;
import java.util.EnumMap;
import java.util.Map;
import java.util.function.Supplier;
import net.coglings.card.PunchCardItem;
import net.coglings.card.PunchCardMenu;
import net.coglings.card.WorkCard;
import com.simibubi.create.api.behaviour.display.DisplaySource;
import com.simibubi.create.api.registry.CreateRegistries;
import net.coglings.dock.DockDisplay;
import net.coglings.dock.WindingDockBlock;
import net.coglings.dock.WindingDockBlockEntity;
import net.coglings.entity.Cogling;
import net.coglings.entity.CoglingItem;
import net.coglings.entity.LookMenu;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.MapColor;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.common.extensions.IMenuTypeExtension;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

public final class ModRegistry {
    private static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks(Coglings.ID);
    private static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(Coglings.ID);
    private static final DeferredRegister<EntityType<?>> ENTITIES = DeferredRegister.create(Registries.ENTITY_TYPE, Coglings.ID);
    private static final DeferredRegister<BlockEntityType<?>> BLOCK_ENTITIES = DeferredRegister.create(Registries.BLOCK_ENTITY_TYPE, Coglings.ID);
    private static final DeferredRegister<MenuType<?>> MENUS = DeferredRegister.create(Registries.MENU, Coglings.ID);
    private static final DeferredRegister<DataComponentType<?>> COMPONENTS = DeferredRegister.create(Registries.DATA_COMPONENT_TYPE, Coglings.ID);
    private static final DeferredRegister<CreativeModeTab> TABS = DeferredRegister.create(Registries.CREATIVE_MODE_TAB, Coglings.ID);

    public static final Supplier<DataComponentType<WorkCard>> WORK_CARD = COMPONENTS.register("work_card", () ->
        DataComponentType.<WorkCard>builder().persistent(WorkCard.CODEC).networkSynchronized(WorkCard.STREAM_CODEC).cacheEncoding().build());
    /** The stock network that an Order Pad orders from. */
    public static final Supplier<DataComponentType<java.util.UUID>> NETWORK = COMPONENTS.register("network", () ->
        DataComponentType.<java.util.UUID>builder().persistent(net.minecraft.core.UUIDUtil.CODEC).networkSynchronized(net.minecraft.core.UUIDUtil.STREAM_CODEC).build());
    /** What whoever carries the pad always wants on them. */
    public static final Supplier<DataComponentType<java.util.List<net.coglings.order.Stocked.Thing>>> KEEP = COMPONENTS.register("keep", () ->
        DataComponentType.<java.util.List<net.coglings.order.Stocked.Thing>>builder().persistent(net.coglings.order.Stocked.CODEC).networkSynchronized(net.coglings.order.Stocked.STREAM_CODEC).cacheEncoding().build());
    /** Everything a picked-up Cogling remembers: tension, upgrades, paint and its card. */
    public static final Supplier<DataComponentType<CustomData>> COGLING_DATA = COMPONENTS.register("cogling", () ->
        DataComponentType.<CustomData>builder().persistent(CustomData.CODEC).networkSynchronized(CustomData.STREAM_CODEC).build());

    /** How far the specialist has come who wore this equipment, on the equipment itself. */
    public static final Supplier<DataComponentType<Training>> TRAINING = COMPONENTS.register("training", () ->
        DataComponentType.<Training>builder().persistent(Training.CODEC).networkSynchronized(Training.STREAM_CODEC).build());

    /** What a Link Antenna was tuned to. */
    public static final Supplier<DataComponentType<Channel>> CHANNEL = COMPONENTS.register("channel", () ->
        DataComponentType.<Channel>builder().persistent(Channel.CODEC).networkSynchronized(Channel.STREAM_CODEC).build());

    public static final Supplier<DataComponentType<Look>> LOOK = COMPONENTS.register("look", () ->
        DataComponentType.<Look>builder().persistent(Look.CODEC).networkSynchronized(ByteBufCodecs.VAR_INT.map(Look::byId, Look::ordinal)).build());
    /** The parts of one whose look is MIXED. */
    public static final Supplier<DataComponentType<Build>> BUILD = COMPONENTS.register("build", () ->
        DataComponentType.<Build>builder().persistent(Build.CODEC).networkSynchronized(Build.STREAM_CODEC).build());

    public static final Supplier<EntityType<Cogling>> COGLING = ENTITIES.register("cogling", () ->
        EntityType.Builder.<Cogling>of(Cogling::new, MobCategory.MISC).sized(0.6F, 0.95F).eyeHeight(0.72F).fireImmune().clientTrackingRange(8).build("create_coglings:cogling"));

    public static final DeferredBlock<WindingDockBlock> WINDING_DOCK = BLOCKS.registerBlock("winding_dock", WindingDockBlock::new,
        BlockBehaviour.Properties.of().mapColor(MapColor.PODZOL).strength(2.5F, 6F).sound(SoundType.WOOD).noOcclusion()
            .lightLevel(s -> s.getValue(WindingDockBlock.LIT) ? 9 : 0));
    public static final Supplier<BlockEntityType<WindingDockBlockEntity>> WINDING_DOCK_BE = BLOCK_ENTITIES.register("winding_dock", () ->
        BlockEntityType.Builder.of(WindingDockBlockEntity::new, WINDING_DOCK.get()).build(null));

    public static final DeferredBlock<net.coglings.board.JobBoardBlock> JOB_BOARD = BLOCKS.registerBlock("job_board", net.coglings.board.JobBoardBlock::new,
        BlockBehaviour.Properties.of().mapColor(MapColor.WOOD).strength(2F, 3F).sound(SoundType.WOOD).noOcclusion().ignitedByLava());
    public static final Supplier<BlockEntityType<net.coglings.board.JobBoardBlockEntity>> JOB_BOARD_BE = BLOCK_ENTITIES.register("job_board", () ->
        BlockEntityType.Builder.of(net.coglings.board.JobBoardBlockEntity::new, JOB_BOARD.get()).build(null));

    public static final DeferredBlock<net.coglings.cubby.CubbyBlock> CUBBY = BLOCKS.registerBlock("cubby", net.coglings.cubby.CubbyBlock::new,
        BlockBehaviour.Properties.of().mapColor(MapColor.WOOD).strength(2F, 3F).sound(SoundType.WOOD).ignitedByLava());
    public static final Supplier<BlockEntityType<net.coglings.cubby.CubbyBlockEntity>> CUBBY_BE = BLOCK_ENTITIES.register("cubby", () ->
        BlockEntityType.Builder.of(net.coglings.cubby.CubbyBlockEntity::new, CUBBY.get()).build(null));

    public static final DeferredBlock<net.coglings.pole.BrassPoleBlock> BRASS_POLE = BLOCKS.registerBlock("brass_pole", net.coglings.pole.BrassPoleBlock::new,
        BlockBehaviour.Properties.of().mapColor(MapColor.TERRACOTTA_YELLOW).strength(1.5F, 6F).sound(SoundType.COPPER).noOcclusion().noCollission().pushReaction(net.minecraft.world.level.material.PushReaction.DESTROY));

    public static final DeferredItem<CoglingItem> COGLING_ITEM = ITEMS.registerItem("cogling", CoglingItem::new, new Item.Properties().stacksTo(1).fireResistant());
    /** What lies on the belt between the stations of the assembly line. */
    public static final DeferredItem<com.simibubi.create.content.processing.sequenced.SequencedAssemblyItem> INCOMPLETE_COGLING = ITEMS.registerItem("incomplete_cogling", com.simibubi.create.content.processing.sequenced.SequencedAssemblyItem::new, new Item.Properties().fireResistant());
    public static final DeferredItem<com.simibubi.create.content.processing.sequenced.SequencedAssemblyItem> INCOMPLETE_CASING = ITEMS.registerItem("incomplete_sturdy_casing", com.simibubi.create.content.processing.sequenced.SequencedAssemblyItem::new, new Item.Properties());
    public static final DeferredItem<BlockItem> WINDING_DOCK_ITEM = ITEMS.registerSimpleBlockItem(WINDING_DOCK);
    public static final DeferredItem<BlockItem> JOB_BOARD_ITEM = ITEMS.registerSimpleBlockItem(JOB_BOARD);
    public static final DeferredItem<BlockItem> CUBBY_ITEM = ITEMS.registerSimpleBlockItem(CUBBY);
    public static final DeferredItem<BlockItem> BRASS_POLE_ITEM = ITEMS.registerSimpleBlockItem(BRASS_POLE);
    public static final DeferredItem<net.coglings.entity.HandbookItem> HANDBOOK = ITEMS.registerItem("handbook", net.coglings.entity.HandbookItem::new, new Item.Properties().stacksTo(1));
    static { ITEMS.addAlias(Coglings.id("crew_ledger"), Coglings.id("handbook")); } // the crew list is a part of the handbook now
    public static final DeferredItem<net.coglings.order.OrderPadItem> ORDER_PAD = ITEMS.registerItem("order_pad", net.coglings.order.OrderPadItem::new, new Item.Properties().stacksTo(1));
    public static final DeferredItem<PunchCardItem> PUNCH_CARD = ITEMS.registerItem("punch_card", PunchCardItem::new, new Item.Properties().stacksTo(16));
    /** Little presents. They are good for nothing but to be kept. */
    public static final DeferredItem<Item> SHINY_PEBBLE = ITEMS.registerSimpleItem("shiny_pebble", new Item.Properties()), POSTCARD = ITEMS.registerSimpleItem("postcard", new Item.Properties().stacksTo(16));
    public static final Map<Upgrade, DeferredItem<PartItem>> UPGRADES = new EnumMap<>(Upgrade.class);
    static { for (Upgrade u : Upgrade.values()) UPGRADES.put(u, ITEMS.register(u.id, () -> new PartItem(u))); }

    private static final DeferredRegister<net.minecraft.world.level.levelgen.feature.Feature<?>> FEATURES = DeferredRegister.create(Registries.FEATURE, Coglings.ID);
    static { FEATURES.register("lost_cogling", net.coglings.entity.LostCogling::new); }

    public static final Supplier<MenuType<PunchCardMenu>> PUNCH_CARD_MENU = MENUS.register("punch_card", () -> IMenuTypeExtension.create(PunchCardMenu::new));

    public static final Supplier<MenuType<net.coglings.board.JobBoardMenu>> JOB_BOARD_MENU = MENUS.register("job_board", () -> IMenuTypeExtension.create(net.coglings.board.JobBoardMenu::new));

    public static final Supplier<MenuType<LookMenu>> LOOK_MENU = MENUS.register("looks", () -> IMenuTypeExtension.create(LookMenu::new));

    public static final Supplier<CreativeModeTab> TAB = TABS.register("main", () -> CreativeModeTab.builder()
        .title(Component.translatable("itemGroup.create_coglings"))
        .withTabsBefore(AllCreativeModeTabs.PALETTES_CREATIVE_TAB.getKey())
        .icon(() -> new ItemStack(COGLING_ITEM.get()))
        .displayItems((p, out) -> {
            for (Look l : Look.OFFERED) {
                ItemStack s = new ItemStack(COGLING_ITEM.get());
                Cogling.setLook(s, l);
                out.accept(s);
            }
            out.accept(HANDBOOK.get());
            out.accept(WINDING_DOCK_ITEM.get());
            out.accept(PUNCH_CARD.get());
            out.accept(JOB_BOARD_ITEM.get());
            out.accept(CUBBY_ITEM.get());
            out.accept(BRASS_POLE_ITEM.get());
            out.accept(ORDER_PAD.get());
            for (Upgrade u : Upgrade.values()) if (u.isOfUse()) out.accept(u.item());
            out.accept(SHINY_PEBBLE.get());
            out.accept(POSTCARD.get());
            net.coglings.record.Records.show(out::accept);
        }).build());

    private static final DeferredRegister<DisplaySource> DISPLAYS = DeferredRegister.create(CreateRegistries.DISPLAY_SOURCE, Coglings.ID);
    public static final Supplier<DisplaySource> DOCK_DISPLAY = DISPLAYS.register("dock", DockDisplay::new);

    private ModRegistry() {}

    static void register(IEventBus bus) {
        BLOCKS.register(bus);
        ITEMS.register(bus);
        ENTITIES.register(bus);
        BLOCK_ENTITIES.register(bus);
        MENUS.register(bus);
        COMPONENTS.register(bus);
        TABS.register(bus);
        DISPLAYS.register(bus);
        FEATURES.register(bus);
        net.coglings.record.Records.register(bus);
        net.coglings.entity.Noise.register(bus);
    }
}
