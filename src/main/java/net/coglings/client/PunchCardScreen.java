package net.coglings.client;

import net.coglings.entity.CoglingStatus;
import net.coglings.CoglingsConfig;
import java.util.List;
import net.coglings.Coglings;
import net.coglings.card.Job;
import net.coglings.card.PointMode;
import net.coglings.card.PunchCardMenu;
import net.coglings.card.Trade;
import net.coglings.card.WorkCard;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractButton;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.renderer.Rect2i;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.world.entity.player.Inventory;

public class PunchCardScreen extends AbstractContainerScreen<PunchCardMenu> {
    private Component hint;
    private static final ResourceLocation CARD = Coglings.id("textures/gui/punch_card.png"), INVENTORY = Coglings.id("textures/gui/player_inventory.png");
    private static final int ROW = PunchCardMenu.ROW;
    private static final int INK = 0x4A3426, FAINT = 0x8D6F45;
    private Small less, more, clear, less2, more2, rest, record, here, drop;
    private final List<Switch> switches = new java.util.ArrayList<>();
    private SpeedSlider speed;

    public PunchCardScreen(PunchCardMenu menu, Inventory inv, Component title) {
        super(menu, inv, title);
        imageWidth = 194;
        imageHeight = PunchCardMenu.CARD_HEIGHT + 4 + 100;
        titleLabelX = 9;
        titleLabelY = 7;
        inventoryLabelX = 17;
        inventoryLabelY = PunchCardMenu.CARD_HEIGHT + 4 + 7;
    }

    @Override
    protected void init() {
        super.init();
        if (open == null) open = menu.card().calling().group;
        for (Trade.Group t : Trade.Group.values()) addRenderableWidget(new GroupButton(leftPos + 9 + t.ordinal() * 22, topPos + 19, t));
        for (Trade.Group t : Trade.Group.values()) for (int i = 0; i < t.trades().size(); i++) addRenderableWidget(new TradeButton(leftPos + 10 + i * 19, topPos + 38, t.trades().get(i)));
        less = addRenderableWidget(new Small(leftPos + 10, topPos + ROW + 82, 0, PunchCardMenu.BUTTON_LESS, "less"));
        more = addRenderableWidget(new Small(leftPos + 22, topPos + ROW + 82, 1, PunchCardMenu.BUTTON_MORE, "more"));
        clear = addRenderableWidget(new Small(leftPos + 173, topPos + ROW + 94, 2, PunchCardMenu.BUTTON_CLEAR, "clear"));
        less2 = addRenderableWidget(new Small(leftPos + 10, topPos + ROW + 70, 0, PunchCardMenu.BUTTON_LESS_2, "less"));
        more2 = addRenderableWidget(new Small(leftPos + 22, topPos + ROW + 70, 1, PunchCardMenu.BUTTON_MORE_2, "more"));
        record = addRenderableWidget(new Small(leftPos + 173, topPos + ROW + 70, 5, PunchCardMenu.BUTTON_RECORD, "record"));
        here = addRenderableWidget(new Small(leftPos + 161, topPos + ROW + 70, 7, PunchCardMenu.BUTTON_STOP, "add_stop"));
        drop = addRenderableWidget(new Small(leftPos + 149, topPos + ROW + 70, 2, PunchCardMenu.BUTTON_DROP, "drop_route"));
        here.setTooltip(Tooltip.create(Component.translatable("create_coglings.screen.add_stop.hint")));
        drop.setTooltip(Tooltip.create(Component.translatable("create_coglings.screen.drop_route")));
        speed = addRenderableWidget(new SpeedSlider(leftPos + 10, topPos + ROW + 61, () -> menu.card().speed(), step -> press(PunchCardMenu.BUTTON_SPEED + step)));
        speed.setTooltip(Tooltip.create(Component.translatable("create_coglings.screen.speed_hint", CoglingsConfig.fastestCrank(false))));
        switches.clear();
        for (Switch w : List.of(new Switch(PunchCardMenu.BUTTON_ORDER), new Switch(PunchCardMenu.BUTTON_CORNERS), new Switch(PunchCardMenu.BUTTON_SPARE), new Switch(PunchCardMenu.BUTTON_NIGHT))) switches.add(addRenderableWidget(w));
        rest = addRenderableWidget(new Small(leftPos + 173, topPos + ROW + 82, MORE, -1, "rest"));
        addRenderableWidget(new Help(leftPos + 177, topPos + 5));
        shownClear = null;
        seen = null;
        refresh();
    }

