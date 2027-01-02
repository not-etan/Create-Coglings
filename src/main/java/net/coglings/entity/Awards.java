package net.coglings.entity;

import java.util.UUID;
import javax.annotation.Nullable;
import net.coglings.Coglings;
import net.minecraft.advancements.AdvancementHolder;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;

/** Advancements for things that only a Cogling knows it has done. They go to whoever placed it. */
final class Awards {
    private Awards() {}

    static void give(ServerLevel level, @Nullable UUID owner, String name) {
        ServerPlayer p = owner == null ? null : level.getServer().getPlayerList().getPlayer(owner);
        AdvancementHolder a = p == null ? null : level.getServer().getAdvancements().get(Coglings.id(name));
        if (a != null) for (String c : p.getAdvancements().getOrStartProgress(a).getRemainingCriteria()) p.getAdvancements().award(a, c); // nothing is left the second time
    }
}
