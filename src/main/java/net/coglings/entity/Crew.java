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

/** What a player can ask about their crew from the chat. The list itself is the {@link Roster}. */
public final class Crew {
    private Crew() {}

    /** /coglings crew: everyone may ask about their own. From the console it is all of them. */
    public static void commands(RegisterCommandsEvent e) {
        e.getDispatcher().register(Commands.literal("coglings").then(Commands.literal("crew").executes(x -> {
            CommandSourceStack src = x.getSource();
            List<Roster.Line> all = Roster.crew(src.getServer(), src.getEntity() instanceof ServerPlayer p ? p.getUUID() : null);
            if (all.isEmpty()) src.sendSuccess(() -> Component.translatable("create_coglings.crew.none"), false);
            for (Roster.Line l : all) src.sendSuccess(l::text, false);
            return all.size();
        })));
    }
}