    @Override
    protected void containerTick() {
        super.containerTick();
        speed.tick();
        if (asked != null && --askedFor <= 0) {
            TradeButton b = asked;
            asked = null;
            b.explain();
        }
        refresh();
    }

    /** Where an item can be dropped from a recipe viewer. */
    public Rect2i filterArea() { return new Rect2i(leftPos + 164, topPos + ROW + 43, 18, 18); }

    private void refresh() {
        WorkCard c = menu.card();
        if (shown != c.calling()) { // also when a mark was made meanwhile
            shown = c.calling();
            if (shown.isListed()) open = shown.group;
        }
        for (var w : children()) if (w instanceof TradeButton t) t.show();
        if (!c.equals(seen)) {
            for (var w : children()) if (w instanceof TradeButton t && t != asked) t.explain();
            explainRest(c);
        }
        seen = c;
        int row = 0;
        for (Switch w : switches) {
            w.visible = all && w.fits(c);
            if (w.visible) w.setY(topPos + ROW + 41 + 12 * row++);
        }
        rest.visible = switches.stream().anyMatch(w -> w.fits(c));
        if (!rest.visible) all = false;
        less.visible = more.visible = c.setting() != Job.Setting.NONE && !c.hasCorners();
        clear.visible = !c.isBlank();
        String wipes = c.route().isEmpty() ? "clear" : c.keepsRoute() ? "clear_marks" : "clear_route";
        if (!wipes.equals(shownClear)) clear.setTooltip(Tooltip.create(Component.translatable("create_coglings.screen." + wipes)));
        shownClear = wipes;
        boolean recording = menu.recorded() >= 0;
        if (recording != shownRecording || record.getTooltip() == null) record.setTooltip(Tooltip.create(Component.translatable("create_coglings.screen." + (recording ? "finish.hint" : "record.hint"))));
        shownRecording = recording;
        record.visible = c.job() == Job.ROUTE;
        here.visible = drop.visible = record.visible && recording;
        less2.visible = more2.visible = !all && hasSecondLine(c);
        speed.visible = !all && c.job() == Job.CRANK && SpeedSlider.steps() > 1;
    }

    /** Another job would throw the route away: that takes a second click. */
    private TradeButton asked;
    /** The group whose hats are shown. */
    private Trade.Group open;
    private Trade shown;
    private boolean all;
    private int askedFor;
    private String shownClear;
    private WorkCard seen;

    /** What is switched on can be read without opening the list. */
    private void explainRest(WorkCard c) {
        var t = Component.translatable("create_coglings.screen.rest");
        for (Switch w : switches) if (w.fits(c) && w.isUnusual(c)) t.append("\n").append(Component.translatable("create_coglings.switch." + w.name(c)).append(Component.literal(w.isOn(c) ? "" : " ✗")).withStyle(net.minecraft.ChatFormatting.GOLD));
        rest.setTooltip(Tooltip.create(t));
    }
    private boolean shownRecording;

    /** What the route on this card is like, or what to do for one. */
    private Component route(WorkCard c) {
        if (menu.recorded() >= 0) return Component.translatable("create_coglings.screen.recording", menu.recorded(), menu.stops());
        if (c.route().isEmpty()) return c.calling().needs();
        return !c.points(PointMode.WORK).isEmpty() && !net.coglings.route.Order.isEnough(c) ? Component.empty().append(c.route().summary()).append(". ").append(net.coglings.route.Order.next(c).ask()) : c.route().summary();
    }

    /** Container screens keep dragging to themselves, for spreading items over slots. */
    @Override
    public boolean mouseDragged(double mx, double my, int button, double dx, double dy) {
        return speed.isDragged() ? speed.mouseDragged(mx, my, button, dx, dy) : super.mouseDragged(mx, my, button, dx, dy);
    }

    @Override
    public boolean mouseReleased(double mx, double my, int button) {
        if (button == 0 && speed.isDragged()) { // the container would drop or place the item on the cursor
            setDragging(false);
            return speed.mouseReleased(mx, my, button);
        }
        return super.mouseReleased(mx, my, button);
    }

