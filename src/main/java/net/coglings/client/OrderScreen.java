package net.coglings.client;

import com.mojang.blaze3d.platform.InputConstants;
import com.simibubi.create.content.logistics.BigItemStack;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import javax.annotation.Nullable;
import net.coglings.order.OrderPacket;
import net.coglings.order.OrderPadItem;
import net.coglings.order.Returns;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.network.PacketDistributor;

/**
 * The Order Pad: what a stock network has, what is to be sent, and to whom. The other tab is for the way back, out of the player's pockets. Clicks count as at Create's Stock Ticker: one, Ctrl for ten, Shift for a stack, the right button takes back.
 * Drawn without a texture, like the Crew Ledger.
 */
public class OrderScreen extends Screen {
    private static final int COLS = 9, ROWS = 6, CELL = 20, GRID_Y = 36, BAR = 6, W = COLS * CELL + 16 + BAR + 1, ORDER_Y = GRID_Y + ROWS * CELL + 16, FOOT_Y = ORDER_Y + CELL + 8, H = FOOT_Y + 22;
    private static final int EDGE = 0xFF5B3A1E, BRASS = 0xFFD9A441, BRASS_DARK = 0xFF9A6A2B, GOLD = 0xFFFBCC68, WOOD = 0xFF4A3021, SLATE = 0xFF3B4048, SLATE_DARK = 0xFF2C3036, FRAME = 0xFF7C8580, CREAM = 0xF4E6C2, FAINT = 0xA9A08A;

    private static List<BigItemStack> stock = List.of();
    private static final List<BigItemStack> COMING = new ArrayList<>();
    private static boolean known;
    /** Stays as it was for the next order. */
    private static String address = "";

    private static final int TAB = 12;
    private List<BigItemStack> order = new ArrayList<>(), others = new ArrayList<>();
    /** Shows what the player has with them, to be sent back. */
    private boolean back;
    private List<BigItemStack> shown = List.of();
    private EditBox search, to;
    private int left, top, first, age;
    private boolean dragging;

    public OrderScreen() {
        super(Component.translatable("item.create_coglings.order_pad"));
    }

    public static void open() {
        known = false;
        stock = List.of();
        COMING.clear();
        Minecraft.getInstance().setScreen(new OrderScreen());
    }

    /** A part of the list has come from the server. */
    public static void arrived(OrderPacket.Stock s) {
        if (s.first()) COMING.clear();
        COMING.addAll(s.items());
        if (!s.last()) return;
        stock = List.copyOf(COMING);
        known = true;
        if (Minecraft.getInstance().screen instanceof OrderScreen o) o.sift();
    }

    @Override
    protected void init() {
        left = (width - W) / 2;
        top = (height - H) / 2;
        String looked = search == null ? "" : search.getValue();
        search = field(left + 8, top + 20, W - 16, "create_coglings.screen.search", looked);
        search.setResponder(s -> { first = 0; sift(); });
        if (address.isEmpty()) address = Minecraft.getInstance().getUser().getName();
        to = field(left + 8, top + FOOT_Y + 2, W - 16 - 56, "create_coglings.order.address", address);
        to.setMaxLength(OrderPacket.ADDRESS);
        to.setResponder(s -> address = s);
        to.visible = !back;
        PacketDistributor.sendToServer(new OrderPacket.Ask());
        sift();
    }

    private EditBox field(int x, int y, int w, String hint, String text) {
        EditBox b = addRenderableWidget(new EditBox(font, x + 4, y + 3, w - 8, 9, Component.translatable(hint)));
        b.setBordered(false);
        b.setMaxLength(50);
        b.setTextColor(CREAM);
        b.setHint(Component.translatable(hint).withColor(FAINT));
        b.setValue(text);
        b.moveCursorToStart(false);
        return b;
    }

    private void sift() {
        String[] words = search.getValue().toLowerCase(Locale.ROOT).trim().split(" +");
        shown = all().stream().filter(s -> {
            var id = BuiltInRegistries.ITEM.getKey(s.stack.getItem());
            String name = s.stack.getHoverName().getString().toLowerCase(Locale.ROOT);
            for (String w : words) if (!(w.startsWith("@") ? id.getNamespace().contains(w.substring(1)) : name.contains(w) || id.getPath().contains(w))) return false;
            return true;
        }).toList();
        first = Mth.clamp(first, 0, lastRow());
        for (BigItemStack o : order) o.count = Math.min(o.count, there(o.stack)); // someone else has been quicker
        order.removeIf(o -> ready() && o.count <= 0);
    }

