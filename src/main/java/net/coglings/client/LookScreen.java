package net.coglings.client;

import java.util.ArrayList;
import java.util.List;
import java.util.function.BooleanSupplier;
import javax.annotation.Nullable;
import net.coglings.Build;
import net.coglings.Coglings;
import net.coglings.Hat;
import net.coglings.Look;
import net.coglings.ModRegistry;
import net.coglings.Parts;
import net.coglings.Parts.Slot;
import net.coglings.entity.BuildPacket;
import net.coglings.entity.Cogling;
import net.coglings.entity.LookMenu;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.components.AbstractButton;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Inventory;
import net.neoforged.neoforge.network.PacketDistributor;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/**
 * How a Cogling looks. On the left it stands as it is, on the right are the tiles of the page that is open: complete looks, sets, the parts for each slot,
 * or the colours. Below is a row of hats. The one under the mouse starts walking.
 */
public class LookScreen extends AbstractContainerScreen<LookMenu> {
    private static final ResourceLocation PANEL = Coglings.id("textures/gui/looks.png");
    private static final int COLUMNS = 4, ROWS = 3, STEP_X = 49, STEP_Y = 54, WIDTH = 48, HEIGHT = 53, PICTURE = HEIGHT - 11;
    /** The tray with the tiles, and the stage beside it. */
    private static final int TRAY_X = 95, TRAY_Y = 37, STAGE_X = 7, STAGE_Y = 36, STAGE_W = 84, STAGE_H = 151, BAR_X = 292, BAR_W = 5;
    /** The size of the sheet, and where the hats are on it. */
    private static final int SHEET_W = 512, SHEET_H = 256, ICONS = 238;
    private static final int CHOSEN = 0xFFFBCC68, HOVER = 0xFFB4BDB4, CREAM = 0xF4E6C2, GOLD = 0xFFEB94, FAINT = 0xB4BDB4;

    private enum Page {
        DEFAULTS, SETS, HEADS(Slot.HEAD), TORSOS(Slot.TORSO), LEGS(Slot.LEGS), ARMS(Slot.ARMS), COLORS;
        @Nullable final Slot slot;
        Page() { this(null); }
        Page(@Nullable Slot slot) { this.slot = slot; }
        Component title() { return slot != null ? slot.title() : Component.translatable("create_coglings.screen.looks." + name().toLowerCase(java.util.Locale.ROOT)); }
    }

    /** What a tile stands for: a complete look, or parts. */
    private record Choice(Component title, Look look, Build build) {}

    private NameField name;
    private static Page page = Page.DEFAULTS;
    /** The first row of tiles that shows, for each page. */
    private final int[] first = new int[Page.values().length];
    /** Whose colours the page with the colours is about, as long as they are not in step. */
    private Slot colored = Slot.HEAD;
    private boolean sync;
    private final List<Tile> tiles = new ArrayList<>();
    /** One for the stage, the others for the tiles in sight. */
    private final List<Cogling> actors = new ArrayList<>();
    private float turned = 205;
    private boolean dragsBar, dragsStage;
    private final java.util.Set<Look> shownLooks = java.util.EnumSet.noneOf(Look.class);

    public LookScreen(LookMenu menu, Inventory inv, Component title) {
        super(menu, inv, title);
        imageWidth = 305;
        imageHeight = 232;
        titleLabelX = 9;
        titleLabelY = 7;
        sync = base().isSynced();
        if (menu.look() == Look.MIXED && page == Page.DEFAULTS) page = Page.SETS;
        if (menu.look() != Look.MIXED) page = Page.DEFAULTS;
        if (!Look.OFFERED.contains(menu.look()) && menu.look() != Look.MIXED) shownLooks.add(menu.look()); // one of the older ones: it can keep it
    }