    /** What the chosen cranking speed means: power, and how long one winding lasts. */
    private void renderSpeed(GuiGraphics g) {
        int rpm = speed.rpm(), s = CoglingsConfig.crankSeconds(rpm), plain = CoglingsConfig.fastestCrank(false);
        boolean full = hasSecondLine(menu.card()); // the signal is set where the warning would be
        g.drawString(font, Component.translatable("create_coglings.screen.crank_power", rpm, CoglingsConfig.crankPower(rpm)), 10, ROW + 42, INK, false);
        if (rpm <= plain || !full) g.drawString(font, s < 0 ? Component.translatable("create_coglings.screen.crank_forever") : Component.translatable("create_coglings.screen.crank_time", s / 60 + ":" + (s % 60 < 10 ? "0" : "") + s % 60), 10, ROW + 51, FAINT, false);
        if (rpm > plain) g.drawString(font, Component.translatable("create_coglings.screen.speed_needs", plain), 10, ROW + (full ? 51 : 72), 0x9A3B1F, false);
    }

    private static boolean hasSecondLine(WorkCard c) { return c.inOrder() || c.job() == Job.HERD && c.trade() != Trade.WRANGLER || c.job() != Job.OPERATE && c.lookout() != null; }

    private static Component signal(WorkCard c) {
        boolean off = c.lookout() != null && c.lookout().isInverted();
        return c.threshold() == 1 ? Component.translatable(off ? "create_coglings.screen.signal_none" : "create_coglings.screen.signal_any") : Component.translatable(off ? "create_coglings.screen.signal_below" : "create_coglings.screen.signal_least", c.threshold());
    }

    @Override
    public void render(GuiGraphics g, int mx, int my, float pt) {
        super.render(g, mx, my, pt);
        renderTooltip(g, mx, my);
        if (hint != null) g.renderTooltip(font, hint, mx, my);
        if (menu.card().takesFilter() && hoveredSlot != null && hoveredSlot.index == 0 && !hoveredSlot.hasItem())
            g.renderTooltip(font, List.of(Component.translatable("create_coglings.screen.filter").getVisualOrderText(), Component.translatable("create_coglings.screen.filter_hint").withColor(0xA0A0A0).getVisualOrderText()), mx, my);
    }

    @Override
    protected void renderBg(GuiGraphics g, float pt, int mx, int my) {
        // one more row than in the picture: a strip of blank card goes in between, in whatever colour it has
        g.blit(CARD, leftPos, topPos, 0, 0, 194, 40);
        g.blit(CARD, leftPos, topPos + 40, 0, 40 - ROW, 194, ROW);
        g.blit(CARD, leftPos, topPos + 40 + ROW, 0, 40, 194, PunchCardMenu.CARD_HEIGHT - ROW - 40);
        g.blit(INVENTORY, leftPos + 9, topPos + PunchCardMenu.CARD_HEIGHT + 4, 0, 0, 176, 100);
        if (menu.card().job() == Job.CRANK) {
            g.blit(CARD, leftPos + 164, topPos + ROW + 43, 140, 43, 18, 18);
            if (!all) speed.renderDial(g, leftPos + 158, topPos + ROW + 42);
        } else if (!menu.card().takesFilter()) g.blit(CARD, leftPos + 164, topPos + ROW + 43, 140, 43, 18, 18); // no filter in this job: a piece of blank card, in whatever colour it has
    }

