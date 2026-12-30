package net.coglings.machine;

import net.coglings.api.CoglingGauge;
import org.antarcticgardens.cna.config.CNAConfig;
import org.antarcticgardens.cna.content.heat.HeatBlockEntity;
import org.antarcticgardens.cna.content.nuclear.reactor.rod.ReactorRodBlockEntity;

/** Create: New Age's heat as a signal, for every block that holds any (reactor rods, heat pipes, vents, stirling engines). 15 means it is at its limit. */
record HeatGauge(HeatBlockEntity be) implements CoglingGauge {
    @Override public int read() { return CoglingGauge.of(be.getHeat(), limit()); }

    /** A reactor rod blows up long before it is as hot as it says it can get. */
    private double limit() {
        double m = CNAConfig.getServer().overheatingMultiplier.get();
        return (be instanceof ReactorRodBlockEntity ? 16000 : be.maxHeat()) * (m > 0 ? m : 1);
    }
}