    @Override
    protected void init() {
        super.init();
        while (minecraft.level != null && actors.size() <= COLUMNS * ROWS) actors.add(new Cogling(ModRegistry.COGLING.get(), minecraft.level));
        UpgradeScreen.Way way = menu.cogling() == null ? null : addRenderableWidget(new UpgradeScreen.Way(this, font, leftPos + titleLabelX + font.width(title) + 8, topPos + 4, Component.translatable("create_coglings.screen.upgrades"), () -> new UpgradeScreen(menu, minecraft.player.getInventory()), menu.cogling().waitsForTalent() > 0));
        int left = titleLabelX + font.width(title) + 10 + (way == null ? 0 : way.getWidth() + 6), width = Math.clamp(imageWidth - 7 - left, 80, 170);
        name = addRenderableWidget(new NameField(font, leftPos + imageWidth - 7 - width, topPos + 5, width, Component.translatable("create_coglings.screen.name.hint"), name == null ? menu.name() : name.getValue()));
        name.listen(menu);
        int room = imageWidth - 12, text = 0, x = leftPos + 6;
        for (Page p : Page.values()) text += font.width(p.title());
        float pad = (room - text) / (float) Page.values().length;
        float at = x;
        for (Page p : Page.values()) {
            float w = font.width(p.title()) + pad;
            addRenderableWidget(new Tab(Math.round(at), topPos + 19, Math.round(at + w) - Math.round(at) - 1, p));
            at += w;
        }
        for (Hat h : Hat.values()) addRenderableWidget(new Peg(leftPos + 37 + h.ordinal() * 29, topPos + 204, h));
        addRenderableWidget(new Plate(leftPos + 7, topPos + 204));
        fill();
    }

    private final List<AbstractWidget> ofPage = new ArrayList<>();

    /** The tiles or buttons of the page that is open. */
    private void fill() {
        ofPage.forEach(this::removeWidget);
        ofPage.clear();
        tiles.clear();
        if (page == Page.COLORS) {
            colors();
            return;
        }
        List<Choice> all = choices();
        int i = page.ordinal();
        first[i] = Math.clamp(first[i], 0, last());
        for (int k = 0; k < COLUMNS * ROWS && first[i] * COLUMNS + k < all.size(); k++) {
            Tile t = new Tile(leftPos + TRAY_X + 1 + k % COLUMNS * STEP_X, topPos + TRAY_Y + k / COLUMNS * STEP_Y, all.get(first[i] * COLUMNS + k), k + 1);
            tiles.add(t);
            put(t);
        }
        dress();
    }

    private void put(AbstractWidget w) { ofPage.add(addRenderableWidget(w)); }

    private void open(Page p) {
        page = p;
        fill();
    }

    /** The parts to start from: its own, or those that come closest to the complete look it has. */
    private Build base() {
        if (menu.look() == Look.MIXED) return menu.build();
        for (Build.Set s : Build.SETS) if (s.id().equals(menu.look().getSerializedName())) return s.build();
        return menu.look() == Look.STEVEDORE ? Build.SETS.stream().filter(s -> s.id().equals("hefter")).findFirst().get().build() : menu.build();
    }

    /** Whether there are parts like it, so that colouring it would not turn it into something else. */
    private boolean hasParts() { return menu.look() == Look.MIXED || Build.SETS.stream().anyMatch(s -> s.id().equals(menu.look().getSerializedName())); }

    private List<Choice> choices() {
        List<Choice> l = new ArrayList<>();
        Build b = base();
        if (page == Page.DEFAULTS) {
            for (Look k : Look.OFFERED) l.add(new Choice(k.title(), k, b));
            for (Look k : shownLooks) l.add(new Choice(k.title(), k, b));
        } else if (page == Page.SETS) for (Build.Set s : Build.SETS) l.add(new Choice(s.title(), Look.MIXED, b.takeParts(s.build())));
        else if (page.slot != null) for (Parts.Part p : Parts.of(page.slot)) l.add(new Choice(p.title(), Look.MIXED, b.with(p)));
        return l;
    }

    private int rows() { return page == Page.COLORS ? 0 : (choices().size() + COLUMNS - 1) / COLUMNS; }
    private int last() { return Math.max(0, rows() - ROWS); }

