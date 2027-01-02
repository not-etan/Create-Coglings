package net.coglings.client;

import com.simibubi.create.AllItems;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Supplier;
import javax.annotation.Nullable;
import net.coglings.Coglings;
import net.coglings.CoglingsConfig;
import net.coglings.Combo;
import net.coglings.ModRegistry;
import net.coglings.Specialty;
import net.coglings.Talent;
import net.coglings.Training;
import net.coglings.Upgrade;
import net.coglings.card.Trade;
import net.coglings.entity.Cogling;
import net.coglings.entity.LookMenu;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractButton;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.FormattedText;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;

/**
 * What is built into a Cogling, and how far it has come. On the left it stands with its slots, on the right is the tree of its specialty: a shaft that turns rank by rank, with two talents on each.
 * Without a specialty the same place shows what it could become.
 */
public class UpgradeScreen extends AbstractContainerScreen<LookMenu> {
    private static final ResourceLocation PANEL = Coglings.id("textures/gui/looks.png");
    private static final int SHEET_W = 512, SHEET_H = 256;
    private static final int TREE_X = 95, TREE_Y = 36, TREE_W = 203, STAGE_X = 7, STAGE_Y = 36, STAGE_W = 84, STAGE_H = 99, TEXT_Y = 203;
    /** The shaft, the first rank on it and how far apart the ranks are. */
    private static final int SHAFT_X = 108, RANK_Y = 52, STEP = 33, NODE_X = 124, NODE_W = 84, NODE_H = 27;
    private static final int CHOSEN = 0xFFFBCC68, HOVER = 0xFFB4BDB4, CREAM = 0xF4E6C2, GOLD = 0xFFEB94, FAINT = 0x8A8F8B, WARN = 0xF0A048, DARK = 0xFF1B1C1F, PLATE = 0xFF3C3F45, DEEP = 0xFF2B1D14;

    private final Cogling cogling;
    @Nullable private Cogling actor;
    private float turned = 205;
    private boolean drags;
    /** What was clicked once and asks to be clicked again. */
    private int asked = -1;
    private long shown = -1;

    UpgradeScreen(LookMenu menu, Inventory inv) {
        super(menu, inv, Component.translatable("create_coglings.screen.upgrades"));
        cogling = menu.cogling();
        imageWidth = 305;
        imageHeight = 232;
        titleLabelY = 7;
    }

    /** The screen that a Brush opens first: this one when a talent is waiting, otherwise that with the looks. */
    static AbstractContainerScreen<LookMenu> first(LookMenu menu, Inventory inv, Component title) {
        return menu.cogling() != null && menu.cogling().waitsForTalent() > 0 ? new UpgradeScreen(menu, inv) : new LookScreen(menu, inv, title);
    }

    @Override
    protected void init() {
        super.init();
        if (actor == null && minecraft.level != null) actor = new Cogling(ModRegistry.COGLING.get(), minecraft.level);
        Component looks = Component.translatable("create_coglings.screen.looks");
        Way way = addRenderableWidget(new Way(this, font, leftPos + 6, topPos + 4, looks, () -> new LookScreen(menu, minecraft.player.getInventory(), looks), false));
        titleLabelX = 6 + way.getWidth() + 8;
        shown = -1;
        refresh();
    }

    /** What is built in and learnt, to notice when that has changed. */
    private long state() { return 31 * (31 * cogling.upgrades() + cogling.training().picks() + 97L * cogling.training().rank()) + (cogling.trade() == null ? -1 : cogling.trade().ordinal()); }

    private final List<AbstractButton> made = new ArrayList<>();

