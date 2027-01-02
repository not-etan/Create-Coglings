package net.coglings.client;

import java.util.List;
import net.coglings.CoglingsConfig;
import net.coglings.Upgrade;
import net.coglings.card.Job;
import net.coglings.entity.Cogling;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.EntityHitResult;
import net.neoforged.neoforge.common.Tags;

/** With an upgrade or Shears in the hand: what a click on this Cogling would do, and how much room there is. */
final class UpgradeHints {
    private UpgradeHints() {}

    /** After a click the answer is read first. */
    private static final int QUIET = 50;
    private static int quiet;

    static void tick() {
        Minecraft mc = Minecraft.getInstance();
        if (quiet > 0) quiet--;
        if (mc.level == null || mc.player == null || mc.screen != null || mc.player.isSpectator()) return;
        if (!(mc.hitResult instanceof EntityHitResult hit) || !(hit.getEntity() instanceof Cogling c)) return;
        if (mc.options.keyUse.isDown()) quiet = QUIET;
        if (quiet > 0 || !CoglingsConfig.CARD_HINTS.get()) return;
        ItemStack held = mc.player.getMainHandItem();
        Upgrade u = Upgrade.of(held);
        MutableComponent hint = u != null ? fitting(c, u) : held.is(Tags.Items.TOOLS_SHEAR) ? shears(c, mc.player.isShiftKeyDown()) : null;
        if (hint != null) mc.player.displayClientMessage(hint, true);
    }

    private static MutableComponent fitting(Cogling c, Upgrade u) {
        if (c.slots() == 0) return line("off", ChatFormatting.GRAY);
        if (c.has(u)) return line("has", ChatFormatting.GRAY);
        if (u.rival() != null && c.has(u.rival())) return line("one_pack", ChatFormatting.GOLD, u.rival().item().getDescription());
        int used = Upgrade.used(c.upgrades());
        if (!u.fitsBeside(c.upgrades(), c.slots())) return line("full", ChatFormatting.GOLD, last(c).item().getDescription());
        MutableComponent no = idle(c, u);
        if (no != null) return no;
        return Upgrade.used(u.addTo(c.upgrades())) == used ? line("equipment", ChatFormatting.GREEN) : line("fits", ChatFormatting.GREEN, used, c.slots());
    }

    /** Only where it is certain that it would do nothing, whatever this one is at. */
    private static MutableComponent idle(Cogling c, Upgrade u) {
        Job job = c.shownJob(), other = c.otherJob();
        if (job == null || c.trade() == null) return null;
        List<Job> use = switch (u) {
            case SPEEDOMETER -> List.of(Job.CRANK);
            case KIT -> List.of(Job.HAUL);
            case TANK -> List.of(Job.HAUL, Job.HERD);
            case BATTERY -> List.of(Job.MAINTAIN);
            default -> List.of(job);
        };
        return use.contains(job) || other != null && use.contains(other) ? null : line("idle", ChatFormatting.GOLD, c.trade().title());
    }

    private static MutableComponent shears(Cogling c, boolean sneaks) {
        if (c.upgrades() == 0) return null;
        Upgrade last = last(c);
        Component name = last.item().getDescription();
        if (!sneaks && c.shownJob() == Job.HERD && !c.tool().is(Tags.Items.TOOLS_SHEAR)) return line("herder", ChatFormatting.GRAY, name);
        boolean full = last == Upgrade.TANK && !c.shownFluid().isEmpty() || last == Upgrade.BATTERY && c.batteryShare() > 0;
        return full ? line(sneaks ? "spill" : "not_empty", ChatFormatting.GOLD, name) : line("shears", ChatFormatting.GRAY, name);
    }

    private static Upgrade last(Cogling c) {
        List<Upgrade> l = Upgrade.list(c.upgrades());
        return l.get(l.size() - 1);
    }

    private static MutableComponent line(String key, ChatFormatting colour, Object... with) { return Component.translatable("create_coglings.upgrade_hint." + key, with).withStyle(colour); }
}