    private void scroll(int to) {
        int i = page.ordinal(), now = Math.clamp(to, 0, last());
        if (now == first[i]) return;
        first[i] = now;
        fill();
    }

    /** The one on the stage wears everything; on the tiles only what they are about shows, so that no hat hides a head. */
    private void dress() {
        if (actors.isEmpty()) return;
        Cogling c = actors.get(0);
        c.setLook(menu.look());
        c.setBuild(menu.build());
        c.showWound(0.8F);
        menu.dress(c);
        for (Tile t : tiles) {
            Cogling a = actors.get(t.actor);
            a.setLook(t.what.look);
            a.setBuild(t.what.build);
            a.showWound(0.8F);
            menu.dress(a);
            if (page.slot == null) continue;
            a.setHat(Hat.NONE);
            a.setUpgrades(0);
            a.setTool(net.minecraft.world.item.ItemStack.EMPTY);
            a.setBadge(0);
        }
    }

    @Override
    protected void containerTick() {
        super.containerTick();
        dress();
        boolean keys = minecraft.getLastInputType().isKeyboard();
        if (!actors.isEmpty()) actors.get(0).tickInScreen(false);
        for (Tile t : tiles) actors.get(t.actor).tickInScreen(t.isHovered() || t.isFocused() && keys);
    }

    @Override
    protected void renderBg(GuiGraphics g, float pt, int mx, int my) {
        g.blit(PANEL, leftPos, topPos, 0, 0, imageWidth, imageHeight, SHEET_W, SHEET_H);
        if (!actors.isEmpty()) stand(g, actors.get(0), leftPos + STAGE_X, topPos + STAGE_Y, STAGE_W, STAGE_H, turned, null, 80);
        Component what = menu.look().title();
        for (Build.Set s : Build.SETS) if (menu.look() == Look.MIXED && s.build().sameParts(menu.build())) what = s.title();
        g.drawCenteredString(font, what, leftPos + STAGE_X + STAGE_W / 2, topPos + STAGE_Y + STAGE_H + 3, CREAM);
        int last = last();
        if (last > 0) {
            int x = leftPos + BAR_X, y = topPos + TRAY_Y, h = ROWS * STEP_Y - 1, long_ = Math.max(12, h * ROWS / rows()), at = y + (h - long_) * first[page.ordinal()] / last;
            g.fill(x, y, x + BAR_W, y + h, 0xFF1B1C1F);
            g.fill(x, at, x + BAR_W, at + long_, dragsBar || overBar(mx, my) ? CHOSEN : 0xFF8F9691);
        }
    }

    private boolean overBar(double mx, double my) { return last() > 0 && mx >= leftPos + BAR_X - 1 && mx < leftPos + BAR_X + BAR_W + 1 && my >= topPos + TRAY_Y && my < topPos + TRAY_Y + ROWS * STEP_Y; }
    private boolean overStage(double mx, double my) { return mx >= leftPos + STAGE_X && mx < leftPos + STAGE_X + STAGE_W && my >= topPos + STAGE_Y && my < topPos + STAGE_Y + STAGE_H; }

    /** As large as fits into its frame, or so that one slot of it fills the frame. */
    static void stand(GuiGraphics g, Cogling c, int x, int y, int w, int h, float yaw, @Nullable Slot only, float largest) {
        CoglingRenderer r = CoglingRenderer.get();
        if (r == null) return;
        c.faceYaw(yaw);
        c.yRotO = c.yBodyRotO = c.yHeadRotO = yaw;
        float[] s = r.span(c.look(), c.build(), only);
        float unit = CoglingRenderer.SCALE / 16, top = (24 - s[0]) * unit, low = (24 - s[1]) * unit, hat = only == null && c.shownHat() != Hat.NONE ? c.shownHat() == Hat.TOP ? 0.3F : 0.2F : 0;
        float size = Math.min(largest, Math.min((h - 7) / (top + hat - low + 0.1F), (w - 4) / (2.2F * s[2] * unit + 0.1F)));
        float feet = only == null ? y + h - 6 + low * size : y + h / 2F + (top + low) / 2 * size;
        g.enableScissor(x, y, x + w, y + h);
        Quaternionf up = new Quaternionf().rotateZ(Mth.PI), tilt = new Quaternionf().rotateX(-0.2F);
        InventoryScreen.renderEntityInInventory(g, x + w / 2F, feet, size, new Vector3f(), up.mul(tilt), tilt.conjugate(new Quaternionf()), c);
        g.disableScissor();
    }