    private void refresh() {
        if (state() == shown) return;
        shown = state();
        asked = -1;
        made.forEach(this::removeWidget);
        made.clear();
        List<Upgrade> all = new ArrayList<>(Upgrade.list(cogling.upgrades()));
        Upgrade first = Upgrade.hasEquipmentSlot() ? all.stream().filter(Upgrade::isEquipment).findFirst().orElse(null) : null;
        all.remove(first);
        int slots = Math.max(cogling.slots(), all.size() - (all.contains(Upgrade.CASING) ? 1 : 0)), row = Math.min(4, slots);
        if (all.remove(Upgrade.CASING)) put(new SlotKey(leftPos + STAGE_X + 2, topPos + (slots > 4 ? 189 : 169), Upgrade.CASING, false));
        for (int i = 0; i < slots; i++) {
            int inRow = Math.min(row, slots - i / 4 * 4);
            put(new SlotKey(leftPos + STAGE_X + STAGE_W / 2 - inRow * 10 + i % 4 * 20, topPos + 149 + i / 4 * 20, i < all.size() ? all.get(i) : null, false));
        }
        if (Upgrade.hasEquipmentSlot()) put(new SlotKey(leftPos + STAGE_X + STAGE_W - 22, topPos + 180, first, true));
        Specialty s = cogling.specialty();
        if (s == null) {
            List<Specialty> may = Specialty.of(cogling.trade());
            for (int i = 0; i < may.size(); i++) put(new Offer(leftPos + TREE_X + 3, topPos + TREE_Y + 18 + i * 47, may.get(i)));
            return;
        }
        for (int r = 2; r < Training.RANKS; r++) for (int side = 1; side <= 2; side++) put(new Node(leftPos + NODE_X + (side - 1) * (NODE_W + 4), topPos + RANK_Y + (r - 1) * STEP - NODE_H / 2, NODE_W, r, side, s.talent(r, side)));
        put(new Node(leftPos + NODE_X, topPos + RANK_Y + 4 * STEP - NODE_H / 2, 2 * NODE_W + 4, Training.RANKS, 1, s.talent(Training.RANKS, 1)));
        if (cogling.training().picks() != 0) put(new Again(leftPos + TREE_X + TREE_W - 21, topPos + TREE_Y + 3));
    }

    private void put(AbstractButton b) { made.add(addRenderableWidget(b)); }

    @Override
    protected void containerTick() {
        super.containerTick();
        refresh();
        if (actor == null) return;
        actor.setLook(menu.look());
        actor.setBuild(menu.build());
        actor.showWound(0.8F);
        menu.dress(actor);
        actor.tickInScreen(false);
    }

    private void send(int button) {
        asked = -1;
        if (minecraft != null && minecraft.player != null && minecraft.gameMode != null && menu.clickMenuButton(minecraft.player, button)) minecraft.gameMode.handleInventoryButtonClick(menu.containerId, button);
    }

    /** The first click asks, the second one does it. */
    private void askOr(int button) {
        if (asked == button) send(button);
        else asked = button;
    }

    // ------------------------------------------------------------------------------------------------ what it looks like

    @Override
    protected void renderBg(GuiGraphics g, float pt, int mx, int my) {
        g.blit(PANEL, leftPos, topPos, 0, 0, imageWidth, imageHeight, SHEET_W, SHEET_H);
        int x = leftPos, y = topPos;
        g.fill(x + 7, y + 135, x + 91, y + 199, 0xFF33363B);
        g.fill(x + 7, y + 135, x + 91, y + 136, DARK);
        g.fill(x + 4, y + TEXT_Y, x + 301, y + 227, DEEP); // where the hats are on the other page: room to explain
        g.fill(x + 4, y + TEXT_Y, x + 301, y + TEXT_Y + 1, 0xFF1B140E);
        if (actor != null) LookScreen.stand(g, actor, x + STAGE_X, y + STAGE_Y, STAGE_W, STAGE_H, turned, null, 62);
        Specialty s = cogling.specialty();
        if (s == null) return;
        Training t = cogling.training();
        int sx = x + SHAFT_X, top = y + RANK_Y;
        g.fill(sx - 2, top, sx + 2, top + 4 * STEP, DARK);
        float turns = t.rank() - 1 + (t.rank() == Training.RANKS ? 0 : t.progress());
        int end = top + Math.round(turns * STEP);
        for (int k = top; k < end; k++) g.fill(sx - 1, k, sx + 1, k + 1, (k - top + (int) (System.currentTimeMillis() / 150)) % 6 < 3 ? 0xFFD3A155 : 0xFFFBCC68); // the thread of a shaft that turns
        for (int r = 1; r <= Training.RANKS; r++) cog(g, sx, top + (r - 1) * STEP, r, r <= t.rank());
    }

