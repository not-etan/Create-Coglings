package net.coglings.compat;

import net.coglings.Coglings;
import net.coglings.dock.WindingDockBlock;
import net.coglings.dock.WindingDockBlockEntity;
import net.coglings.entity.Cogling;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import snownee.jade.api.BlockAccessor;
import snownee.jade.api.EntityAccessor;
import snownee.jade.api.IBlockComponentProvider;
import snownee.jade.api.IEntityComponentProvider;
import snownee.jade.api.ITooltip;
import snownee.jade.api.IWailaClientRegistration;
import snownee.jade.api.IWailaPlugin;
import snownee.jade.api.WailaPlugin;
import snownee.jade.api.config.IPluginConfig;

/** Only ever loaded by Jade itself, so the mod runs fine without it. */
@WailaPlugin
public class JadeCompat implements IWailaPlugin {
    @Override
    public void registerClient(IWailaClientRegistration r) {
        r.registerEntityComponent(Info.INSTANCE, Cogling.class);
        r.registerBlockComponent(Dock.INSTANCE, WindingDockBlock.class);
    }

    private enum Dock implements IBlockComponentProvider {
        INSTANCE;

        @Override
        public void appendTooltip(ITooltip tip, BlockAccessor a, IPluginConfig cfg) {
            if (!(a.getBlockEntity() instanceof WindingDockBlockEntity be)) return;
            tip.add(net.coglings.entity.CoglingStatus.bar(be.share()));
            tip.add(be.source());
        }

        @Override
        public ResourceLocation getUid() {
            return Coglings.id("winding_dock");
        }
    }

    private enum Info implements IEntityComponentProvider {
        INSTANCE;

        @Override
        public void appendTooltip(ITooltip tip, EntityAccessor a, IPluginConfig cfg) {
            if (!(a.getEntity() instanceof Cogling c)) return;
            tip.add((c.duty() != null ? c.duty().text().withStyle(ChatFormatting.GOLD) : c.shownJob() == null ? Component.translatable("create_coglings.goggles.no_job").withStyle(ChatFormatting.DARK_GRAY) : c.shownJob().title().withStyle(ChatFormatting.GOLD)).append(Component.literal(" - ").withStyle(ChatFormatting.DARK_GRAY)).append(c.status().text()));
            if (net.coglings.entity.Advice.on(c) instanceof net.minecraft.network.chat.MutableComponent advice) tip.add(advice.withStyle(ChatFormatting.YELLOW));
            tip.add(net.coglings.entity.CoglingStatus.bar(c.wound()));
            if (c.isPlaying()) tip.add(Component.translatable("create_coglings.goggles.playing").append(" ").append(net.coglings.record.Records.title(c.registryAccess(), c.record())).withStyle(ChatFormatting.LIGHT_PURPLE));
            if (c.upgrades() == 0) return;
            net.minecraft.network.chat.MutableComponent parts = Component.empty();
            for (net.coglings.Upgrade u : net.coglings.Upgrade.list(c.upgrades())) parts.append(parts.getSiblings().isEmpty() ? "" : ", ").append(u.item().getDescription());
            tip.add(parts.withStyle(ChatFormatting.DARK_AQUA));
        }

        @Override
        public ResourceLocation getUid() {
            return Coglings.id("cogling");
        }
    }
}