    @Override
    protected void renderLabels(GuiGraphics g, int mx, int my) {
        WorkCard c = menu.card();
        g.drawString(font, title, titleLabelX, titleLabelY, 0xF4E6C2, false);
        g.drawString(font, playerInventoryTitle, inventoryLabelX, inventoryLabelY, 0x2C2E33, false);
        g.drawString(font, c.calling().title(), 175 - font.width(c.calling().title()), titleLabelY, 0xFFD27F, false);
        int y = ROW + 43;
        boolean second = hasSecondLine(c);
        if (all) y = ROW + 99; // the switches are there instead
        else if (c.job() == Job.CRANK) renderSpeed(g);
        if (!all && c.job() != Job.CRANK) for (FormattedCharSequence line : font.split(c.inOrder() ? Component.translatable("create_coglings.screen.in_order.description") : c.job() == Job.ROUTE ? route(c) : c.calling().needs(), 148)) {
            if (y > ROW + (second ? 61 : 72)) break;
            g.drawString(font, line, 10, y, FAINT, false);
            y += 9;
        }
        Component setting = switch (c.setting()) {
            case RADIUS -> c.hasCorners() ? corners(c) : Component.translatable("create_coglings.screen.radius", 2 * c.radius() + 1, 2 * c.radius() + 1);
            case INTERVAL -> c.trade() == Trade.PAVER ? Component.translatable("create_coglings.screen.road", c.roadWidth()) : c.job() == Job.ROUTE ? Component.translatable("create_coglings.screen.wait", c.interval()) : c.lookout() == null ? Component.translatable("create_coglings.screen.interval", c.interval())
                : c.followsSignal() ? Component.translatable("create_coglings.screen.signal_follow")
                : signal(c);
            case DIRECTION -> Component.translatable(c.reverse() ? "create_coglings.screen.backward" : "create_coglings.screen.forward");
            case NONE -> null;
        };
        if (setting != null) g.drawString(font, setting, c.hasCorners() ? 10 : 36, ROW + 83, INK, false);
        if (second && !all) g.drawString(font, c.inOrder() ? Component.translatable("create_coglings.screen.pause", c.interval()) : c.job() == Job.HERD && c.trade() != Trade.WRANGLER ? Component.translatable("create_coglings.screen.herd", c.herd()) : signal(c), 36, ROW + 71, INK, false);
        int x = 10;
        hint = null;
        if (c.isBlank()) g.drawString(font, Component.translatable("create_coglings.screen.no_points"), x, ROW + 95, FAINT, false);
        else for (PointMode m : PointMode.values()) {
            int n = c.points(m).size();
            boolean lacks = n == 0 && m == c.lacks();
            if (n == 0 && !lacks) continue;
            g.blit(CARD, x, ROW + 95, m.ordinal() * 8, 160, 8, 8);
            Component t = isLegendShort(c) ? Component.literal(String.valueOf(n)) : legend(c, m);
            g.drawString(font, t, x + 11, ROW + 95, lacks ? 0x9A3B1F : INK, false);
            if (isLegendShort(c) && isHovering(x, ROW + 94, 11 + font.width(t), 10, mx, my)) hint = m.title();
            x += 18 + font.width(t);
        }
    }

    private static Component corners(WorkCard c) {
        List<WorkCard.Area> l = c.areas();
        return l.isEmpty() ? Component.translatable("create_coglings.screen.corners_none") : l.size() > 1 ? Component.translatable("create_coglings.screen.corners_many", l.size()) : Component.translatable("create_coglings.screen.radius", l.get(0).wide(), l.get(0).deep());
    }

    private static Component legend(WorkCard c, PointMode m) {
        int n = c.points(m).size();
        return n == 1 && (m == PointMode.WATCH || m == PointMode.POST) ? m.title() : Component.empty().append(m.title()).append(" " + n);
    }

    /** Three kinds of marks don't fit in one line with their names. */
    private boolean isLegendShort(WorkCard c) {
        int sum = 0;
        for (PointMode m : PointMode.values()) if (!c.points(m).isEmpty() || m == c.lacks()) sum += 18 + font.width(legend(c, m));
        return sum > 165;
    }

    private void press(int id) {
        if (minecraft != null && minecraft.gameMode != null) minecraft.gameMode.handleInventoryButtonClick(menu.containerId, id);
    }

    /** One of the departments: a click shows its hats. */
    private class GroupButton extends AbstractButton {
        private final Trade.Group group;
        private final net.minecraft.world.item.ItemStack icon;

        GroupButton(int x, int y, Trade.Group group) {
            super(x, y, 18, 18, group.title());
            this.group = group;
            icon = group.icon();
            setTooltip(Tooltip.create(group.title()));
        }

        @Override public void onPress() {
            open = group;
            refresh();
        }

        @Override
        protected void renderWidget(GuiGraphics g, int mx, int my, float pt) {
            g.blit(CARD, getX(), getY(), (open == group ? 2 : isHoveredOrFocused() ? 1 : 0) * 18, 120, 18, 18);
            g.renderFakeItem(icon, getX() + 1, getY() + 1);
        }

