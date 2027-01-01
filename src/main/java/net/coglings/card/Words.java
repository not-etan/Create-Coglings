package net.coglings.card;

import java.util.List;
import javax.annotation.Nullable;
import net.coglings.machine.Dial;
import net.coglings.machine.Dials;
import net.coglings.machine.Hatch;
import net.coglings.machine.Setting;
import net.coglings.route.Order;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.world.level.Level;

/** What a card has learned about a block, in words. */
public final class Words {
    private Words() {}

    public static Component name(@Nullable Level level, WorkPoint p) {
        if (level != null && level.isLoaded(p.pos()) && p.isHere(level) && !level.getBlockState(p.pos()).isAir()) {
            Component name = level.getBlockState(p.pos()).getBlock().getName();
            return Hatch.at(level, p.pos()) instanceof Hatch h && !level.getBlockState(h.behind()).isAir() ? Component.translatable("create_coglings.card.hatch", name, level.getBlockState(h.behind()).getBlock().getName()) : name;
        }
        return p.block().map(b -> (Component) b.getName()).orElseGet(() -> Component.literal(p.pos().toShortString()));
    }

    /** "Throttle Lever: 9, then 0". The level may be null; then the numbers have to do. */
    public static MutableComponent about(@Nullable Level level, WorkCard card, WorkPoint p) {
        if (level != null && card.dimension().isPresent() && card.dimension().get() != level.dimension()) level = null; // something else is at that place here
        Component name = name(level, p);
        if (p.mode() == PointMode.WATCH) {
            boolean step = card.inOrder() && !p.equals(card.lookout());
            return Component.translatable("create_coglings.card." + (step ? "wait" : card.job() == Job.OPERATE ? "watch" : "while") + (p.isInverted() ? "_off" : ""), name);
        }
        if (p.mode() == PointMode.POST) return Component.translatable("create_coglings.card.seat", name);
        if (p.mode() == PointMode.WORK && card.job() == Job.ROUTE) {
            MutableComponent all = Component.empty().append(name);
            Dial dial = level != null && level.isLoaded(p.pos()) && p.isHere(level) && !p.settings().isEmpty() ? Dials.of(level, p.pos(), p.settings().get(0)) : null;
            boolean first = true;
            for (Order o : Order.values()) if (p.order(o.ordinal()) instanceof Setting s) {
                all.append(first ? ": " : ", ").append(o.title()).append(" = ").append(setting(level, dial, p, s));
                first = false;
            }
            return all;
        }
        if (p.mode() == PointMode.WORK && card.sorts() && level != null && level.isLoaded(p.pos()) && net.coglings.order.Cookbook.Bench.at(level, p.pos()) == null) return Component.translatable("create_coglings.card.marked.table", name);
        if (p.amount() > 0) return Component.translatable("create_coglings.card.amount." + p.mode().getSerializedName(), name, p.amount());
        if (p.mode() != PointMode.WORK || card.job() != Job.OPERATE) return Component.translatable("create_coglings.card.marked." + p.mode().getSerializedName(), name);
        List<Setting> s = p.settings();
        if (s.isEmpty()) return Component.translatable("create_coglings.card.press", name);
        Dial dial = level != null && level.isLoaded(p.pos()) && p.isHere(level) ? Dials.of(level, p.pos(), s.get(0)) : null;
        if (dial != null && dial.isTurn()) return Component.translatable(s.size() > 1 ? "create_coglings.card.turn_back" : "create_coglings.card.turn", name);
        if (dial != null) name = dial.name(level, p.pos(), p.side(), s.get(0));
        Component first = setting(level, dial, p, s.get(0));
        if (s.size() == 1) return Component.translatable("create_coglings.card.set", name, first);
        Component second = setting(level, dial, p, s.get(1));
        return Component.translatable(card.lookout() == null ? "create_coglings.card.set_second" : card.lookout().isInverted() ? "create_coglings.card.set_signal_off" : "create_coglings.card.set_signal", name, first, second);
    }

    private static Component setting(@Nullable Level level, @Nullable Dial dial, WorkPoint p, Setting s) {
        return dial == null || level == null ? Component.literal(Integer.toString(s.value())) : dial.describe(level, p.pos(), p.side(), s);
    }
}