    @Override
    protected void renderLabels(GuiGraphics g, int mx, int my) {
        g.drawString(font, title, titleLabelX, titleLabelY, CREAM, false);
        if (page == Page.COLORS) {
            if (!hasParts()) {
                int y = TRAY_Y + 8;
                for (var line : font.split(Component.translatable("create_coglings.screen.looks.whole"), 190)) {
                    g.drawString(font, line, TRAY_X + 6, y, CREAM, false);
                    y += 11;
                }
                return;
            }
            Build b = base();
            g.drawString(font, Component.translatable("create_coglings.screen.looks.dye", b.dye(colored).title()), TRAY_X + 4, TRAY_Y + 43, CREAM, false);
            g.drawString(font, Component.translatable("create_coglings.screen.looks.metal", b.metal(colored).title()), TRAY_X + 4, TRAY_Y + 104, CREAM, false);
        }
    }

    /** Sync first, then the slots, seventeen dyes and nine metals. */
    private void colors() {
        if (!hasParts()) {
            dress();
            return;
        }
        int x = leftPos + TRAY_X + 4, y = topPos + TRAY_Y + 3;
        put(new Key(x, y, 195, 15, Component.translatable("create_coglings.screen.looks.sync"), Component.translatable("create_coglings.screen.looks.sync.tip"), () -> sync, () -> {
            sync = !sync;
            if (sync) send(base().synced(colored));
        }, true));
        for (Slot s : Slot.ALL) put(new Key(x + s.ordinal() * 49, y + 19, 48, 15, s.title(), null, () -> !sync && colored == s, () -> {
            colored = s;
            sync = false;
        }, false));
        for (Build.Dye d : Build.Dye.ALL) put(new Swatch(x + d.ordinal() % 9 * 22, y + 51 + d.ordinal() / 9 * 22, d.title(), d, null));
        for (Build.Metal m : Build.Metal.ALL) put(new Swatch(x + m.ordinal() * 22, y + 112, m.title(), null, m));
        dress();
    }

    /** Changed here at once, and by the server when it arrives. */
    private void send(Build b) {
        menu.build(b);
        PacketDistributor.sendToServer(new BuildPacket(menu.containerId, b));
        fill();
    }

    @Override
    public boolean keyPressed(int key, int scan, int mods) {
        return name.takes(this, key, scan, mods) || super.keyPressed(key, scan, mods);
    }

    @Override
    public boolean mouseClicked(double mx, double my, int button) {
        name.leave(this, mx, my);
        if (button == 0 && overBar(mx, my)) {
            dragsBar = true;
            slide(my);
            return true;
        }
        dragsStage = button == 0 && overStage(mx, my);
        return dragsStage || super.mouseClicked(mx, my, button);
    }

    private void slide(double my) { scroll((int) Math.round((my - topPos - TRAY_Y) / (ROWS * STEP_Y) * rows() - ROWS / 2.0)); }

    @Override
    public boolean mouseDragged(double mx, double my, int button, double dx, double dy) {
        if (dragsBar) slide(my);
        else if (dragsStage) turned += (float) dx * 2;
        else return super.mouseDragged(mx, my, button, dx, dy);
        return true;
    }

    @Override
    public boolean mouseReleased(double mx, double my, int button) {
        dragsBar = dragsStage = false;
        return super.mouseReleased(mx, my, button);
    }

