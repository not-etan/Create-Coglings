package net.coglings.client;

import com.simibubi.create.AllItems;
import com.simibubi.create.content.equipment.goggles.GogglesItem;
import com.simibubi.create.foundation.gui.RemovedGuiUtils;
import com.simibubi.create.infrastructure.config.AllConfigs;
import com.simibubi.create.infrastructure.config.CClient;
import java.util.ArrayList;
import java.util.List;
import net.coglings.entity.Cogling;
import net.createmod.catnip.gui.element.BoxElement;
import net.createmod.catnip.gui.element.GuiGameElement;
import net.minecraft.ChatFormatting;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.world.level.GameType;
import net.minecraft.world.phys.EntityHitResult;

/** What Engineer's Goggles show when looking at a Cogling. Create only offers this for blocks, so this draws the same box itself. */
public final class GoggleInfo {
    private GoggleInfo() {}

    static void render(GuiGraphics g, DeltaTracker dt) {
        Minecraft mc = Minecraft.getInstance();
        if (!net.coglings.CoglingsConfig.GOGGLE_INFO.get() || mc.options.hideGui || mc.player == null || mc.screen != null || mc.gameMode == null || mc.gameMode.getPlayerMode() == GameType.SPECTATOR) return;
        if (!(mc.hitResult instanceof EntityHitResult hit) || !(hit.getEntity() instanceof Cogling c) || !GogglesItem.isWearingGoggles(mc.player)) return;
        List<Component> tip = lines(c);
        CClient cfg = AllConfigs.client();
        int w = g.guiWidth(), h = g.guiHeight(), tw = tip.stream().mapToInt(mc.font::width).max().orElse(0), th = 10 + (tip.size() - 1) * 10;
        int x = Math.min(w / 2 + cfg.overlayOffsetX.get(), w - tw - 20), y = Math.min(h / 2 + cfg.overlayOffsetY.get(), h - th - 20);
        GuiGameElement.of(AllItems.GOGGLES.asStack()).at(x + 10, y - 16, 450).render(g);
        RemovedGuiUtils.drawHoveringText(g, tip, x, y, w, h, -1, BoxElement.COLOR_VANILLA_BACKGROUND.scaleAlpha(.75F).getRGB(),
            BoxElement.COLOR_VANILLA_BORDER.getFirst().getRGB(), BoxElement.COLOR_VANILLA_BORDER.getSecond().getRGB(), mc.font);
    }

