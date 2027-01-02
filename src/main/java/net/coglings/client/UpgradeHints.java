package net.coglings.client;

import java.util.List;
import net.coglings.CoglingsConfig;
import net.coglings.Specialty;
import net.coglings.Training;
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

    static void clicked() { quiet = QUIET; }

    static void tick() {
        Minecraft mc = Minecraft.getInstance();
        if (quiet > 0) quiet--;
        if (mc.level == null || mc.player == null || mc.screen != null || mc.player.isSpectator()) return;
        if (!(mc.hitResult instanceof EntityHitResult hit) || !(hit.getEntity() instanceof Cogling c)) return;
        if (quiet > 0 || !CoglingsConfig.CARD_HINTS.get()) return;
        ItemStack held = mc.player.getMainHandItem();
        Upgrade u = Upgrade.of(held);
        MutableComponent hint = u != null ? fitting(c, u, mc.player.isShiftKeyDown()) : held.is(Tags.Items.TOOLS_SHEAR) ? shears(c, mc.player.isShiftKeyDown()) : held.isEmpty() && c.waitsForTalent() > 0 && mc.player.getUUID().equals(c.getOwnerUUID()) ? line("talent", ChatFormatting.GOLD) : null;
        if (hint != null) mc.gui.setOverlayMessage(hint, false);
    }

    private static MutableComponent fitting(Cogling c, Upgrade u, boolean sneaks) {
        if (c.slots() == 0) return line("off", ChatFormatting.GRAY);
        if (c.has(u)) return line("has", ChatFormatting.GRAY);
        List<Upgrade> out = u.replaces(c.upgrades());
        if (u.rival() != null && u.rival().isIn(u.insteadOf(out, c.upgrades()))) return line("one_pack", ChatFormatting.GOLD, u.rival().item().getDescription());
        int used = Upgrade.used(c.upgrades());
        if (!u.fitsBeside(c.upgrades(), c.slots())) return line("full", ChatFormatting.GOLD, last(c).item().getDescription());
        if (!out.isEmpty() && Specialty.of(out.get(0)) != null && !sneaks && loses(c)) return loss(c, out.get(0));
        if (Specialty.of(u) instanceof Specialty s) {
            if (!s.serves(c.trade()) && s.trades.equals(List.of(net.coglings.card.Trade.PORTER))) return line("for_porter", ChatFormatting.GOLD);
            if (!s.serves(c.trade())) return line("only_for", ChatFormatting.GOLD, s.trades.get(0).title());
            return out.isEmpty() ? line("becomes", ChatFormatting.GREEN, s.calling(c.trade())) : line("becomes_for", ChatFormatting.GREEN, s.calling(c.trade()), out.get(0).item().getDescription());
        }
        if (u.isTuned() && !net.minecraft.client.Minecraft.getInstance().player.getMainHandItem().has(net.coglings.ModRegistry.CHANNEL.get())) return Component.translatable("create_coglings.antenna.untuned").withStyle(ChatFormatting.GOLD);
        MutableComponent no = idle(c, u);
        if (no != null) return no;
        if (!out.isEmpty()) return line(c.wound() * CoglingsConfig.spring(c.upgrades()) > CoglingsConfig.spring(u.insteadOf(out, c.upgrades())) ? "swaps_spring" : "swaps", ChatFormatting.GREEN, out.get(0).item().getDescription());
        if (u == Upgrade.CASING) return line("casing", ChatFormatting.GREEN);
        return Upgrade.used(u.addTo(c.upgrades())) == used ? line("equipment", ChatFormatting.GREEN) : line("fits", ChatFormatting.GREEN, used, c.slots());
    }

    /** Only where it is certain that it would do nothing, whatever this one is at. */
    private static MutableComponent idle(Cogling c, Upgrade u) {
        Job job = c.shownJob(), other = c.otherJob();
        if (job == null || c.trade() == null || c.nightJob() != null) return null;
        List<Job> use = switch (u) {
            case SPEEDOMETER -> List.of(Job.CRANK);
            case KIT -> List.of(Job.HAUL);
            case TANK -> List.of(Job.HAUL, Job.HERD);
            case BATTERY -> List.of(Job.MAINTAIN);
            case FURNACE, PRECISION_FURNACE, PRESS, SCRAP -> List.of(Job.HAUL, Job.GATHER, Job.HARVEST, Job.HERD, Job.FISH);
            case MAGNET, PRECISION_MAGNET -> List.of(Job.GATHER, Job.HARVEST, Job.HERD);
            case LAMPS -> List.of(Job.GUARD, Job.ROUTE);
            case POUCH -> List.of(Job.HAUL, Job.GATHER, Job.HARVEST, Job.HERD, Job.FISH, Job.MAINTAIN);
            case PRECISION_POUCH -> List.of(Job.HAUL, Job.GATHER, Job.HARVEST, Job.HERD, Job.FISH, Job.MAINTAIN, Job.GUARD);
            case EXTENDO -> List.of(Job.OPERATE, Job.HARVEST, Job.MAINTAIN, Job.ROUTE);
            case ARM, PRECISION_ARM -> List.of(Job.HAUL, Job.GATHER, Job.HARVEST, Job.HERD, Job.FISH, Job.MAINTAIN);
            default -> List.of(job);
        };
        return use.contains(job) || other != null && use.contains(other) ? null : line("idle", ChatFormatting.GOLD, c.trade().title());
    }

    private static MutableComponent shears(Cogling c, boolean sneaks) {
        if (c.upgrades() == 0) return null;
        Upgrade last = last(c);
        Component name = last.item().getDescription();
        if (!sneaks && (c.shownJob() == Job.HERD || c.otherJob() == Job.HERD) && !c.tool().is(Tags.Items.TOOLS_SHEAR)) return line("herder", ChatFormatting.GRAY, name);
        if (Specialty.of(last) != null && !sneaks && loses(c)) return loss(c, last);
        if (last == Upgrade.CASING && Upgrade.holdsMore(c.upgrades())) return line("casing_holds", ChatFormatting.GOLD, name);
        boolean full = last.plain() == Upgrade.TANK && !c.shownFluid().isEmpty() || last.plain() == Upgrade.BATTERY && c.batteryShare() > 0;
        return full ? line(sneaks ? "spill" : "not_empty", ChatFormatting.GOLD, name) : line("shears", ChatFormatting.GRAY, name);
    }

    private static boolean loses(Cogling c) { return c.training().matters(); }
    private static MutableComponent loss(Cogling c, Upgrade u) { return line("loses", ChatFormatting.GOLD, u.item().getDescription(), c.training().loss()); }

    private static Upgrade last(Cogling c) {
        List<Upgrade> l = Upgrade.list(c.upgrades());
        return l.get(l.size() - 1);
    }

    private static MutableComponent line(String key, ChatFormatting colour, Object... with) { return Component.translatable("create_coglings.upgrade_hint." + key, with).withStyle(colour); }
}