    @Override
    public boolean mouseScrolled(double mx, double my, double sx, double sy) {
        if (page == Page.COLORS || sy == 0) return super.mouseScrolled(mx, my, sx, sy);
        scroll(first[page.ordinal()] - (int) Math.signum(sy));
        return true;
    }

    /** Changed here at once, and by the server when the click arrives. */
    private void choose(int button) {
        if (minecraft != null && minecraft.player != null && minecraft.gameMode != null && menu.clickMenuButton(minecraft.player, button))
            minecraft.gameMode.handleInventoryButtonClick(menu.containerId, button);
    }

    /** The name of a page, over the tray. */
    private class Tab extends AbstractButton {
        private final Page to;

        Tab(int x, int y, int w, Page to) {
            super(x, y, w, 15, to.title());
            this.to = to;
        }

        @Override public void onPress() { open(to); }

        @Override
        protected void renderWidget(GuiGraphics g, int mx, int my, float pt) {
            boolean on = page == to;
            g.fill(getX(), getY(), getX() + width, getY() + height, 0xFF2B1D14);
            g.fill(getX() + 1, getY() + 1, getX() + width - 1, getY() + height - 1, on ? 0xFF7A5C40 : 0xFF4A3426);
            if (on || isHoveredOrFocused()) g.renderOutline(getX(), getY(), width, height, on ? CHOSEN : HOVER);
            g.drawCenteredString(font, getMessage(), getX() + width / 2, getY() + 4, on ? GOLD : CREAM);
        }

        @Override protected void updateWidgetNarration(NarrationElementOutput out) { defaultButtonNarrationText(out); }
    }

    /** A button on the page with the colours. */
    private class Key extends AbstractButton {
        private final BooleanSupplier on;
        private final Runnable press;
        private final boolean box;

        Key(int x, int y, int w, int h, Component text, @Nullable Component tip, BooleanSupplier on, Runnable press, boolean box) {
            super(x, y, w, h, text);
            this.on = on;
            this.press = press;
            this.box = box;
            if (tip != null) setTooltip(Tooltip.create(tip));
        }

        @Override public void onPress() { press.run(); }

        @Override
        protected void renderWidget(GuiGraphics g, int mx, int my, float pt) {
            boolean is = on.getAsBoolean();
            g.fill(getX(), getY(), getX() + width, getY() + height, 0xFF1B1C1F);
            g.fill(getX() + 1, getY() + 1, getX() + width - 1, getY() + height - 1, is ? 0xFF5A4A30 : 0xFF3C3F45);
            if (is || isHoveredOrFocused()) g.renderOutline(getX(), getY(), width, height, is ? CHOSEN : HOVER);
            if (box) {
                int x = getX() + 4, y = getY() + 4;
                g.fill(x, y, x + 7, y + 7, 0xFF1B1C1F);
                if (is) g.fill(x + 1, y + 1, x + 6, y + 6, CHOSEN);
                g.drawString(font, getMessage(), x + 12, getY() + 4, is ? GOLD : CREAM);
            } else g.drawCenteredString(font, getMessage(), getX() + width / 2, getY() + 4, is ? GOLD : CREAM);
        }

        @Override protected void updateWidgetNarration(NarrationElementOutput out) { defaultButtonNarrationText(out); }
    }

    /** One dye or one metal. */
    private class Swatch extends AbstractButton {
        @Nullable private final Build.Dye dye;
        @Nullable private final Build.Metal metal;

        Swatch(int x, int y, Component title, @Nullable Build.Dye dye, @Nullable Build.Metal metal) {
            super(x, y, 20, 20, title);
            this.dye = dye;
            this.metal = metal;
            setTooltip(Tooltip.create(dye == Build.Dye.CREW ? Component.empty().append(title).append("\n").append(Component.translatable("create_coglings.screen.looks.crew.tip").withStyle(ChatFormatting.GRAY)) : title));
        }

        @Override
        public void onPress() {
            Build b = base();
            for (Slot s : Slot.ALL) if (sync || s == colored) b = dye != null ? b.with(s, dye) : b.with(s, metal);
            send(b);
        }