    public static List<Component> lines(Cogling c) {
        List<Component> tip = new ArrayList<>();
        tip.add(Component.literal("    ").append(c.getDisplayName()));
        tip.add(row("create_coglings.goggles.job").append(c.trade() == null ? Component.translatable("create_coglings.goggles.no_job").withStyle(ChatFormatting.DARK_GRAY) : c.callingAndRank().withStyle(ChatFormatting.GOLD)));
        if (c.waitsForTalent() > 0) tip.add(Component.literal("    ").append(Component.translatable("create_coglings.goggles.talent").withStyle(ChatFormatting.YELLOW)));
        if (c.otherJob() != null) tip.add(row("create_coglings.goggles.other_job").append(c.otherJob().title().withStyle(ChatFormatting.GRAY)));
        if (c.nightJob() != null) tip.add(row(c.isNightShift() ? "create_coglings.goggles.day_job" : "create_coglings.goggles.night_job").append(c.nightJob().title().withStyle(ChatFormatting.GRAY)));
        tip.add(row("create_coglings.goggles.status").append(c.doing()));
        if (net.coglings.entity.Advice.on(c) instanceof MutableComponent advice) tip.add(Component.literal("    ").append(advice.withStyle(ChatFormatting.YELLOW)));
        if (net.coglings.CoglingsConfig.BUILD_DAY.get() && Season.isToday(c.buildDay())) tip.add(Component.literal("    ").append(Component.translatable("create_coglings.goggles.build_day").withStyle(ChatFormatting.GOLD)));
        if (c.isFresh()) tip.add(Component.literal("    ").append(Component.translatable("create_coglings.goggles.first_day").withStyle(ChatFormatting.GOLD)));
        if (!c.palName().getString().isEmpty() && net.coglings.CoglingsConfig.WORK_PALS.get()) tip.add(row("create_coglings.goggles.pal").append(c.palName().copy().withStyle(ChatFormatting.WHITE)));
        if (!c.at().getString().isEmpty() && net.coglings.entity.Advice.missing(c) == null) tip.add(row("create_coglings.goggles.at").append(c.at().copy().withStyle(ChatFormatting.WHITE)));
        if (!c.seen().getString().isEmpty()) tip.add(row("create_coglings.goggles.watching").append(c.seen().copy().withStyle(ChatFormatting.WHITE)));
        if (!c.shipName().getString().isEmpty()) tip.add(row("create_coglings.goggles.ship").append(c.shipName().copy().withStyle(ChatFormatting.WHITE)));
        tip.add(row("create_coglings.goggles.spring").append(net.coglings.entity.CoglingStatus.bar(c.wound())));
        for (boolean equipment : new boolean[] {false, true}) {
            MutableComponent names = names(net.coglings.Upgrade.list(c.upgrades()).stream().filter(u -> u.isEquipment() == equipment).toList());
            if (!names.getSiblings().isEmpty()) tip.add(row(equipment ? "create_coglings.goggles.equipment" : "create_coglings.goggles.upgrades").append(names.withStyle(ChatFormatting.DARK_AQUA)));
        }
        if (c.has(net.coglings.Upgrade.TANK)) tip.add(row("create_coglings.goggles.tank").append(c.shownFluid().isEmpty() ? Component.translatable("create_coglings.goggles.empty").withStyle(ChatFormatting.DARK_GRAY)
            : Component.translatable("create_coglings.goggles.share", c.shownFluid().getHoverName(), Math.round(100 * c.tankShare())).withStyle(ChatFormatting.WHITE)));
        if (c.has(net.coglings.Upgrade.BATTERY)) tip.add(row("create_coglings.goggles.battery").append(Component.literal(Math.round(100 * c.batteryShare()) + "%").withStyle(ChatFormatting.WHITE)));
        if (c.has(net.coglings.Upgrade.LAMPS)) tip.add(row("create_coglings.goggles.lights").append(Component.literal(c.lights() + " / " + net.coglings.entity.LampBelt.ROOM).withStyle(c.lights() == 0 ? ChatFormatting.RED : ChatFormatting.WHITE)));
        if (c.throttled() != net.coglings.entity.Throttle.NONE) tip.add(row("create_coglings.goggles.throttle").append(Component.literal(c.throttled() + " / 15").withStyle(c.throttled() == 0 ? ChatFormatting.GRAY : ChatFormatting.WHITE)));
        if (c.has(net.coglings.Upgrade.TOOLBOX)) tip.add(row("create_coglings.goggles.toolbox").append(c.inToolbox().copy().withStyle(ChatFormatting.WHITE)));
        if (net.coglings.entity.Firebox.burns(c)) tip.add(row("create_coglings.goggles.coal").append(Component.literal(c.coal() + " / " + net.coglings.entity.Firebox.ROOM).withStyle(c.coal() == 0 ? ChatFormatting.RED : ChatFormatting.WHITE)).append(c.isSteaming() ? Component.literal("  ").append(Component.translatable("create_coglings.goggles.steaming").withStyle(ChatFormatting.AQUA)) : Component.empty()));
        if (c.has(net.coglings.Upgrade.SCRAP)) tip.add(row("create_coglings.goggles.scrap").append(c.scrapList().isEmpty() ? Component.translatable("create_coglings.goggles.scrap_none").withStyle(ChatFormatting.RED) : c.scrapList().getHoverName().copy().withStyle(ChatFormatting.WHITE)));
        if (c.has(net.coglings.Upgrade.WATER_WHEEL) && net.coglings.entity.Weather.at(c) != net.coglings.entity.Weather.Water.NONE) tip.add(Component.literal("    ").append(Component.translatable("create_coglings.goggles.wheel_turns").withStyle(ChatFormatting.AQUA)));
        if (!c.record().isEmpty()) tip.add(row(c.isPlaying() ? "create_coglings.goggles.playing" : "create_coglings.goggles.record").append(net.coglings.record.Records.title(c.registryAccess(), c.record()).copy().withStyle(c.isPlaying() ? ChatFormatting.LIGHT_PURPLE : ChatFormatting.GRAY)));
        if (c.mood() != null) tip.add(Component.literal("    ").append(c.mood().effect()));
        if (!c.shownItem().isEmpty()) tip.add(row("create_coglings.goggles.carrying").append(c.shownItem().getHoverName().copy().withStyle(ChatFormatting.WHITE)));
        boolean any = false;
        for (net.coglings.card.Job j : net.coglings.card.Job.values()) any |= c.deeds(j) > 0;
        if (any) {
            Minecraft mc = Minecraft.getInstance();
            if (mc.player != null && mc.player.isShiftKeyDown()) {
                tip.add(row("create_coglings.goggles.service"));
                for (net.coglings.card.Job j : net.coglings.card.Job.values()) if (c.deeds(j) > 0) tip.add(Component.literal("      ").append(net.coglings.entity.Service.line(j, c.deeds(j))));
            } else tip.add(Component.literal("    ").append(Component.translatable("create_coglings.goggles.service_hint").withStyle(ChatFormatting.DARK_GRAY)));
        }
        return tip;
    }

    static MutableComponent names(List<net.coglings.Upgrade> l) {
        MutableComponent t = Component.empty();
        for (net.coglings.Upgrade u : l) t.append(t.getSiblings().isEmpty() ? "" : ", ").append(u.item().getDescription());
        return t;
    }

    private static MutableComponent row(String key) {
        return Component.literal("    ").append(Component.translatable(key).withStyle(ChatFormatting.GRAY)).append(" ");
    }
}