    /** A wheel on the shaft, with the number of its rank. */
    private void cog(GuiGraphics g, int x, int y, int rank, boolean reached) {
        int rim = reached ? 0xFF76462D : 0xFF1F2024, mid = reached ? 0xFFD3A155 : 0xFF484A4F, lit = reached ? 0xFFFFEB94 : 0xFF5A5D62;
        for (int[] q : new int[][] {{-10, -2, 10, 3}, {-2, -10, 3, 10}, {-8, -8, -4, -4}, {5, -8, 9, -4}, {-8, 5, -4, 9}, {5, 5, 9, 9}}) g.fill(x + q[0], y + q[1], x + q[2], y + q[3], rim);
        g.fill(x - 8, y - 6, x + 9, y + 7, rim);
        g.fill(x - 6, y - 8, x + 7, y + 9, rim);
        g.fill(x - 7, y - 5, x + 8, y + 6, mid);
        g.fill(x - 5, y - 7, x + 6, y + 8, mid);
        g.fill(x - 5, y - 7, x + 6, y - 6, lit);
        g.fill(x - 7, y - 5, x - 6, y + 5, lit);
        Component n = Training.numeral(rank);
        g.drawString(font, n, x + 1 - font.width(n) / 2, y - 3, reached ? 0x3A2A1C : 0x1B1C1F, false);
    }

    @Override
    protected void renderLabels(GuiGraphics g, int mx, int my) {
        g.drawString(font, title, titleLabelX, titleLabelY, GOLD, false);
        String name = font.plainSubstrByWidth(cogling.getDisplayName().getString(), imageWidth - 12 - titleLabelX - font.width(title) - 12);
        g.drawString(font, name, imageWidth - 9 - font.width(name), titleLabelY, CREAM, false);
        g.drawCenteredString(font, Component.translatable("create_coglings.screen.upgrades.slots"), STAGE_X + STAGE_W / 2, 139, CREAM);
        if (Upgrade.hasEquipmentSlot()) g.drawString(font, Component.translatable("create_coglings.screen.upgrades.equipment"), STAGE_X + (Upgrade.CASING.isItselfIn(cogling.upgrades()) && cogling.slots() > 4 ? 22 : 4), Upgrade.CASING.isItselfIn(cogling.upgrades()) ? 189 : 186, CREAM, false);
        Specialty s = cogling.specialty();
        Component called = cogling.calling() == null ? Component.translatable("create_coglings.goggles.no_job") : cogling.callingAndRank();
        g.drawString(font, called, 9, 22, cogling.calling() == null ? 0x3C3F3E : GOLD, cogling.calling() != null);
        if (s == null) {
            Trade t = cogling.trade();
            boolean any = !Specialty.of(t).isEmpty();
            Component head = t == null ? Component.translatable("create_coglings.screen.upgrades.no_job") : Component.translatable("create_coglings.screen.upgrades." + (any ? "may_be" : "none"), t.title());
            int y = TREE_Y + 6;
            for (FormattedCharSequence line : font.split(head, TREE_W - 12)) {
                g.drawString(font, line, TREE_X + 6, y, CREAM, false);
                y += 10;
            }
        } else {
            int w = TREE_W - (cogling.training().picks() != 0 ? 52 : 32), y = RANK_Y - 13;
            g.drawString(font, s.item.item().getDescription(), NODE_X, y, GOLD, false);
            List<FormattedCharSequence> lines = font.split(s.item.effect(), w);
            for (int i = 0; i < Math.min(2, lines.size()); i++) g.drawString(font, lines.get(i), NODE_X, y + 10 + 9 * i, CREAM, false);
            progress(g, s);
        }
        explain(g, s);
    }

    /** How far it is to the next rank, in words and as a bar. */
    private void progress(GuiGraphics g, Specialty s) {
        Training t = cogling.training();
        boolean works = cogling.specialist() != null;
        Component text = !works ? Component.translatable("create_coglings.screen.upgrades.only_for", s.trades.get(0).title()) : t.rank() == Training.RANKS ? Component.translatable("create_coglings.screen.upgrades.best") : Component.translatable("create_coglings.screen.upgrades.next", Training.numeral(t.rank() + 1));
        int x = imageWidth - 9 - font.width(text);
        if (works && t.rank() < Training.RANKS) {
            x = imageWidth - 9 - 70;
            g.fill(x, 22, x + 70, 30, DARK);
            g.fill(x + 1, 23, x + 1 + Math.round(68 * t.progress()), 29, CHOSEN);
            x -= font.width(text) + 5;
        }
        g.drawString(font, text, x, 22, works ? CREAM : WARN, true);
    }

