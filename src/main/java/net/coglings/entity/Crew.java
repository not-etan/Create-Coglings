package net.coglings.entity;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import javax.annotation.Nullable;
import net.coglings.ModRegistry;
import net.coglings.card.Job;
import net.minecraft.ChatFormatting;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.event.RegisterCommandsEvent;

/** Everyone who works for one player, wherever the world is loaded: who they are, what they do, how they are, and where. */
public final class Crew {
    private Crew() {}

    /** One of the crew at one moment. */
    public record Hand(Cogling who, Component name, @Nullable Job job, CoglingStatus status, Component at, float wound, BlockPos pos, ServerLevel level) {
        static Hand of(Cogling c) {
            return new Hand(c, c.getDisplayName(), c.shownJob(), c.status(), c.at(), c.wound(), c.blockPosition(), (ServerLevel) c.level());
        }

        /** Something is wrong that it can't put right itself. */
        public boolean needsHelp() {
            return switch (status) { case UNWOUND, BLOCKED, UNREACHABLE, ADRIFT, UNFIT, STUCK, FORBIDDEN, GONE, WAITING, DRY, NO_ROD -> true; default -> false; };
        }

        public MutableComponent line() {
            MutableComponent line = Component.empty().append(name.copy().withStyle(ChatFormatting.WHITE)).append(" · ").append(job == null ? Component.translatable("create_coglings.crew.no_job") : job.title()).append(" · ").append(status.text());
            if (!at.getString().isEmpty() && status != CoglingStatus.UNWOUND) line.append(Component.literal(" (").append(at).append(")"));
            return line.append(" · " + Math.round(100 * wound) + "% · ").append(Component.translatable("create_coglings.crew.at", pos.getX(), pos.getY(), pos.getZ())).withStyle(ChatFormatting.GRAY);
        }
    }

    /** @param owner null for everybody's */
    public static List<Hand> of(MinecraftServer server, @Nullable UUID owner) {
        List<Hand> all = new ArrayList<>();
        for (ServerLevel level : server.getAllLevels()) for (Cogling c : level.getEntities(ModRegistry.COGLING.get(), c -> c.isAlive() && (owner == null || owner.equals(c.getOwnerUUID())))) all.add(Hand.of(c));
        all.sort(java.util.Comparator.comparing((Hand h) -> !h.needsHelp()).thenComparing(h -> h.name().getString()));
        return all;
    }

    /** /coglings crew: everyone may ask about their own. From the console it is all of them. */
    public static void commands(RegisterCommandsEvent e) {
        e.getDispatcher().register(Commands.literal("coglings").then(Commands.literal("crew").executes(x -> {
            CommandSourceStack src = x.getSource();
            List<Hand> all = of(src.getServer(), src.getEntity() instanceof ServerPlayer p ? p.getUUID() : null);
            if (all.isEmpty()) src.sendSuccess(() -> Component.translatable("create_coglings.crew.none"), false);
            for (Hand h : all) src.sendSuccess(h::line, false);
            return all.size();
        })));
    }
}