        @Override
        protected void renderWidget(GuiGraphics g, int mx, int my, float pt) {
            int x = getX(), y = getY();
            boolean on = dye != null ? base().dye(colored) == dye : base().metal(colored) == metal;
            g.fill(x, y, x + width, y + height, 0xFF1B1C1F);
            if (dye != null) {
                int rgb = dye == Build.Dye.CREW ? actors.isEmpty() ? Cogling.COPPER : actors.get(0).paint() : dye.rgb;
                g.fill(x + 2, y + 2, x + width - 2, y + height - 2, 0xFF000000 | rgb);
                if (dye == Build.Dye.CREW) { // a flag on it: the colour of its crew
                    g.fill(x + 6, y + 5, x + 7, y + 15, 0xFF1B1C1F);
                    g.fill(x + 7, y + 5, x + 14, y + 10, 0xFFF4E6C2);
                }
            } else {
                g.fillGradient(x + 2, y + 2, x + width - 2, y + height - 2, 0xFF000000 | metal.light, 0xFF000000 | metal.mid);
                if (metal == Build.Metal.DRAWN) { // brass and stone
                    g.fill(x + 2, y + 2, x + 10, y + height - 2, 0xFFD3A155);
                    g.fill(x + 10, y + 2, x + width - 2, y + height - 2, 0xFF8F9691);
                }
            }
            if (on || isHoveredOrFocused()) g.renderOutline(x, y, width, height, on ? CHOSEN : HOVER);
        }

        @Override protected void updateWidgetNarration(NarrationElementOutput out) { defaultButtonNarrationText(out); }
    }

    /** One of the hats below the looks. */
    private class Peg extends AbstractButton {
        private final Hat hat;

        Peg(int x, int y, Hat hat) {
            super(x, y, 28, 22, hat.title());
            this.hat = hat;
            Component tip = Component.translatable("create_coglings.hat." + hat.id + ".tip");
            var text = Component.empty().append(hat.title()).append("\n").append(tip.copy().withStyle(ChatFormatting.GRAY));
            setTooltip(Tooltip.create(text));
        }

        @Override public void onPress() { choose(LookMenu.HATS + hat.ordinal()); }

        @Override
        protected void renderWidget(GuiGraphics g, int mx, int my, float pt) {
            boolean chosen = menu.hat() == hat;
            if (chosen) g.fill(getX() + 1, getY() + 1, getX() + width - 1, getY() + height - 1, 0x40FBCC68);
            g.blit(PANEL, getX() + 6, getY() + 4, hat.ordinal() * 16, ICONS, 16, 14, SHEET_W, SHEET_H);
            if (chosen || isHoveredOrFocused()) g.renderOutline(getX(), getY(), width, height, chosen ? CHOSEN : HOVER);
        }

        @Override
        protected void updateWidgetNarration(NarrationElementOutput out) {
            defaultButtonNarrationText(out);
        }
    }

    /** The number plate on its chest: a click is the next one, a right-click the one before. */
    private class Plate extends AbstractButton {
        Plate(int x, int y) {
            super(x, y, 28, 22, Component.translatable("create_coglings.screen.plate"));
            setTooltip(Tooltip.create(Component.empty().append(getMessage()).append("\n").append(Component.translatable("create_coglings.screen.plate.tip").withStyle(ChatFormatting.GRAY))));
        }

        private void turn(int by) { choose(LookMenu.BADGES + Math.floorMod(menu.badge() + by, Cogling.BADGES + 1)); }

        @Override public void onPress() { turn(hasShiftDown() ? -1 : 1); }

        @Override
        public boolean mouseClicked(double mx, double my, int button) {
            if (button != 1 || !active || !visible || !isMouseOver(mx, my)) return super.mouseClicked(mx, my, button);
            playDownSound(minecraft.getSoundManager());
            turn(-1);
            return true;
        }