    /** The lines at the bottom: about what is under the mouse, what asks to be clicked again, or what there is to do. */
    private void explain(GuiGraphics g, @Nullable Specialty s) {
        Component text = null;
        int colour = CREAM;
        for (AbstractButton b : made) if (b instanceof Told k && (b.isHovered() || k.button() >= 0 && k.button() == asked)) {
            text = k.button() >= 0 && k.button() == asked ? k.question() : k.told();
            if (k.button() >= 0 && k.button() == asked) colour = GOLD;
        }
        if (text == null) {
            Training t = cogling.training();
            if (s != null && t.waiting() > 0) {
                text = Component.translatable("create_coglings.screen.upgrades.pick", Training.numeral(t.waiting()));
                colour = GOLD;
            } else if (s != null) text = t.rank() == Training.RANKS ? Component.translatable("create_coglings.screen.upgrades.keep") : Component.translatable("create_coglings.screen.upgrades.learns", Training.time(Training.until(t.rank() + 1) - t.worked()), Training.numeral(t.rank() + 1));
            else if (!Specialty.of(cogling.trade()).isEmpty()) text = Component.translatable("create_coglings.screen.upgrades.craft");
        }
        if (text == null) return;
        int y = TEXT_Y + 4;
        for (FormattedCharSequence line : font.split((FormattedText) text, 287).stream().limit(2).toList()) {
            g.drawString(font, line, 9, y, colour, false);
            y += 10;
        }
    }

    @Override
    public void render(GuiGraphics g, int mx, int my, float pt) {
        super.render(g, mx, my, pt);
        for (AbstractButton b : made) if (b.isHovered()) {
            ItemStack s = b instanceof SlotKey k && k.upgrade != null ? new ItemStack(k.upgrade.item()) : b instanceof Offer o ? new ItemStack(o.what.item.item()) : ItemStack.EMPTY;
            if (b instanceof SlotKey k && k.upgrade != null && Specialty.of(k.upgrade) != null) s.set(ModRegistry.TRAINING.get(), cogling.training());
            if (!s.isEmpty()) {
                List<Component> lines = new ArrayList<>(getTooltipFromItem(minecraft, s));
                Specialty what = b instanceof SlotKey k ? Specialty.of(k.upgrade) : ((Offer) b).what;
                if (what != null) lines.addAll(company(what, b instanceof SlotKey));
                g.renderTooltip(font, lines, s.getTooltipImage(), s, mx, my);
            } else if (b instanceof Node n && !company(n.talent, n.has()).isEmpty()) g.renderComponentTooltip(font, company(n.talent, n.has()), mx, my);
        }
    }

    // ------------------------------------------------------------------------------------------------ what goes well together

    /** What a talent, a specialty or an upgrade goes well with, one line for each. Golden when both are there. */
    private List<Component> company(Object x, boolean has) {
        List<Component> lines = new ArrayList<>();
        for (Combo c : Combo.of(x)) {
            if (x instanceof Talent && c.other(x) instanceof Talent t && !(cogling.specialty() instanceof Specialty s && s.teaches(t))) continue; // talents that many share: this one goes with another specialty
            if (lines.isEmpty()) lines.add(Component.translatable("create_coglings.screen.upgrades.combo").withStyle(ChatFormatting.WHITE));
            boolean lit = has && isThere(c.other(x));
            boolean first = true;
            for (FormattedText part : font.getSplitter().splitLines(Component.translatable("create_coglings.screen.upgrades.combo.line", Combo.name(c.other(x)), c.text()), 190, net.minecraft.network.chat.Style.EMPTY)) {
                lines.add(Component.literal((first ? lit ? "\u2726 " : "\u2727 " : "   ") + part.getString()).withStyle(lit ? ChatFormatting.GOLD : ChatFormatting.GRAY));
                first = false;
            }
        }
        return lines;
    }