    private int lastRow() { return Math.max(0, (shown.size() + COLS - 1) / COLS - ROWS); }

    private boolean ready() { return back || known; }

    private List<BigItemStack> all() { return back ? pockets() : stock; }

    private static List<BigItemStack> pockets() {
        List<BigItemStack> all = new ArrayList<>();
        for (ItemStack s : Minecraft.getInstance().player.getInventory().items) if (Returns.fits(s)) {
            BigItemStack b = null;
            for (BigItemStack a : all) if (ItemStack.isSameItemSameComponents(a.stack, s)) b = a;
            if (b == null) all.add(new BigItemStack(s.copyWithCount(1), s.getCount()));
            else b.count += s.getCount();
        }
        return all;
    }

    private int there(ItemStack s) {
        for (BigItemStack b : all()) if (ItemStack.isSameItemSameComponents(b.stack, s)) return b.count;
        return 0;
    }

    @Override
    public void tick() {
        if (OrderPadItem.held(Minecraft.getInstance().player).isEmpty()) onClose();
        else if (back) sift();
        else if (++age % 30 == 0) PacketDistributor.sendToServer(new OrderPacket.Ask());
    }

    @Override public boolean isPauseScreen() { return false; }

    // ------------------------------------------------------------------------------------------------ mouse and keys

