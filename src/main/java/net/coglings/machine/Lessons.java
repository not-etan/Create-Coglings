package net.coglings.machine;

import net.minecraft.server.level.ServerPlayer;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

/** Notices what a player's own click changes, so that the card knows what is meant when they mark the block next. */
public final class Lessons {
    private Lessons() {}

    public static void listen(IEventBus bus) {
        bus.addListener(EventPriority.HIGHEST, (PlayerInteractEvent.RightClickBlock e) -> { if (e.getEntity() instanceof ServerPlayer p && !(p instanceof FakePlayer)) StateDial.before(p, e.getPos()); });
        bus.addListener((PlayerTickEvent.Post e) -> { if (e.getEntity() instanceof ServerPlayer p) {
            StateDial.after(p);
            HighSeas.watch(p);
        } });
        bus.addListener((PlayerEvent.PlayerLoggedOutEvent e) -> {
            StateDial.forget(e.getEntity().getUUID());
            HighSeas.forget(e.getEntity().getUUID());
        });
    }
}