    /** Learnt or built in, or somebody of its crew not far away is one. */
    private boolean isThere(Object x) {
        if (x instanceof Talent t) return cogling.specialist() instanceof Specialty s && s.has(cogling.training(), t);
        if (x instanceof Upgrade u) return cogling.has(u);
        return !cogling.level().getEntitiesOfClass(Cogling.class, cogling.getBoundingBox().inflate(32), o -> o != cogling && o.specialist() == x && java.util.Objects.equals(o.getOwnerUUID(), cogling.getOwnerUUID())).isEmpty();
    }

    /** Whether the one under the mouse goes well with this one, to show which is meant. */
    private boolean isMeant(Talent t) {
        for (AbstractButton b : made) if (b instanceof Node n && n.isHovered() && n.talent != t && Combo.of(n.talent).stream().anyMatch(c -> c.other(n.talent) == t)) return true;
        return false;
    }

    private boolean overStage(double mx, double my) { return mx >= leftPos + STAGE_X && mx < leftPos + STAGE_X + STAGE_W && my >= topPos + STAGE_Y && my < topPos + STAGE_Y + STAGE_H; }

    @Override
    public boolean mouseClicked(double mx, double my, int button) {
        drags = button == 0 && overStage(mx, my);
        if (drags) return true;
        int before = asked;
        boolean done = super.mouseClicked(mx, my, button);
        if (asked == before) asked = -1; // a click anywhere else means no
        return done;
    }

    @Override
    public boolean mouseDragged(double mx, double my, int button, double dx, double dy) {
        if (!drags) return super.mouseDragged(mx, my, button, dx, dy);
        turned += (float) dx * 2;
        return true;
    }

    @Override
    public boolean mouseReleased(double mx, double my, int button) {
        drags = false;
        return super.mouseReleased(mx, my, button);
    }

    // ------------------------------------------------------------------------------------------------ what can be clicked

    /** Something with a word to say at the bottom. */
    private interface Told {
        int button();
        Component told();
        default Component question() { return told(); }
    }

    /** One of the slots, and what sits in it. A click takes it off. */
    private class SlotKey extends AbstractButton implements Told {
        @Nullable private final Upgrade upgrade;

        SlotKey(int x, int y, @Nullable Upgrade upgrade, boolean equipment) {
            super(x, y, 18, 18, upgrade != null ? upgrade.item().getDescription() : Component.translatable("create_coglings.screen.upgrades." + (equipment ? "empty_equipment" : "empty")));
            this.upgrade = upgrade;
        }

        @Override public int button() { return upgrade == null ? -1 : LookMenu.TAKE_OFF + upgrade.ordinal(); }

        private boolean loses() { return Specialty.of(upgrade) != null && cogling.training().matters(); }
        private boolean isFull() { return upgrade != null && (upgrade == Upgrade.CASING && Upgrade.holdsMore(cogling.upgrades()) || upgrade.plain() == Upgrade.TANK && !cogling.shownFluid().isEmpty() || upgrade.plain() == Upgrade.BATTERY && cogling.batteryShare() > 0); }

        @Override
        public Component told() {
            return upgrade == null ? getMessage() : Component.translatable("create_coglings.screen.upgrades." + (upgrade == Upgrade.CASING && isFull() ? "casing_holds" : isFull() ? "full" : "take_off"), upgrade.item().getDescription());
        }

        @Override
        public Component question() {
            Training t = cogling.training();
            return Component.translatable("create_coglings.screen.upgrades.loses", upgrade.item().getDescription(), t.loss());
        }

        @Override
        public void onPress() {
            if (upgrade == null || isFull()) return;
            if (loses()) askOr(button());
            else send(button());
        }

        @Override
        protected void renderWidget(GuiGraphics g, int mx, int my, float pt) {
            g.fill(getX(), getY(), getX() + width, getY() + height, DARK);
            g.fill(getX() + 1, getY() + 1, getX() + width - 1, getY() + height - 1, 0xFF26282C);
            if (upgrade != null) g.renderItem(new ItemStack(upgrade.item()), getX() + 1, getY() + 1);
            boolean asks = button() >= 0 && asked == button();
            if (asks || isHoveredOrFocused() && upgrade != null) g.renderOutline(getX(), getY(), width, height, asks ? 0xFFE0523A : HOVER);
        }

        @Override protected void updateWidgetNarration(NarrationElementOutput out) { defaultButtonNarrationText(out); }
    }