        @Override protected void updateWidgetNarration(NarrationElementOutput out) { defaultButtonNarrationText(out); }
    }

    /** One of the hats of the open group. */
    private class TradeButton extends AbstractButton {
        private final Trade trade;

        TradeButton(int x, int y, Trade trade) {
            super(x, y, 18, 18, trade.title());
            this.trade = trade;
            active = trade.job != null && CoglingsConfig.allows(trade.job);
            explain();
        }

        private void explain() {
            var t = Component.empty().append(trade.title()).append("\n").append(active || trade.job == null ? trade.needs().withStyle(net.minecraft.ChatFormatting.GRAY) : CoglingStatus.FORBIDDEN.text());
            WorkCard c = menu.card();
            if (active && c.withTrade(trade).points().size() < c.points().size()) t.append("\n").append(Component.translatable("create_coglings.screen.wipes_marks").withStyle(net.minecraft.ChatFormatting.GOLD));
            setTooltip(Tooltip.create(t));
        }

        /** Widgets of a closed group are neither drawn nor clicked. */
        void show() { visible = trade.group == open; }

        @Override
        public void onPress() {
            WorkCard c = menu.card();
            if (!c.route().isEmpty() && c.job() != trade.job && asked != this) {
                if (asked != null) asked.explain();
                asked = this;
                askedFor = 80;
                setTooltip(Tooltip.create(Component.translatable("create_coglings.screen.job_wipes_route").withStyle(net.minecraft.ChatFormatting.GOLD)));
                return;
            }
            asked = null;
            all = false; // its description is what matters now
            explain();
            press(PunchCardMenu.BUTTON_TRADE + trade.ordinal());
        }

        @Override
        protected void renderWidget(GuiGraphics g, int mx, int my, float pt) {
            if (trade.job == null) { // no key, only a picture: it is not the card that makes one
                g.renderFakeItem((trade == Trade.CONDUCTOR ? com.simibubi.create.AllItems.SCHEDULE : com.simibubi.create.AllBlocks.STOCK_TICKER).asStack(), getX() + 1, getY() + 1);
                return;
            }
            g.blit(CARD, getX(), getY(), (menu.card().calling() == trade ? 2 : isHoveredOrFocused() ? 1 : 0) * 18, 120, 18, 18);
            TradeHat.icon(g, trade, getX() + 1, getY() + 1);
            if (!active) g.fill(net.minecraft.client.renderer.RenderType.guiOverlay(), getX() + 1, getY() + 1, getX() + 17, getY() + 17, 0x90555A60);
        }

        @Override protected void updateWidgetNarration(NarrationElementOutput out) { defaultButtonNarrationText(out); }
    }

    private static final int MORE = -1;

    /** What is rarely touched: a line with a box to tick, in the list behind the three dots. */
    private class Switch extends AbstractButton {
        private final int id;

        Switch(int id) {
            super(leftPos + 10, topPos + ROW + 41, 150, 11, Component.empty());
            this.id = id;
            visible = false;
        }

        boolean fits(WorkCard c) {
            return switch (id) {
                case PunchCardMenu.BUTTON_CORNERS -> c.canHaveCorners();
                case PunchCardMenu.BUTTON_SPARE, PunchCardMenu.BUTTON_NIGHT -> c.job() != Job.ROUTE;
                default -> c.job() == Job.GATHER || c.job() == Job.HAUL && (c.trade() == null || c.trade() == Trade.HAULER || c.ordered() != c.trade().sorts()) || c.job() == Job.OPERATE && c.lookout() != null || c.job() == Job.HERD && c.trade() != Trade.WRANGLER
                    || c.job() == Job.MAINTAIN && !(c.trade() != null && c.trade().isSpecialist()) || c.job() == Job.ROUTE && c.trade() != Trade.PAVER && PunchCardMenu.mayRunAway();
            };
        }
        /** A mechanic's card notes that it should not rebuild. */
        boolean isOn(WorkCard c) { return id == PunchCardMenu.BUTTON_CORNERS ? c.hasCorners() : id == PunchCardMenu.BUTTON_SPARE ? c.isSpare() : id == PunchCardMenu.BUTTON_NIGHT ? c.isNight() : c.ordered() != (c.job() == Job.MAINTAIN); }
        boolean isUnusual(WorkCard c) { return isOn(c) != (id == PunchCardMenu.BUTTON_ORDER && c.job() == Job.MAINTAIN); }
        String name(WorkCard c) {
            return id == PunchCardMenu.BUTTON_CORNERS ? "corners" : id == PunchCardMenu.BUTTON_SPARE ? "spare" : id == PunchCardMenu.BUTTON_NIGHT ? "night" : switch (c.job()) { case HERD -> "culls"; case MAINTAIN -> "rebuilds"; case ROUTE -> "runs_away"; case OPERATE -> "in_order"; default -> "sorts"; };
        }

