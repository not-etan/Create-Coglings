package net.coglings.dock;

import com.simibubi.create.api.behaviour.display.DisplaySource;
import com.simibubi.create.content.redstone.displayLink.DisplayLinkContext;
import com.simibubi.create.content.redstone.displayLink.target.DisplayTargetStats;
import java.util.ArrayList;
import java.util.List;
import net.coglings.entity.Cogling;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.world.phys.AABB;

/** A Display Link on a dock: the spring of the dock, then the crew around it, those with the least wound spring first. */
public class DockDisplay extends DisplaySource {
    private static final double RANGE = 24;

    @Override
    public List<MutableComponent> provideText(DisplayLinkContext ctx, DisplayTargetStats stats) {
        if (!(ctx.getSourceBlockEntity() instanceof WindingDockBlockEntity dock)) return List.of();
        List<MutableComponent> l = new ArrayList<>();
        l.add(Component.translatable("create_coglings.display.dock", Math.round(100 * dock.share())));
        List<Cogling> crew = crew(dock);
        if (stats.maxRows() > 1) crew.stream().limit(stats.maxRows() - 1)
            .forEach(c -> l.add(Component.translatable("create_coglings.display.cogling", c.getDisplayName().getString(), Math.round(100 * c.wound()), c.status().text())));
        // with a row to spare: whoever of them has earned the most pins, and the longest record among those
        if (stats.maxRows() > l.size()) crew.stream().filter(c -> merit(c) > 0).max(java.util.Comparator.comparingLong(DockDisplay::merit))
            .ifPresent(c -> l.add(Component.translatable("create_coglings.display.best", c.getDisplayName().getString())));
        return l;
    }

    /** Measured in the world: a ship's crew is around its dock wherever the ship is. */
    public static List<Cogling> crew(WindingDockBlockEntity dock) {
        var at = net.coglings.ships.Ships.centre(dock.getLevel(), dock.getBlockPos());
        List<Cogling> l = new ArrayList<>(dock.getLevel().getEntitiesOfClass(Cogling.class, AABB.ofSize(at, 2 * RANGE, 2 * RANGE, 2 * RANGE), Cogling::isAlive));
        l.sort(java.util.Comparator.comparingDouble(Cogling::wound));
        return l;
    }

    /** Pins first, then how far along it is to the next one: jobs count in very different numbers, so the numbers themselves say little. */
    private static long merit(Cogling c) {
        long pins = 0, most = 0;
        for (net.coglings.card.Job j : net.coglings.card.Job.values()) {
            long n = c.service().of(j);
            pins += net.coglings.entity.Service.grade(j, n);
            int next = net.coglings.entity.Service.next(j, n);
            most = Math.max(most, next == 0 ? 999 : 1000 * n / next);
        }
        return pins * 1000 + Math.min(999, most);
    }

    @Override public int getPassiveRefreshTicks() { return 100; }
}
