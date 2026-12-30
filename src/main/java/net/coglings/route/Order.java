package net.coglings.route;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import javax.annotation.Nullable;
import net.coglings.card.PointMode;
import net.coglings.card.WorkCard;
import net.coglings.card.WorkPoint;
import net.coglings.machine.Setting;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;

/** What a pilot has to be able to do with a ship. A card is shown how, one after the other. The last three, for the height, are optional. */
public enum Order {
    AHEAD(0), STOP(0), LEFT(1), STRAIGHT(1), RIGHT(1), UP(2), LEVEL(2), DOWN(2);

    public static final int NEEDED = 5, AXES = 3;
    /** Speed, course and height: of each, one order holds at a time. */
    public final int axis;

    Order(int axis) { this.axis = axis; }

    /** How it is done on this ship. */
    public record Way(Order order, WorkPoint at, Setting to) {}

    /** The one of its kind that changes nothing. */
    public Order rest() { return axis == 0 ? STOP : axis == 1 ? STRAIGHT : LEVEL; }
    public boolean isRest() { return rest() == this; }

    @Nullable
    public Way on(WorkCard card) {
        for (WorkPoint p : card.points(PointMode.WORK)) if (p.order(ordinal()) instanceof Setting s) return new Way(this, p, s);
        return null;
    }

    public static List<Way> all(WorkCard card) {
        List<Way> l = new ArrayList<>();
        for (Order o : values()) if (o.on(card) instanceof Way w) l.add(w);
        return l;
    }

    /** What the card has to be shown next; null when it knows everything. */
    @Nullable
    public static Order next(WorkCard card) {
        for (Order o : values()) if (o.on(card) == null) return o;
        return null;
    }

    /** Whether a pilot can set off with this. */
    public static boolean isEnough(WorkCard card) { return next(card) == null || next(card).ordinal() >= NEEDED; }

    public MutableComponent title() { return Component.translatable("create_coglings.order." + name().toLowerCase(Locale.ROOT)); }
    /** What a player should do to show it. */
    public MutableComponent ask() { return Component.translatable("create_coglings.order." + name().toLowerCase(Locale.ROOT) + ".show"); }
}
