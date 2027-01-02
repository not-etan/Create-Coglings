package net.coglings.client;

import com.simibubi.create.foundation.item.ItemDescription;
import com.simibubi.create.foundation.item.KineticStats;
import com.simibubi.create.foundation.item.TooltipModifier;
import dev.engine_room.flywheel.lib.model.baked.PartialModel;
import net.coglings.Coglings;
import net.coglings.Look;
import net.coglings.ModRegistry;
import net.coglings.client.model.CoglingGeometry;
import net.coglings.client.model.CoglingModel;
import net.coglings.client.ponder.CoglingsPonder;
import net.createmod.catnip.lang.FontHelper;
import net.createmod.ponder.foundation.PonderIndex;
import net.minecraft.client.renderer.item.ItemProperties;
import net.minecraft.world.item.Item;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.event.lifecycle.FMLClientSetupEvent;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import net.neoforged.neoforge.client.event.RegisterGuiLayersEvent;
import net.neoforged.neoforge.client.event.RegisterMenuScreensEvent;
import net.neoforged.neoforge.client.gui.ConfigurationScreen;
import net.neoforged.neoforge.client.gui.IConfigScreenFactory;
import net.neoforged.neoforge.client.gui.VanillaGuiLayers;
import net.neoforged.neoforge.common.NeoForge;

@Mod(value = Coglings.ID, dist = Dist.CLIENT)
public class CoglingsClient {
    /** Has to exist before models are baked, so it is created with the mod. */
    static final PartialModel CHUCK = PartialModel.of(Coglings.id("block/winding_dock_chuck"));

    public CoglingsClient(IEventBus bus, ModContainer container) {
        container.registerExtensionPoint(IConfigScreenFactory.class, ConfigurationScreen::new);
        bus.addListener((EntityRenderersEvent.RegisterLayerDefinitions e) -> { for (Look l : Look.values()) if (!l.isMade()) e.registerLayerDefinition(CoglingModel.layer(l), () -> CoglingGeometry.create(l)); });
        bus.addListener((EntityRenderersEvent.RegisterRenderers e) -> {
            e.registerEntityRenderer(ModRegistry.COGLING.get(), CoglingRenderer::new);
            e.registerBlockEntityRenderer(ModRegistry.WINDING_DOCK_BE.get(), WindingDockRenderer::new);
        });
        bus.addListener((net.neoforged.neoforge.client.extensions.common.RegisterClientExtensionsEvent e) -> e.registerItem(MadeItem.extension(), ModRegistry.COGLING_ITEM.get()));
        bus.addListener((RegisterMenuScreensEvent e) -> {
            e.register(ModRegistry.PUNCH_CARD_MENU.get(), PunchCardScreen::new);
            e.register(ModRegistry.LOOK_MENU.get(), UpgradeScreen::first);
            e.register(ModRegistry.JOB_BOARD_MENU.get(), JobBoardScreen::new);
            e.register(net.coglings.record.Records.MENU.get(), net.coglings.client.music.RecordScreen::new);
        });
        bus.addListener((RegisterGuiLayersEvent e) -> e.registerAbove(VanillaGuiLayers.HOTBAR, Coglings.id("goggles"), GoggleInfo::render));
        bus.addListener((net.neoforged.neoforge.client.event.RegisterColorHandlersEvent.Item e) -> e.register((s, layer) -> layer == 1 ? 0xFF000000 | net.coglings.record.Records.colour(s) : -1, net.coglings.record.Records.RECORD.get()));
        net.coglings.client.music.TuneSounds.init();
        Noises noises = Noises.init();
        bus.addListener((FMLClientSetupEvent e) -> e.enqueueWork(CoglingsClient::setup));
        NeoForge.EVENT_BUS.addListener((ClientTickEvent.Post e) -> { CardOutlines.tick(); UpgradeHints.tick(); TossView.tick(); GlideView.tick(); HookView.tick(); CharmView.tick(); noises.tick(); });
        NeoForge.EVENT_BUS.addListener((net.neoforged.neoforge.client.event.InputEvent.InteractionKeyMappingTriggered e) -> { if (e.isUseItem()) UpgradeHints.clicked(); });
        NeoForge.EVENT_BUS.addListener(TossView::render);
        NeoForge.EVENT_BUS.addListener(GlideView::render);
        NeoForge.EVENT_BUS.addListener(HookView::render);
        NeoForge.EVENT_BUS.addListener(CharmView::render);
        NeoForge.EVENT_BUS.addListener(CardOutlines::scroll);
        bus.addListener(CoglingRenderer::batch);
        NeoForge.EVENT_BUS.addListener(CoglingRenderer::step);
        NeoForge.EVENT_BUS.addListener(CoglingRenderer::beforeAnother);
        NeoForge.EVENT_BUS.addListener(CoglingRenderer::nameOfAnother);
        NeoForge.EVENT_BUS.addListener(net.neoforged.bus.api.EventPriority.HIGHEST, CoglingsClient::mood); // before the lines Create puts under the name
    }