        @Override
        protected void renderWidget(GuiGraphics g, int mx, int my, float pt) {
            g.fill(getX(), getY(), getX() + width, getY() + height, 0xFF2B2D31);
            g.fill(getX() + 1, getY() + 1, getX() + width - 1, getY() + height - 1, 0xFF3C3F45);
            g.fill(getX() + 1, getY() + 1, getX() + width - 1, getY() + 8, 0xFF33363B);
            int n = menu.badge();
            if (n > 0) g.blit(BadgeLayer.SHEET, getX() + 9, getY() + 4, 10, 14, (n - 1) * BadgeLayer.STEP, 0, BadgeLayer.PLATE_W, BadgeLayer.PLATE_H, BadgeLayer.SHEET_W, BadgeLayer.SHEET_H);
            else g.drawCenteredString(font, "#", getX() + width / 2, getY() + 7, 0xFF6F747A);
            if (n > 0 || isHoveredOrFocused()) g.renderOutline(getX(), getY(), width, height, n > 0 ? CHOSEN : HOVER);
        }

        @Override
        protected void updateWidgetNarration(NarrationElementOutput out) {
            defaultButtonNarrationText(out);
        }
    }

    /** A name that is too long is written smaller where whole pixels of the window allow it, and cut off only if that is not enough. */
    private void caption(GuiGraphics g, Component title, int middle, int y, int color) {
        int room = WIDTH - 3, gui = (int) minecraft.getWindow().getGuiScale();
        float size = 1;
        if (font.width(title) > room && gui > 2) size = (gui - 1F) / gui;
        if (font.width(title) * size > room && gui > 4) size = (gui - 2F) / gui;
        String t = title.getString();
        if (font.width(t) * size > room) t = font.plainSubstrByWidth(t, (int) (room / size) - 6).stripTrailing() + "\u2026";
        g.pose().pushPose();
        g.pose().translate(middle - Math.round(font.width(t) * size / 2 * gui) / (float) gui, y + Math.round((1 - size) * 4 * gui) / (float) gui, 0);
        g.pose().scale(size, size, 1);
        g.drawString(font, t, 0, 0, color);
        g.pose().popPose();
    }

    /** One look, set or part to choose. */
    private class Tile extends AbstractButton {
        private final Choice what;
        private final int actor;

        Tile(int x, int y, Choice what, int actor) {
            super(x, y, WIDTH, HEIGHT, what.title);
            this.what = what;
            this.actor = actor;
            if (font.width(what.title) > WIDTH - 2) setTooltip(Tooltip.create(what.title));
        }

        @Override
        public void onPress() {
            if (what.look != Look.MIXED) {
                choose(what.look.ordinal());
                sync = base().isSynced();
                fill();
            } else {
                if (page == Page.SETS) sync = what.build.isSynced();
                send(what.build);
            }
        }

        private boolean chosen() {
            if (menu.look() != what.look) return false;
            return what.look != Look.MIXED || (page.slot != null ? menu.build().part(page.slot) == what.build.part(page.slot) : menu.build().sameParts(what.build));
        }

        @Override
        protected void renderWidget(GuiGraphics g, int mx, int my, float pt) {
            boolean chosen = chosen();
            int x = getX(), y = getY();
            g.fill(x, y, x + width, y + height, 0xFF4A3426);
            g.fill(x + 1, y + 1, x + width - 1, y + PICTURE, 0xFF3C3F45);
            g.fill(x + 1, y + 1, x + width - 1, y + 14, 0xFF33363B);
            if (chosen) g.fill(x + 1, y + 1, x + width - 1, y + PICTURE, 0x40FBCC68);
            stand(g, actors.get(actor), x + 1, y + 1, width - 2, PICTURE - 1, 205, page.slot, page.slot == null ? 36 : 44);
            caption(g, what.title, x + width / 2, y + HEIGHT - 9, chosen ? GOLD : CREAM);
            if (chosen || isHoveredOrFocused()) g.renderOutline(x, y, width, height, chosen ? CHOSEN : HOVER);
        }

        @Override protected void updateWidgetNarration(NarrationElementOutput out) { defaultButtonNarrationText(out); }
    }
}
