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
    private Small less, more, clear, less2, more2, rest, order, record, here, drop, spare, foot, corners;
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
        order = addRenderableWidget(new Small(leftPos + 173, topPos + ROW + 82, 3, PunchCardMenu.BUTTON_ORDER, "in_order"));
        record = addRenderableWidget(new Small(leftPos + 173, topPos + ROW + 70, 5, PunchCardMenu.BUTTON_RECORD, "record"));
        here = addRenderableWidget(new Small(leftPos + 161, topPos + ROW + 70, 7, PunchCardMenu.BUTTON_STOP, "add_stop"));
        drop = addRenderableWidget(new Small(leftPos + 149, topPos + ROW + 70, 2, PunchCardMenu.BUTTON_DROP, "drop_route"));
        here.setTooltip(Tooltip.create(Component.translatable("create_coglings.screen.add_stop.hint")));
        drop.setTooltip(Tooltip.create(Component.translatable("create_coglings.screen.drop_route")));
        speed = addRenderableWidget(new SpeedSlider(leftPos + 10, topPos + ROW + 61, () -> menu.card().speed(), step -> press(PunchCardMenu.BUTTON_SPEED + step)));
        speed.setTooltip(Tooltip.create(Component.translatable("create_coglings.screen.speed_hint", CoglingsConfig.fastestCrank(false))));
        spare = addRenderableWidget(new Small(leftPos + 161, topPos + ROW + 94, 14, PunchCardMenu.BUTTON_SPARE, "spare"));
        foot = addRenderableWidget(new Small(leftPos + 161, topPos + ROW + 82, 16, PunchCardMenu.BUTTON_FOOT, "on_foot"));
        corners = addRenderableWidget(new Small(leftPos + 173, topPos + ROW + 70, 20, PunchCardMenu.BUTTON_CORNERS, "corners"));
        rest = addRenderableWidget(new Small(leftPos + 161, topPos + ROW + 82, MORE, -1, "rest"));
        rest.setTooltip(Tooltip.create(Component.translatable("create_coglings.screen.rest")));
        shownOrder = shownSpare = shownFoot = shownCorners = null;
        shownClear = null;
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
            open = shown.group;
        }
        for (var w : children()) if (w instanceof TradeButton t) t.show();
        less.visible = more.visible = c.job().setting != Job.Setting.NONE && !c.hasCorners();
        clear.visible = !c.isBlank();
        String wipes = c.route().isEmpty() ? "clear" : c.keepsRoute() ? "clear_marks" : "clear_route";
        if (!wipes.equals(shownClear)) clear.setTooltip(Tooltip.create(Component.translatable("create_coglings.screen." + wipes)));
        shownClear = wipes;
        order.visible = c.canSort() || c.job() == Job.OPERATE && c.lookout() != null || c.job() == Job.HERD || c.job() == Job.MAINTAIN || c.job() == Job.ROUTE && PunchCardMenu.mayRunAway();
        // what is rarely touched stays out of sight until someone asks, or until it is set to something unusual
        rest.visible = c.job() != Job.ROUTE;
        if ((c.job() == Job.HERD || c.job() == Job.MAINTAIN) && !all && !c.ordered() || c.trade() != null && c.trade().isSpecialist()) order.visible = false;
        boolean recording = menu.recorded() >= 0;
        String say = c.canSort() ? c.ordered() ? "sorts" : "sorts_not" : c.job() == Job.HERD ? c.ordered() ? "culls" : "culls_not" : c.job() == Job.MAINTAIN ? c.ordered() ? "rebuilds_not" : "rebuilds" : c.job() == Job.ROUTE ? c.ordered() ? "runs_away" : "runs_away_not" : "in_order";
        if (!say.equals(shownOrder)) order.setTooltip(Tooltip.create(Component.translatable("create_coglings.screen." + say)));
        shownOrder = say;
        spare.visible = c.job() != Job.ROUTE && (all || c.isSpare());
        spare.setX(leftPos + (c.isBlank() ? 173 : 161)); // the line on a blank card is a long one
        String time = c.isSpare() ? "spare" : "spare_not";
        if (!time.equals(shownSpare)) spare.setTooltip(Tooltip.create(Component.translatable("create_coglings.screen." + time)));
        shownSpare = time;
        corners.visible = c.canHaveCorners() && (all || c.hasCorners());
        String area = c.hasCorners() ? "corners" : "corners_not";
        if (!area.equals(shownCorners)) corners.setTooltip(Tooltip.create(Component.translatable("create_coglings.screen." + area)));
        shownCorners = area;
        foot.visible = PunchCardMenu.mayChooseFoot(c);
        String way = c.onFoot() ? "on_foot" : "by_car";
        if (!way.equals(shownFoot)) foot.setTooltip(Tooltip.create(Component.translatable("create_coglings.screen." + way)));
        shownFoot = way;
        if (recording != shownRecording || record.getTooltip() == null) record.setTooltip(Tooltip.create(Component.translatable("create_coglings.screen." + (recording ? "finish.hint" : "record.hint"))));
        shownRecording = recording;
        record.visible = c.job() == Job.ROUTE;
        here.visible = drop.visible = record.visible && recording;
        less2.visible = more2.visible = hasSecondLine(c);
        speed.visible = c.job() == Job.CRANK && SpeedSlider.steps() > 1;
    }

    /** Another job would throw the route away: that takes a second click. */
    private TradeButton asked;
    /** The group whose hats are shown. */
    private Trade.Group open;
    private Trade shown;
    private boolean all;
    private int askedFor;
    private String shownOrder, shownClear, shownSpare, shownFoot, shownCorners;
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

    private static boolean hasSecondLine(WorkCard c) { return c.inOrder() || c.job() == Job.HERD || c.job() != Job.OPERATE && c.lookout() != null; }

    private static Component signal(WorkCard c) {
        boolean off = c.lookout() != null && c.lookout().isInverted();
        return c.threshold() == 1 ? Component.translatable(off ? "create_coglings.screen.signal_none" : "create_coglings.screen.signal_any") : Component.translatable(off ? "create_coglings.screen.signal_below" : "create_coglings.screen.signal_least", c.threshold());
    }

    @Override
    public void render(GuiGraphics g, int mx, int my, float pt) {
        super.render(g, mx, my, pt);
        renderTooltip(g, mx, my);
        if (hint != null) g.renderTooltip(font, hint, mx, my);
        if (menu.card().job().usesFilter && hoveredSlot != null && hoveredSlot.index == 0 && !hoveredSlot.hasItem())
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
            speed.renderDial(g, leftPos + 158, topPos + ROW + 42);
        } else if (!menu.card().job().usesFilter) g.blit(CARD, leftPos + 164, topPos + ROW + 43, 140, 43, 18, 18); // no filter in this job: a piece of blank card, in whatever colour it has
    }

    @Override
    protected void renderLabels(GuiGraphics g, int mx, int my) {
        WorkCard c = menu.card();
        g.drawString(font, title, titleLabelX, titleLabelY, 0xF4E6C2, false);
        g.drawString(font, playerInventoryTitle, inventoryLabelX, inventoryLabelY, 0x2C2E33, false);
        g.drawString(font, c.calling().title(), 185 - font.width(c.calling().title()), titleLabelY, 0xFFD27F, false);
        int y = ROW + 43;
        boolean second = hasSecondLine(c);
        if (c.job() == Job.CRANK) renderSpeed(g);
        else for (FormattedCharSequence line : font.split(c.inOrder() ? Component.translatable("create_coglings.screen.in_order.description") : c.job() == Job.ROUTE ? route(c) : c.calling().needs(), 148)) {
            if (y > ROW + (second ? 61 : 72)) break;
            g.drawString(font, line, 10, y, FAINT, false);
            y += 9;
        }
        Component setting = switch (c.job().setting) {
            case RADIUS -> c.hasCorners() ? corners(c) : Component.translatable("create_coglings.screen.radius", 2 * c.radius() + 1, 2 * c.radius() + 1);
            case INTERVAL -> c.job() == Job.ROUTE ? Component.translatable("create_coglings.screen.wait", c.interval()) : c.lookout() == null ? Component.translatable("create_coglings.screen.interval", c.interval())
                : c.followsSignal() ? Component.translatable("create_coglings.screen.signal_follow")
                : signal(c);
            case DIRECTION -> Component.translatable(c.reverse() ? "create_coglings.screen.backward" : "create_coglings.screen.forward");
            case NONE -> null;
        };
        if (setting != null) g.drawString(font, setting, c.hasCorners() ? 10 : 36, ROW + 83, INK, false);
        if (second) g.drawString(font, c.inOrder() ? Component.translatable("create_coglings.screen.pause", c.interval()) : c.job() == Job.HERD ? Component.translatable("create_coglings.screen.herd", c.herd()) : signal(c), 36, ROW + 71, INK, false);
        int x = 10;
        hint = null;
        if (c.isBlank()) g.drawString(font, Component.translatable("create_coglings.screen.no_points"), x, ROW + 95, FAINT, false);
        else for (PointMode m : PointMode.values()) {
            int n = c.points(m).size();
            if (n == 0) continue;
            g.blit(CARD, x, ROW + 95, m.ordinal() * 8, 160, 8, 8);
            Component t = isLegendShort(c) ? Component.literal(String.valueOf(n)) : legend(c, m);
            g.drawString(font, t, x + 11, ROW + 95, INK, false);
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
        for (PointMode m : PointMode.values()) if (!c.points(m).isEmpty()) sum += 18 + font.width(legend(c, m));
        return sum > 150;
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
            setTooltip(Tooltip.create(Component.empty().append(trade.title()).append("\n").append(active || trade.job == null ? trade.needs().withStyle(net.minecraft.ChatFormatting.GRAY) : CoglingStatus.FORBIDDEN.text())));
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
            explain();
            press(PunchCardMenu.BUTTON_TRADE + trade.ordinal());
        }

        @Override
        protected void renderWidget(GuiGraphics g, int mx, int my, float pt) {
            g.blit(CARD, getX(), getY(), (menu.card().calling() == trade ? 2 : isHoveredOrFocused() ? 1 : 0) * 18, 120, 18, 18);
            TradeHat.icon(g, trade, getX() + 1, getY() + 1);
            if (!active) g.fill(net.minecraft.client.renderer.RenderType.guiOverlay(), getX() + 1, getY() + 1, getX() + 17, getY() + 17, 0x90555A60);
        }

        @Override protected void updateWidgetNarration(NarrationElementOutput out) { defaultButtonNarrationText(out); }
    }

    private static final int MORE = -1;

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
            if (icon == 14) return c.isSpare() ? 15 : 14;
            if (icon == 20) return c.hasCorners() ? 21 : 20;
            if (icon == 16) return c.onFoot() ? 17 : 16;
            if (icon != 3) return icon;
            return switch (c.job()) { case HERD -> c.ordered() ? 9 : 8; case MAINTAIN -> c.ordered() ? 11 : 10; case ROUTE -> c.ordered() ? 13 : 12; case HAUL, GATHER -> c.ordered() ? 19 : 18; default -> c.ordered() ? 4 : 3; };
        }

        @Override protected void renderWidget(GuiGraphics g, int mx, int my, float pt) {
            if (icon == MORE) { // three dots, on a key of the same kind
                g.fill(getX(), getY(), getX() + 10, getY() + 10, 0xFF2C2E33);
                g.fill(getX() + 1, getY() + 1, getX() + 9, getY() + 9, all ? 0xFFC9973A : isHoveredOrFocused() ? 0xFF8B929B : 0xFF6F747A);
                for (int k = 0; k < 3; k++) g.fill(getX() + 2 + 2 * k, getY() + 5, getX() + 3 + 2 * k, getY() + 6, 0xFFF4E6C2);
                return;
            }
            int i = icon(), row = i > 17 ? 1 : 0; g.blit(CARD, getX(), getY(), 60 + (i - 18 * row) * 10, 120 + 40 * row + (isHoveredOrFocused() ? 10 : 0), 10, 10); // eighteen to a row
        }
        @Override protected void updateWidgetNarration(NarrationElementOutput out) { defaultButtonNarrationText(out); }
    }
}