    /** One talent on the tree. */
    private class Node extends AbstractButton implements Told {
        private final int rank, side;
        private final Talent talent;

        Node(int x, int y, int w, int rank, int side, Talent talent) {
            super(x, y, w, NODE_H, talent.title());
            this.rank = rank;
            this.side = side;
            this.talent = talent;
        }

        private boolean has() { return rank == Training.RANKS ? cogling.training().rank() == rank : cogling.training().pick(rank) == side; }
        private boolean isOpen() { return rank < Training.RANKS && rank <= cogling.training().rank() && cogling.training().pick(rank) == 0; }

        @Override public int button() { return isOpen() ? LookMenu.TALENTS + 2 * (rank - 2) + side - 1 : -1; }
        @Override public Component told() { return Component.empty().append(talent.title().withStyle(ChatFormatting.GOLD)).append(": ").append(cogling.trade() == null ? talent.text() : talent.text(cogling.trade())); }
        @Override public Component question() { return Component.empty().append(told()).append(" ").append(Component.translatable("create_coglings.screen.upgrades.choose").withStyle(ChatFormatting.GREEN)); }
        @Override public void onPress() { if (isOpen()) askOr(button()); }

        @Override
        protected void renderWidget(GuiGraphics g, int mx, int my, float pt) {
            boolean has = has(), open = isOpen(), asks = open && asked == button(), reached = rank <= cogling.training().rank();
            int x = getX(), y = getY(), mid = y + height / 2;
            if (side == 1) g.fill(leftPos + SHAFT_X + 9, mid - 1, x, mid + 1, has ? 0xFFD3A155 : DARK); // the axle to it
            g.fill(x, y, x + width, y + height, DARK);
            g.fill(x + 1, y + 1, x + width - 1, y + height - 1, has ? 0xFF6A5030 : open ? 0xFF45484E : 0xFF2E3034);
            if (has) g.fill(x + 1, y + 1, x + width - 1, y + 2, 0xFF957145);
            boolean pulse = open && (System.currentTimeMillis() / 600) % 2 == 0;
            boolean meant = isMeant(talent);
            if (asks || has || pulse || meant || isHoveredOrFocused()) g.renderOutline(x, y, width, height, asks ? 0xFF7FCF5A : meant ? 0xFFFFEB94 : has ? CHOSEN : isHoveredOrFocused() ? HOVER : 0xFF957145);
            boolean star = has && Combo.of(talent).stream().anyMatch(c -> isThere(c.other(talent)));
            if (star) g.drawString(font, "\u2726", x + width - 8, y + 1, 0xFFEB94, false);
            g.renderItem(talent.icon(), x + 4, y + 6);
            if (!has && !open) g.fill(net.minecraft.client.renderer.RenderType.guiOverlay(), x + 1, y + 1, x + 22, y + height - 1, 0xA02E3034);
            int room = width - 26;
            boolean isLong = java.util.Arrays.stream(getMessage().getString().split(" ")).anyMatch(w -> font.width(w) > room); // it would break in two
            List<FormattedCharSequence> lines = font.split(getMessage(), isLong ? room + 4 : room);
            int near = isLong || star && lines.size() > 1 && font.width(lines.get(0)) > room - 5 ? 2 : 0; // closer to the picture, and clear of the star
            int ty = mid - (lines.size() > 1 ? 9 : 4);
            for (FormattedCharSequence line : lines.stream().limit(2).toList()) {
                g.drawString(font, line, x + 23 - near, ty, has ? GOLD : open ? CREAM : reached ? 0x6E7177 : FAINT, false);
                ty += 9;
            }
        }

        @Override protected void updateWidgetNarration(NarrationElementOutput out) { defaultButtonNarrationText(out); }
    }

    /** All talents again, for a Precision Mechanism. */
    private class Again extends AbstractButton implements Told {
        Again(int x, int y) { super(x, y, 18, 18, Component.translatable("create_coglings.screen.upgrades.relearn", AllItems.PRECISION_MECHANISM.asStack().getHoverName())); }

        private boolean canPay() { return minecraft.player != null && (minecraft.player.isCreative() || minecraft.player.getInventory().findSlotMatchingItem(AllItems.PRECISION_MECHANISM.asStack()) >= 0); }