        @Override public void onPress() { press(id); }

        @Override
        protected void renderWidget(GuiGraphics g, int mx, int my, float pt) {
            WorkCard c = menu.card();
            Component t = Component.translatable("create_coglings.switch." + name(c));
            if (!t.equals(getMessage())) {
                setMessage(t);
                setTooltip(Tooltip.create(Component.translatable("create_coglings.switch." + name(c) + ".tip")));
            }
            int x = getX(), y = getY() + 1;
            g.fill(x, y, x + 9, y + 9, 0xFF2C2E33);
            g.fill(x + 1, y + 1, x + 8, y + 8, isHoveredOrFocused() ? 0xFFF4E6C2 : 0xFFD9C08C);
            if (isOn(c)) g.fill(x + 2, y + 2, x + 7, y + 7, 0xFFB07A22);
            g.drawString(font, t, x + 13, y + 1, INK, false);
        }

        @Override protected void updateWidgetNarration(NarrationElementOutput out) { defaultButtonNarrationText(out); }
    }

    /** In the title: opens the handbook where it explains the chosen trade. */
    private class Help extends AbstractButton {
        Help(int x, int y) {
            super(x, y, 11, 11, Component.translatable("create_coglings.screen.help"));
            setTooltip(Tooltip.create(getMessage()));
        }

        @Override public void onPress() { net.coglings.client.handbook.HandbookScreen.open(PunchCardScreen.this, menu.card().calling()); }
        @Override protected void renderWidget(GuiGraphics g, int mx, int my, float pt) { g.drawString(font, "?", getX() + 3, getY() + 2, isHoveredOrFocused() ? 0xFFFFFF : 0xFBCC68, false); }
        @Override protected void updateWidgetNarration(NarrationElementOutput out) { defaultButtonNarrationText(out); }
    }

    private class Small extends AbstractButton {
        private final int icon, id;

        Small(int x, int y, int icon, int id, String name) {
            super(x, y, 10, 10, Component.translatable("create_coglings.screen." + name));
            this.icon = icon;
            this.id = id;
        }

        @Override public void onPress() {
            if (icon != MORE) press(id);
            else {
                all = !all;
                refresh();
            }
        }
        private int icon() {
            WorkCard c = menu.card();
            if (icon == 5) return menu.recorded() >= 0 ? 6 : 5;
            return icon;
        }

        @Override protected void renderWidget(GuiGraphics g, int mx, int my, float pt) {
            if (icon == MORE) { // three dots, on a key of the same kind
                g.fill(getX(), getY(), getX() + 10, getY() + 10, 0xFF2C2E33);
                g.fill(getX() + 1, getY() + 1, getX() + 9, getY() + 9, all || switches.stream().anyMatch(w -> w.fits(menu.card()) && w.isUnusual(menu.card())) ? 0xFFC9973A : isHoveredOrFocused() ? 0xFF8B929B : 0xFF6F747A);
                for (int k = 0; k < 3; k++) g.fill(getX() + 2 + 2 * k, getY() + 5, getX() + 3 + 2 * k, getY() + 6, 0xFFF4E6C2);
                return;
            }
            int i = icon(), row = i > 17 ? 1 : 0; g.blit(CARD, getX(), getY(), 60 + (i - 18 * row) * 10, 120 + 40 * row + (isHoveredOrFocused() ? 10 : 0), 10, 10); // eighteen to a row
        }
        @Override protected void updateWidgetNarration(NarrationElementOutput out) { defaultButtonNarrationText(out); }
    }
}
