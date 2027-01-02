package net.coglings.entity;

import javax.annotation.Nullable;
import net.coglings.Coglings;
import net.coglings.CoglingsConfig;
import net.coglings.Upgrade;
import net.coglings.card.Job;
import net.coglings.card.PointMode;
import net.coglings.card.WorkCard;
import net.coglings.card.WorkPoint;
import net.coglings.card.Words;
import net.coglings.entity.job.FishJob;
import net.minecraft.ChatFormatting;
import net.minecraft.advancements.AdvancementHolder;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;

/** What to do next, in words: for whoever wonders why a Cogling stands still, and for those who have never put one to work. */
public final class Advice {
    private Advice() {}

    /** What helps against the state it is in, for goggles and the like. Null when nothing is wrong. Works on both sides. */
    @Nullable
    public static MutableComponent on(Cogling c) {
        if (c.onDuty()) return null;
        return switch (c.status()) {
            case UNREACHABLE -> c.has(Upgrade.LENS) ? line("unreachable", c.workRange()) : line("unreachable.lens", c.workRange(), CoglingsConfig.workRange(true), Upgrade.LENS.item().getDescription());
            case UNFIT -> missing(c) instanceof Object part ? line("fit", part) : line("unfit");
            case UNWOUND, PAUSED, IDLE, BLOCKED, GONE, DRY, NO_ROD, WAITING, LEFT_BEHIND -> line(c.status().name().toLowerCase(java.util.Locale.ROOT));
            default -> null;
        };
    }

    /** What it says it can't work without, or null. */
    @Nullable
    public static Object missing(Cogling c) { return c.status() == CoglingStatus.UNFIT ? Upgrade.missing(c.at()) : null; }

    static MutableComponent fit(Upgrade u) { return line("fit", u.item().getDescription()); }

    /** Why it won't start on the card it has just been given, or null if it will. Only what can be told at once. */
    @Nullable
    static MutableComponent onNewJob(Cogling c) {
        if (c.tension() <= 0) return line("wind_first");
        if (c.isPaused()) return line("paused");
        WorkCard card = c.workCard();
        if (c.lacks(card) instanceof Upgrade u) return fit(u);
        if (card.job() == Job.FISH && !FishJob.isRod(c.tool()) && card.points(PointMode.DEPOSIT).isEmpty()) return line("no_rod"); // there can be one in the chest
        if (card.job() != Job.ROUTE) for (WorkPoint p : card.points())
            if (p.mode() != PointMode.WATCH && p.isHere(c.level()) && !c.inWorkRange(p.pos())) return c.has(Upgrade.LENS) ? line("too_far", Words.name(c.level(), p), c.workRange()) : line("too_far.lens", Words.name(c.level(), p), c.workRange(), CoglingsConfig.workRange(true), Upgrade.LENS.item().getDescription());
        return null;
    }

    /** Whether this player still has to see a Cogling of theirs do something. From then on nobody tells them the next step any more. */
    public static boolean isNew(@Nullable Player player) {
        if (!(player instanceof ServerPlayer p) || p.getServer() == null) return false;
        AdvancementHolder a = p.getServer().getAdvancements().get(Coglings.id("first_job"));
        return a != null && !p.getAdvancements().getOrStartProgress(a).isDone();
    }

    public static MutableComponent line(String key, Object... with) { return Component.translatable("create_coglings.advice." + key, with); }

    /** Behind something that was said: in a new sentence and another colour. */
    static MutableComponent behind(MutableComponent said, @Nullable MutableComponent advice) {
        return advice == null ? said : said.append(". ").append(advice.withStyle(ChatFormatting.GOLD));
    }
}