    private void add(ItemStack what, int n) {
        BigItemStack o = null;
        for (BigItemStack b : order) if (ItemStack.isSameItemSameComponents(b.stack, what)) o = b;
        if (o == null) {
            if (n <= 0 || order.size() >= OrderPacket.KINDS) return;
            order.add(o = new BigItemStack(what.copyWithCount(1), 0));
        }
        o.count = Mth.clamp(o.count + n, 0, there(what));
        if (o.count == 0) order.remove(o);
        Minecraft.getInstance().getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK.value(), n > 0 ? 1.4F : 1.1F, 0.12F));
    }

    private static int step(ItemStack s) { return hasShiftDown() ? s.getMaxStackSize() : hasControlDown() ? 10 : 1; }

    @Nullable
    private BigItemStack under(double mx, double my) {
        int col = Mth.floor((mx - left - 8) / CELL), row = Mth.floor((my - top - GRID_Y) / CELL);
        if (col < 0 || col >= COLS) return null;
        if (row >= 0 && row < ROWS) {
            int k = (first + row) * COLS + col;
            return k < shown.size() ? shown.get(k) : null;
        }
        return my >= top + ORDER_Y && my < top + ORDER_Y + CELL && col < order.size() ? order.get(col) : null;
    }

    private boolean overSend(double mx, double my) { return mx >= left + W - 60 && mx < left + W - 8 && my >= top + FOOT_Y + 1 && my < top + FOOT_Y + 15; }

    /** 0 to order, 1 to send back, -1 for neither. */
    private int tab(double mx, double my) { return my < top - TAB || my >= top || mx < left + 4 ? -1 : mx < left + 4 + tabWidth(false) ? 0 : mx < left + 6 + tabWidth(false) + tabWidth(true) ? 1 : -1; }

    private static Component tabName(boolean back) { return Component.translatable("create_coglings.order.tab." + (back ? "back" : "order")); }

    private int tabWidth(boolean back) { return font.width(tabName(back)) + 10; }

    private void turn(boolean back) {
        if (this.back == back) return;
        this.back = back;
        List<BigItemStack> was = order;
        order = others;
        others = was;
        to.visible = !back;
        setFocused(null);
        first = 0;
        sift();
        Minecraft.getInstance().getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.BOOK_PAGE_TURN, 1.2F, 0.5F));
    }

    @Override
    public boolean mouseClicked(double mx, double my, int button) {
        if (tab(mx, my) >= 0) {
            turn(tab(mx, my) == 1);
            return true;
        }
        BigItemStack b = under(mx, my);
        if (b != null) {
            setFocused(null);
            add(b.stack, button == InputConstants.MOUSE_BUTTON_RIGHT ? -step(b.stack) : step(b.stack));
            return true;
        }
        if (overSend(mx, my)) {
            send();
            return true;
        }
        int bar = left + 8 + COLS * CELL;
        if (mx >= bar && mx < bar + BAR + 2 && my >= top + GRID_Y && my < top + GRID_Y + ROWS * CELL) {
            dragging = true;
            return mouseDragged(mx, my, button, 0, 0);
        }
        if (super.mouseClicked(mx, my, button)) return true;
        setFocused(null);
        return false;
    }

    private void send() {
        if (order.isEmpty()) return;
        PacketDistributor.sendToServer(back ? new OrderPacket.Back(List.copyOf(order)) : new OrderPacket.Order(List.copyOf(order), address));
        onClose();
    }

    private int thumb() { return Math.max(12, ROWS * CELL * ROWS / (ROWS + lastRow())); }

    @Override
    public boolean mouseDragged(double mx, double my, int button, double dx, double dy) {
        if (!dragging) return super.mouseDragged(mx, my, button, dx, dy);
        first = Mth.clamp((int) Math.round((my - top - GRID_Y - thumb() / 2.0) / Math.max(1, ROWS * CELL - thumb()) * lastRow()), 0, lastRow());
        return true;
    }

    @Override
    public boolean mouseReleased(double mx, double my, int button) {
        dragging = false;
        return super.mouseReleased(mx, my, button);
    }

    /** Over the order, or with Shift or Ctrl, the wheel counts. Otherwise it leafs through the list. */
    @Override
    public boolean mouseScrolled(double mx, double my, double sx, double sy) {
        BigItemStack b = under(mx, my);
        if (b != null && (order.contains(b) && my >= top + ORDER_Y || hasShiftDown() || hasControlDown())) add(b.stack, sy + sx > 0 ? step(b.stack) : -step(b.stack)); // some systems turn the wheel sideways with Shift
        else first = Mth.clamp(first - (int) Math.signum(sy), 0, lastRow());
        return true;
    }

    @Override
    public boolean keyPressed(int key, int scan, int mods) {
        boolean typing = getFocused() instanceof EditBox;
        if (key == InputConstants.KEY_RETURN || key == InputConstants.KEY_NUMPADENTER) {
            if (typing) setFocused(null);
            else send();
            return true;
        }
        if (!typing && Minecraft.getInstance().options.keyInventory.matches(key, scan)) {
            onClose();
            return true;
        }
        return super.keyPressed(key, scan, mods);
    }

    // ------------------------------------------------------------------------------------------------ drawing

    @Override
    public void renderBackground(GuiGraphics g, int mx, int my, float pt) {
        super.renderBackground(g, mx, my, pt);
        int x = left, y = top, r = x + W, b = y + H;
        tab(g, x + 4, false);
        tab(g, x + 6 + tabWidth(false), true);
        g.fill(x + 1, y, r - 1, b, EDGE);
        g.fill(x, y + 1, r, b - 1, EDGE);
        g.fill(x + 1, y + 1, r - 1, b - 1, BRASS);
        g.fill(x + 2, y + 2, r - 1, b - 1, BRASS_DARK);
        g.fill(x + 3, y + 3, r - 3, b - 3, WOOD);
        well(g, x + 8, y + 20, r - 8, y + 33);
        well(g, x + 7, y + GRID_Y - 1, x + 9 + COLS * CELL, y + GRID_Y + ROWS * CELL + 1);
        well(g, x + 7, y + ORDER_Y - 1, x + 9 + COLS * CELL, y + ORDER_Y + CELL + 1);
        if (!back) well(g, x + 8, y + FOOT_Y + 1, r - 63, y + FOOT_Y + 15);
    }

    private void tab(GuiGraphics g, int x, boolean back) {
        int y = top - TAB, w = tabWidth(back);
        boolean on = this.back == back;
        g.fill(x, y, x + w, top, EDGE);
        g.fill(x + 1, y + 1, x + w - 1, top, on ? BRASS : BRASS_DARK);
        g.fill(x + 2, y + 2, x + w - 2, top, on ? WOOD : EDGE);
        g.drawString(font, tabName(back), x + 5, y + 3, on ? CREAM : FAINT, false);
    }

    @Override
    public void render(GuiGraphics g, int mx, int my, float pt) {
        super.render(g, mx, my, pt);
        int x = left + 8, y = top, r = left + W;
        g.drawString(font, title, x + 1, y + 7, CREAM, false);
        Component count = ready() ? Component.translatable("create_coglings.order.kinds", shown.size()) : Component.translatable("create_coglings.ledger.reading");
        g.drawString(font, count, r - 9 - font.width(count), y + 7, FAINT, false);
        BigItemStack under = under(mx, my);
        for (int k = 0; k < ROWS * COLS && first * COLS + k < shown.size(); k++) {
            BigItemStack s = shown.get(first * COLS + k);
            cell(g, s, x + k % COLS * CELL, y + GRID_Y + k / COLS * CELL, s == under, order.stream().anyMatch(o -> ItemStack.isSameItemSameComponents(o.stack, s.stack)));
        }
        if (ready() && shown.isEmpty()) g.drawCenteredString(font, Component.translatable(all().isEmpty() ? back ? "create_coglings.order.no_pockets" : "create_coglings.order.empty" : back ? "create_coglings.order.not_on_you" : "create_coglings.order.none"), x + COLS * CELL / 2, y + GRID_Y + 50, FAINT);
        int bar = x + COLS * CELL + 2, ty = y + GRID_Y + (lastRow() == 0 ? 0 : (ROWS * CELL - thumb()) * first / lastRow());
        g.fill(bar, y + GRID_Y, bar + BAR - 1, y + GRID_Y + ROWS * CELL, SLATE_DARK);
        if (lastRow() > 0) {
            g.fill(bar, ty, bar + BAR - 1, ty + thumb(), BRASS_DARK);
            g.fill(bar, ty, bar + BAR - 2, ty + thumb() - 1, BRASS);
        }
        g.drawString(font, Component.translatable(back ? order.isEmpty() ? "create_coglings.order.back_hint" : "create_coglings.order.back" : order.isEmpty() ? "create_coglings.order.hint" : "create_coglings.order.yours"), x + 1, y + ORDER_Y - 11, order.isEmpty() ? FAINT : CREAM, false);
        for (int k = 0; k < order.size(); k++) cell(g, order.get(k), x + k * CELL, y + ORDER_Y, order.get(k) == under, false);
        if (back) g.drawString(font, Component.translatable("create_coglings.order.collected"), x + 1, y + FOOT_Y + 4, FAINT, false);
        boolean on = overSend(mx, my);
        int sx = r - 60, sy = y + FOOT_Y + 1;
        g.fill(sx, sy, r - 8, sy + 14, EDGE);
        g.fill(sx + 1, sy + 1, r - 9, sy + 13, order.isEmpty() ? FRAME : on ? GOLD : BRASS);
        Component send = Component.translatable("create_coglings.order.send");
        g.drawString(font, send, sx + (52 - font.width(send)) / 2, sy + 3, 0x3A2412, false);
        if (under != null) {
            List<Component> tip = new ArrayList<>(getTooltipFromItem(Minecraft.getInstance(), under.stack));
            tip.add(Component.translatable(back ? "create_coglings.order.with_you" : "create_coglings.order.there", there(under.stack)).withStyle(ChatFormatting.GRAY));
            g.renderTooltip(font, tip, under.stack.getTooltipImage(), under.stack, mx, my);
        } else if (!back && to.isMouseOver(mx, my) && !to.isFocused()) g.renderTooltip(font, font.split(Component.translatable("create_coglings.order.address_tip"), 190), mx, my);
    }

    private void cell(GuiGraphics g, BigItemStack s, int x, int y, boolean over, boolean chosen) {
        if (chosen) g.fill(x, y, x + CELL, y + CELL, 0x50FBCC68);
        if (over) g.fill(x, y, x + CELL, y + CELL, 0x30FFFFFF);
        g.renderItem(s.stack, x + 2, y + 1);
        g.renderItemDecorations(font, s.stack, x + 2, y + 1, "");
        String n = brief(s.count);
        float small = n.length() > 2 ? 0.7F : 0.85F;
        g.pose().pushPose();
        g.pose().translate(x + CELL - font.width(n) * small, y + CELL - 8 * small, 200);
        g.pose().scale(small, small, 1);
        g.drawString(font, n, 0, 0, 0xFFFFFF, true);
        g.pose().popPose();
    }

    private static String brief(int n) {
        if (n >= BigItemStack.INF) return "∞";
        return n < 1000 ? "" + n : n < 10_000 ? n / 1000 + "." + n % 1000 / 100 + "k" : n < 1_000_000 ? n / 1000 + "k" : n / 1_000_000 + "M";
    }

    private static void well(GuiGraphics g, int x, int y, int r, int b) {
        g.fill(x, y, r, b, FRAME);
        g.fill(x, y, r - 1, b - 1, SLATE_DARK);
        g.fill(x + 1, y + 1, r - 1, b - 1, SLATE);
    }
}