    /** Every music disc says what its music does to a crew, below its title. */
    private static void mood(net.neoforged.neoforge.event.entity.player.ItemTooltipEvent e) {
        if (!net.coglings.record.Records.isRecord(e.getItemStack())) return;
        var mood = net.coglings.record.Mood.of(e.getContext().registries(), e.getItemStack());
        e.getToolTip().add(Math.min(2, e.getToolTip().size()), net.minecraft.network.chat.Component.translatable("create_coglings.mood.of", mood.word()).withStyle(net.minecraft.ChatFormatting.GRAY));
    }

    public static net.minecraft.world.entity.player.Player player() { return net.minecraft.client.Minecraft.getInstance().player; }

    private static void setup() {
        java.util.List<Item> items = new java.util.ArrayList<>(java.util.List.of(ModRegistry.COGLING_ITEM.get(), ModRegistry.WINDING_DOCK_ITEM.get(), ModRegistry.PUNCH_CARD.get(), ModRegistry.JOB_BOARD_ITEM.get(), ModRegistry.HANDBOOK.get(), ModRegistry.ORDER_PAD.get(), ModRegistry.BRASS_POLE_ITEM.get()));
        for (net.coglings.Upgrade u : net.coglings.Upgrade.values()) {
            items.add(u.item());
            if (net.coglings.Specialty.of(u) != null) ItemDescription.useKey(u.item(), () -> "create_coglings.specialty"); // the same for all: what each makes of whom is said above it
        }
        items.addAll(java.util.List.of(net.coglings.record.Records.BLANK.get(), net.coglings.record.Records.RECORD.get()));
        items.addAll(java.util.List.of(ModRegistry.CUBBY_ITEM.get()));
        for (Item i : items)
            TooltipModifier.REGISTRY.register(i, new ItemDescription.Modifier(i, FontHelper.Palette.STANDARD_CREATE).andThen(TooltipModifier.mapNull(KineticStats.create(i))));
        ItemProperties.register(ModRegistry.PUNCH_CARD.get(), Coglings.id("written"), (s, l, e, n) -> s.has(ModRegistry.WORK_CARD.get()) ? 1F : 0F);
        ItemProperties.register(ModRegistry.COGLING_ITEM.get(), Coglings.id("look"), (s, l, e, n) -> s.getOrDefault(ModRegistry.LOOK.get(), Look.ORIGINAL).ordinal());
        PonderIndex.addPlugin(new CoglingsPonder());
        net.coglings.entity.Toss.shown = TossView::add;
        net.coglings.entity.Glide.shown = GlideView::add;
        net.coglings.entity.HookLine.shown = HookView::add;
        net.coglings.entity.Charm.show = new CharmView();
        net.coglings.entity.MarksPacket.arrived = CardOutlines::arrived;
        net.coglings.entity.LedgerPacket.arrived = net.coglings.client.handbook.HandbookScreen::arrived;
        net.coglings.entity.HandbookItem.open = net.coglings.client.handbook.HandbookScreen::open;
        net.coglings.entity.HandbookItem.ask = net.coglings.client.handbook.HandbookScreen::ask;
        net.coglings.order.OrderPacket.arrived = OrderScreen::arrived;
        net.coglings.order.OrderPadItem.open = OrderScreen::open;
        net.coglings.order.MenuPacket.open = MenuScreen::open;
    }
}
