package net.coglings.entity.job;

import com.simibubi.create.content.logistics.filter.FilterItemStack;
import java.util.List;
import javax.annotation.Nullable;
import net.coglings.CoglingsConfig;
import net.coglings.Specialty;
import net.coglings.Talent;
import net.coglings.card.PointMode;
import net.coglings.card.WorkCard;
import net.coglings.card.WorkPoint;
import net.coglings.entity.Cogling;
import net.coglings.entity.Flow;
import net.coglings.ships.Ships;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;

/** A Hose Reel on a route: at a stop it empties its tank into what is marked for that, and then fills it again. Whoever walks a route doesn't leave it, so only what stands beside the stop counts, or what the hose reaches. */
final class Kegs {
    private static final int TIME = 80, NEAR = 4;
    private final Cogling c;
    private final FilterItemStack filter;
    private final List<WorkPoint> sources, deposits;
    private int beat;

    Kegs(Cogling c, WorkCard card) {
        this.c = c;
        filter = CardFilter.of(card);
        sources = card.points(PointMode.TAKE);
        deposits = card.points(PointMode.DEPOSIT);
    }

    private double range() { return c.knows(Talent.HOSE) ? CoglingsConfig.TOSS.get() + 2 : NEAR; }

    @Nullable
    private Flow flow(WorkPoint p, boolean out) {
        if (!((ServerLevel) c.level()).isPositionEntityTicking(p.pos()) || !p.isHere(c.level()) || Ships.centre(c.level(), p.pos()).distanceToSqr(c.position().add(0, 0.5, 0)) > range() * range()) return null;
        IFluidHandler h = out ? Flow.source(c.level(), p.pos(), p.side()) : Flow.fluids(c.level(), p.pos(), p.side());
        return h == null ? null : new Flow.Fluid(h, f -> filter.test(c.level(), f));
    }

    /** One tick at a stop. True as long as something flows, one way after the other. @param unloading first out, then in, like everything else on a route */
    boolean pour(boolean unloading) {
        if (!c.is(Specialty.HOSE_REEL)) return false;
        int most = Math.max(1, c.packs().tank().getCapacity() * (c.knows(Talent.STRONG_PUMP) ? 2 : 1) / TIME);
        boolean any = false;
        for (WorkPoint p : unloading ? deposits : sources) {
            Flow f = flow(p, !unloading);
            if (f == null) continue;
            int there = far(p) > NEAR ? Math.max(1, most / 3) : most, moved = 0;
            if (unloading ? f.room(c.packs()) > 0 : f.available(c.packs()) > 0) moved = unloading ? f.give(c.packs(), there) : f.take(c.packs(), there);
            if (moved <= 0) continue;
            any = true;
            Hose.show(c, p, !unloading, beat);
            if (!c.knows(Talent.WIDE_NOZZLE)) break;
        }
        if (!any) return false;
        if (beat++ % 10 == 0) tell();
        return true;
    }

    private double far(WorkPoint p) { return Math.sqrt(Ships.centre(c.level(), p.pos()).distanceToSqr(c.position().add(0, 0.5, 0))); }

    private void tell() {
        FluidStack f = c.packs().tank().getFluid();
        if (!f.isEmpty()) c.setAt(Component.translatable("create_coglings.goggles.fluid", f.getHoverName(), f.getAmount(), c.packs().tank().getCapacity()));
    }
}