        @Override public int button() { return canPay() ? LookMenu.AGAIN : -1; }
        @Override public Component told() { return canPay() ? getMessage() : Component.empty().append(getMessage()).append(" ").append(Component.translatable("create_coglings.screen.upgrades.relearn_lacks").withStyle(ChatFormatting.GOLD)); }
        @Override public Component question() { return Component.empty().append(getMessage()).append(" ").append(Component.translatable("create_coglings.screen.upgrades.again").withStyle(ChatFormatting.GREEN)); }
        @Override public void onPress() { if (canPay()) askOr(LookMenu.AGAIN); }

        @Override
        protected void renderWidget(GuiGraphics g, int mx, int my, float pt) {
            g.fill(getX(), getY(), getX() + width, getY() + height, DARK);
            g.fill(getX() + 1, getY() + 1, getX() + width - 1, getY() + height - 1, PLATE);
            g.renderItem(AllItems.PRECISION_MECHANISM.asStack(), getX() + 1, getY() + 1);
            if (!canPay()) g.fill(net.minecraft.client.renderer.RenderType.guiOverlay(), getX() + 1, getY() + 1, getX() + width - 1, getY() + height - 1, 0x903C3F45);
            if (asked == LookMenu.AGAIN || isHoveredOrFocused()) g.renderOutline(getX(), getY(), width, height, asked == LookMenu.AGAIN ? 0xFF7FCF5A : HOVER);
        }

        @Override protected void updateWidgetNarration(NarrationElementOutput out) { defaultButtonNarrationText(out); }
    }

    /** Something it could become. */
    private class Offer extends AbstractButton {
        private final Specialty what;

        Offer(int x, int y, Specialty what) {
            super(x, y, TREE_W - 6, 45, what.calling(what.trades.get(0)));
            this.what = what;
        }

        @Override public void onPress() {}

        @Override
        protected void renderWidget(GuiGraphics g, int mx, int my, float pt) {
            int x = getX(), y = getY();
            g.fill(x, y, x + width, y + height, DARK);
            g.fill(x + 1, y + 1, x + width - 1, y + height - 1, isHoveredOrFocused() ? 0xFF45484E : PLATE);
            g.renderItem(new ItemStack(what.item.item()), x + 5, y + 5);
            g.drawString(font, what.calling(cogling.trade() == null ? what.trades.get(0) : cogling.trade()), x + 27, y + 5, GOLD, false);
            g.drawString(font, Component.translatable("create_coglings.screen.upgrades.with", what.item.item().getDescription()), x + 27, y + 15, 0x9AA49D, false);
            int ty = y + 26;
            for (FormattedCharSequence line : font.split(what.item.effect(), width - 32).stream().limit(2).toList()) {
                g.drawString(font, line, x + 27, ty, CREAM, false);
                ty += 9;
            }
        }

        @Override protected void updateWidgetNarration(NarrationElementOutput out) { defaultButtonNarrationText(out); }
    }

    /** In the title bar: over to the other screen about the same Cogling. */
    static class Way extends AbstractButton {
        private final Screen from;
        private final Font font;
        private final Supplier<Screen> to;
        private final boolean calls;

        Way(Screen from, Font font, int x, int y, Component title, Supplier<Screen> to, boolean calls) {
            super(x, y, font.width(title) + 10, 13, title);
            this.from = from;
            this.font = font;
            this.to = to;
            this.calls = calls;
        }

        @Override public void onPress() { from.getMinecraft().setScreen(to.get()); }

        @Override
        protected void renderWidget(GuiGraphics g, int mx, int my, float pt) {
            g.fill(getX(), getY(), getX() + width, getY() + height, 0xFF7A5C40);
            g.fill(getX() + 1, getY() + 1, getX() + width - 1, getY() + height - 1, isHoveredOrFocused() ? 0xFF6A5038 : DEEP);
            if (isHoveredOrFocused() || calls && (System.currentTimeMillis() / 600) % 2 == 0) g.renderOutline(getX(), getY(), width, height, CHOSEN);
            g.drawCenteredString(font, getMessage(), getX() + width / 2, getY() + 3, isHoveredOrFocused() || calls ? GOLD : CREAM);
        }

        @Override protected void updateWidgetNarration(NarrationElementOutput out) { defaultButtonNarrationText(out); }
    }
}
