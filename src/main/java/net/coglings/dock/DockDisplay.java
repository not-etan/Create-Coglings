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
        if (stats.maxRows() > 1) crew(dock).stream().limit(stats.maxRows() - 1)
            .forEach(c -> l.add(Component.translatable("create_coglings.display.cogling", c.getDisplayName().getString(), Math.round(100 * c.wound()), c.status().text())));
        return l;
    }

    /** Measured in the world: a ship's crew is around its dock wherever the ship is. */
    private static List<Cogling> crew(WindingDockBlockEntity dock) {
        var at = net.coglings.ships.Ships.centre(dock.getLevel(), dock.getBlockPos());
        List<Cogling> l = new ArrayList<>(dock.getLevel().getEntitiesOfClass(Cogling.class, AABB.ofSize(at, 2 * RANGE, 2 * RANGE, 2 * RANGE), Cogling::isAlive));
        l.sort(java.util.Comparator.comparingDouble(Cogling::wound));
        return l;
    }

    @Override public int getPassiveRefreshTicks() { return 100; }
}
