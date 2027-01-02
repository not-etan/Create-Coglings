package net.coglings;

import com.mojang.logging.LogUtils;
import com.simibubi.create.api.behaviour.display.DisplaySource;
import com.simibubi.create.api.stress.BlockStressValues;
import net.coglings.dock.WindingDockBlockEntity;
import net.coglings.entity.Cogling;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.config.ModConfig;
import net.neoforged.fml.event.lifecycle.FMLCommonSetupEvent;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.capabilities.RegisterCapabilitiesEvent;
import net.neoforged.neoforge.event.entity.EntityAttributeCreationEvent;
import org.slf4j.Logger;

@Mod(Coglings.ID)
public class Coglings {
    public static final String ID = "create_coglings";
    public static final Logger LOG = LogUtils.getLogger();

    public Coglings(IEventBus modBus, ModContainer container) {
        ModRegistry.register(modBus);
        container.registerConfig(ModConfig.Type.SERVER, CoglingsConfig.SPEC);
        container.registerConfig(ModConfig.Type.CLIENT, CoglingsConfig.CLIENT);
        net.neoforged.neoforge.common.NeoForge.EVENT_BUS.addListener(net.coglings.entity.CrewBell::heard);
        net.neoforged.neoforge.common.NeoForge.EVENT_BUS.addListener(net.coglings.entity.CrewBell::placed);
        net.neoforged.neoforge.common.NeoForge.EVENT_BUS.addListener(net.coglings.entity.CrewBell::tuned);
        net.neoforged.neoforge.common.NeoForge.EVENT_BUS.addListener(net.coglings.entity.CrewBell::painted);
        net.neoforged.neoforge.common.NeoForge.EVENT_BUS.addListener(net.neoforged.bus.api.EventPriority.HIGH, Channel::onClick);
        net.neoforged.neoforge.common.NeoForge.EVENT_BUS.addListener(net.coglings.entity.Tether::tick);
        net.neoforged.neoforge.common.NeoForge.EVENT_BUS.addListener(net.coglings.entity.TinCat::joins);
        net.neoforged.neoforge.common.NeoForge.EVENT_BUS.addListener(net.coglings.entity.Weather::onBolt);
        net.neoforged.neoforge.common.NeoForge.EVENT_BUS.addListener(net.coglings.entity.Weather::onStruck);
        net.neoforged.neoforge.common.NeoForge.EVENT_BUS.addListener(Cogling::spareOwn);
        net.neoforged.neoforge.common.NeoForge.EVENT_BUS.addListener(net.coglings.entity.Fitting::onDeployer);
        net.neoforged.neoforge.common.NeoForge.EVENT_BUS.addListener(net.coglings.entity.Stove::eaten);
        net.neoforged.neoforge.common.NeoForge.EVENT_BUS.addListener(net.coglings.entity.Trail::falls);
        net.neoforged.neoforge.common.NeoForge.EVENT_BUS.addListener(net.coglings.entity.job.Hook::falls);
        net.neoforged.neoforge.common.NeoForge.EVENT_BUS.addListener(net.neoforged.bus.api.EventPriority.HIGHEST, Cogling::beforeShop);
        net.neoforged.neoforge.common.NeoForge.EVENT_BUS.addListener(net.neoforged.bus.api.EventPriority.HIGHEST, Cogling::askOwner);
        net.neoforged.neoforge.common.NeoForge.EVENT_BUS.addListener(net.coglings.entity.job.GuardJob::shun);
        net.neoforged.neoforge.common.NeoForge.EVENT_BUS.addListener(net.coglings.entity.job.Blows::hurt);
        net.neoforged.neoforge.common.NeoForge.EVENT_BUS.addListener(net.coglings.entity.job.Plight::tick);
        net.neoforged.neoforge.common.NeoForge.EVENT_BUS.addListener(net.coglings.entity.job.Plight::explodes);
        net.neoforged.neoforge.common.NeoForge.EVENT_BUS.addListener(net.coglings.entity.job.Care::saves);
        net.neoforged.neoforge.common.NeoForge.EVENT_BUS.addListener(net.coglings.entity.job.Ring::lands);
        net.neoforged.neoforge.common.NeoForge.EVENT_BUS.addListener(net.coglings.entity.Passengers::gets);
        net.neoforged.neoforge.common.NeoForge.EVENT_BUS.addListener(net.coglings.entity.Storm::picks);
        net.neoforged.neoforge.common.NeoForge.EVENT_BUS.addListener(net.coglings.entity.job.Fares::jumps);
        net.neoforged.neoforge.common.NeoForge.EVENT_BUS.addListener(net.coglings.entity.job.Plow::shelters);
        net.neoforged.neoforge.common.NeoForge.EVENT_BUS.addListener(net.neoforged.bus.api.EventPriority.LOWEST, net.coglings.entity.job.Blows::killed);
        net.neoforged.neoforge.common.NeoForge.EVENT_BUS.addListener(net.neoforged.bus.api.EventPriority.LOWEST, net.coglings.entity.Wreckage::exploded);
        net.neoforged.neoforge.common.NeoForge.EVENT_BUS.addListener(net.neoforged.bus.api.EventPriority.LOWEST, net.coglings.entity.Wreckage::broken);
        net.neoforged.neoforge.common.NeoForge.EVENT_BUS.addListener(net.coglings.entity.job.Tended::drops);
        net.neoforged.neoforge.common.NeoForge.EVENT_BUS.addListener(net.coglings.entity.job.Bundler::drops);
        net.neoforged.neoforge.common.NeoForge.EVENT_BUS.addListener(net.coglings.entity.HandbookItem::given);
        net.coglings.ships.Ships.init();
        net.neoforged.neoforge.common.NeoForge.EVENT_BUS.addListener(net.coglings.route.Fleet::tick);
        net.neoforged.neoforge.common.NeoForge.EVENT_BUS.addListener(net.coglings.order.Returns::tick);
        net.neoforged.neoforge.common.NeoForge.EVENT_BUS.addListener(net.coglings.order.Returns::stopped);
        net.neoforged.neoforge.common.NeoForge.EVENT_BUS.addListener((net.neoforged.neoforge.event.TagsUpdatedEvent e) -> net.coglings.order.Cookbook.forget());
        net.neoforged.neoforge.common.NeoForge.EVENT_BUS.addListener(net.coglings.entity.Handcar::away);
        net.neoforged.neoforge.common.NeoForge.EVENT_BUS.addListener(net.coglings.route.Fleet::joins);
        net.neoforged.neoforge.common.NeoForge.EVENT_BUS.addListener(net.coglings.route.Fleet::closes);
        net.neoforged.neoforge.common.NeoForge.EVENT_BUS.addListener(net.coglings.route.Yards::closes);
        net.neoforged.neoforge.common.NeoForge.EVENT_BUS.addListener(net.coglings.route.Fleet::greets);
        net.neoforged.neoforge.common.NeoForge.EVENT_BUS.addListener(net.coglings.route.Fleet::commands);
        net.neoforged.neoforge.common.NeoForge.EVENT_BUS.addListener(net.coglings.entity.Crew::commands);
        net.neoforged.neoforge.common.NeoForge.EVENT_BUS.addListener(net.coglings.entity.Roster::greets);
        modBus.addListener(net.coglings.entity.LedgerPacket::register);
        net.neoforged.neoforge.common.NeoForge.EVENT_BUS.addListener(net.coglings.route.Cars::mounts);
        net.neoforged.neoforge.common.NeoForge.EVENT_BUS.addListener(net.coglings.route.Recorder::tick);
        net.neoforged.neoforge.common.NeoForge.EVENT_BUS.addListener(net.coglings.route.Recorder::left);
        net.neoforged.neoforge.common.NeoForge.EVENT_BUS.addListener(net.coglings.route.Recorder::ended);
        modBus.addListener(net.coglings.card.FilterPacket::register);
        modBus.addListener(net.coglings.card.AmountPacket::register);
        modBus.addListener(net.coglings.entity.MarksPacket::register);
        modBus.addListener(net.coglings.order.OrderPacket::register);
        modBus.addListener(net.coglings.order.MenuPacket::register);
        modBus.addListener(net.coglings.entity.BuildPacket::register);
        modBus.addListener(net.coglings.entity.NamePacket::register);
        modBus.addListener(net.coglings.entity.Toss::register);
        modBus.addListener(net.coglings.entity.Glide::register);
        modBus.addListener(net.coglings.entity.HookLine::register);
        modBus.addListener(net.coglings.machine.Offers::register);
        modBus.addListener(net.coglings.machine.StateControl::register);
        modBus.addListener((net.neoforged.neoforge.registries.datamaps.RegisterDataMapTypesEvent e) -> {
            e.register(net.coglings.card.HandFed.TYPE);
            e.register(net.coglings.entity.job.HarvestRule.TYPE);
        });
        net.coglings.machine.Lessons.listen(net.neoforged.neoforge.common.NeoForge.EVENT_BUS);
        modBus.addListener((EntityAttributeCreationEvent e) -> e.put(ModRegistry.COGLING.get(), Cogling.attributes().build()));
        modBus.addListener((RegisterCapabilitiesEvent e) -> {
            e.registerBlockEntity(Capabilities.ItemHandler.BLOCK, ModRegistry.WINDING_DOCK_BE.get(), WindingDockBlockEntity::fuelAccess);
            net.coglings.compat.Computers.register(e);
        });
        modBus.addListener((FMLCommonSetupEvent e) -> e.enqueueWork(() -> {
            BlockStressValues.IMPACTS.register(ModRegistry.WINDING_DOCK.get(), () -> CoglingsConfig.get(CoglingsConfig.DOCK_IMPACT));
            DisplaySource.BY_BLOCK.add(ModRegistry.WINDING_DOCK.get(), ModRegistry.DOCK_DISPLAY.get());
        }));
    }

    public static ResourceLocation id(String path) {
        return ResourceLocation.fromNamespaceAndPath(ID, path);
    }
}
