package net.coglings.client;

import com.mojang.blaze3d.platform.InputConstants;
import com.simibubi.create.content.logistics.BigItemStack;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import javax.annotation.Nullable;
import net.coglings.entity.job.Crafting;
import net.coglings.order.Cookbook;
import net.coglings.order.OrderPacket;
import net.coglings.order.OrderPadItem;
import net.coglings.order.Plan;
import net.coglings.order.Returns;
import net.coglings.order.Stocked;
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
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.network.PacketDistributor;

/**
 * The Order Pad: what a stock network has, what is to be sent, and to whom. The other tabs are for the way back, out of the player's pockets, and for what is
 * to be made first. Clicks count as at Create's Stock Ticker: one, Ctrl for ten, Shift for a stack, the right button takes back.
 * Drawn without a texture.
 */
public class OrderScreen extends Screen {
    private static final int COLS = 9, ROWS = 6, CELL = 20, GRID_Y = 36, BAR = 6, W = COLS * CELL + 16 + BAR + 1, ORDER_Y = GRID_Y + ROWS * CELL + 16, FOOT_Y = ORDER_Y + CELL + 8, H = FOOT_Y + 22;
    private static final int EDGE = 0xFF5B3A1E, BRASS = 0xFFD9A441, BRASS_DARK = 0xFF9A6A2B, GOLD = 0xFFFBCC68, WOOD = 0xFF4A3021, SLATE = 0xFF3B4048, SLATE_DARK = 0xFF2C3036, FRAME = 0xFF7C8580, CREAM = 0xF4E6C2, FAINT = 0xA9A08A, RED = 0xE8796A;

    private static List<BigItemStack> stock = List.of();
    private static final List<BigItemStack> COMING = new ArrayList<>();
    private static boolean known;
    /** Stays as it was for the next order. */
    private static String address = "";

    private static final int TAB = 12;
    private enum Tab { ORDER, BACK, CRAFT, KEEP }
    private static int benches, kinds;
    private final List<List<BigItemStack>> orders = List.of(new ArrayList<>(), new ArrayList<>(), new ArrayList<>(), new ArrayList<>());
    private List<BigItemStack> order = orders.get(0);
    private Tab tab = Tab.ORDER;
    /** What the player has with them, to be sent back. */
    private boolean back;
    /** For the tab on which things are made: what could come out of the stock, and how the chosen one would be made. */
    private static List<ItemStack> ideas = List.of();
    @Nullable private Plan plan;
    private final List<BigItemStack> parts = new ArrayList<>();
    private List<BigItemStack> shown = List.of();
    private EditBox search, to;
    private int left, top, first, age;
    private boolean dragging;

    public OrderScreen() {
        super(Component.translatable("item.create_coglings.order_pad"));
        for (Stocked.Thing t : Stocked.of(OrderPadItem.held(Minecraft.getInstance().player))) orders.get(Tab.KEEP.ordinal()).add(new BigItemStack(t.what().copyWithCount(1), t.count()));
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
        int kinds = s.benches();
        for (BigItemStack b : stock) kinds += b.stack.getItem().hashCode();
        if (kinds != OrderScreen.kinds || benches != s.benches()) ideas = null; // worked out when somebody looks
        OrderScreen.kinds = kinds;
        benches = s.benches();
        if (Minecraft.getInstance().screen instanceof OrderScreen o) o.sift();
    }

    @Override
    protected void init() {
        left = (width - W) / 2;
        top = (height - H + TAB) / 2; // with the tabs, or they would stick out of a small window
        String looked = search == null ? "" : search.getValue();
        search = field(left + 8, top + 20, W - 16, "create_coglings.screen.search", looked);
        search.setResponder(s -> { first = 0; sift(); });
        if (address.isEmpty()) address = Minecraft.getInstance().getUser().getName();
        to = field(left + 8, top + FOOT_Y + 2, W - 16 - 56, "create_coglings.order.address", address);
        to.setMaxLength(OrderPacket.ADDRESS);
        to.setResponder(s -> address = s);
        to.visible = hasAddress();
        ideas = null;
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
        List<BigItemStack> all = all();
        if (tab == Tab.CRAFT && !search.getValue().isBlank()) { // those that something is missing for come last
            all = new ArrayList<>(all);
            for (Cookbook.Entry e : book().all) if (e.bench().isIn(benches) && (e.out().isComponentsPatchEmpty() || !isIdea(e.out()))) all.add(new BigItemStack(e.out().copyWithCount(1), 0));
        }
        Set<Item> twice = new HashSet<>();
        shown = all.stream().filter(s -> {
            if (tab == Tab.CRAFT && s.stack.isComponentsPatchEmpty() && !twice.add(s.stack.getItem())) return false;
            var id = BuiltInRegistries.ITEM.getKey(s.stack.getItem());
            String name = s.stack.getHoverName().getString().toLowerCase(Locale.ROOT);
            for (String w : words) if (!(w.startsWith("@") ? id.getNamespace().contains(w.substring(1)) : name.contains(w) || id.getPath().contains(w))) return false;
            return true;
        }).toList();
        first = Mth.clamp(first, 0, lastRow());
        if (tab == Tab.CRAFT) {
            think();
            return;
        }
        if (tab == Tab.KEEP) return; // it may have run out just now
        for (BigItemStack o : order) o.count = Math.min(o.count, there(o.stack)); // someone else has been quicker
        order.removeIf(o -> ready() && o.count <= 0);
    }

    private int lastRow() { return Math.max(0, (shown.size() + COLS - 1) / COLS - ROWS); }

    private boolean ready() { return back || known; }

    private List<BigItemStack> all() { return back ? pockets() : tab == Tab.CRAFT ? ideas() : tab == Tab.KEEP ? keepable() : stock; }
    private boolean hasAddress() { return tab == Tab.ORDER || tab == Tab.CRAFT; }

    /** What is in stock, and then what the player has with them and what they have asked for, if there is none of it at the moment. */
    private List<BigItemStack> keepable() {
        List<BigItemStack> all = new ArrayList<>(stock.stream().filter(s -> Returns.fits(s.stack)).toList());
        for (List<BigItemStack> more : List.of(pockets(), order)) for (BigItemStack s : more) if (all.stream().noneMatch(a -> ItemStack.isSameItemSameComponents(a.stack, s.stack))) all.add(new BigItemStack(s.stack, 0));
        return all;
    }

    private static Cookbook book() { return Cookbook.of(Minecraft.getInstance().level); }

    private static List<BigItemStack> ideas() {
        if (ideas == null) ideas = known && benches != 0 ? Plan.ideas(book(), stock, benches).stream().sorted(Comparator.comparing(s -> s.getHoverName().getString())).toList() : List.of();
        List<BigItemStack> l = new ArrayList<>();
        for (ItemStack s : ideas) l.add(new BigItemStack(s.copyWithCount(1), inStock(s)));
        return l;
    }

    private static boolean isIdea(ItemStack s) { return ideas != null && ideas.stream().anyMatch(i -> ItemStack.isSameItemSameComponents(i, s)); }

    /** How the chosen thing would be made, as far as that can be told from here. */
    private void think() {
        parts.clear();
        plan = order.isEmpty() || benches == 0 ? null : new Plan(book(), stock, benches, order.get(0).stack, order.get(0).count);
        if (plan != null) parts.addAll(plan.isGood() ? plan.used : plan.missing);
    }

    private static int inStock(ItemStack s) {
        for (BigItemStack b : stock) if (ItemStack.isSameItemSameComponents(b.stack, s)) return b.count;
        return 0;
    }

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
        if (tab == Tab.CRAFT) {
            if (!order.isEmpty() && !ItemStack.isSameItemSameComponents(order.get(0).stack, what)) order.clear();
            int now = Mth.clamp((order.isEmpty() ? 0 : order.get(0).count) + n, 0, Crafting.MOST);
            order.clear();
            if (now > 0) order.add(new BigItemStack(what.copyWithCount(1), now));
            think();
            click(n > 0);
            return;
        }
        BigItemStack o = null;
        for (BigItemStack b : order) if (ItemStack.isSameItemSameComponents(b.stack, what)) o = b;
        if (o == null) {
            if (n <= 0 || order.size() >= OrderPacket.KINDS) return;
            order.add(o = new BigItemStack(what.copyWithCount(1), 0));
        }
        o.count = Mth.clamp(o.count + n, 0, tab == Tab.KEEP ? Stocked.most(what) : there(what));
        if (o.count == 0) order.remove(o);
        click(n > 0);
    }

    static void click(boolean more) {
        Minecraft.getInstance().getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK.value(), more ? 1.4F : 1.1F, 0.12F));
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
        if (my < top + ORDER_Y || my >= top + ORDER_Y + CELL) return null;
        if (tab == Tab.CRAFT && col > 1) return col - 2 < parts.size() ? parts.get(col - 2) : null;
        return col < order.size() ? order.get(col) : null;
    }

    private boolean overSend(double mx, double my) { return mx >= left + W - 60 && mx < left + W - 8 && my >= top + FOOT_Y + 1 && my < top + FOOT_Y + 15; }

    @Nullable
    private Tab tab(double mx, double my) {
        int x = left + 4;
        if (my >= top - TAB && my < top) for (Tab t : Tab.values()) {
            if (mx >= x && mx < x + tabWidth(t)) return t;
            x += tabWidth(t) + 2;
        }
        return null;
    }

    private static Component tabName(Tab t) { return Component.translatable("create_coglings.order.tab." + t.name().toLowerCase(Locale.ROOT)); }

    private int tabWidth(Tab t) { return font.width(tabName(t)) + 10; }

    private void turn(Tab t) {
        if (tab == t) return;
        tab = t;
        back = t == Tab.BACK;
        order = orders.get(t.ordinal());
        to.visible = hasAddress();
        setFocused(null);
        first = 0;
        sift();
        Minecraft.getInstance().getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.BOOK_PAGE_TURN, 1.2F, 0.5F));
    }

    @Override
    public boolean mouseClicked(double mx, double my, int button) {
        if (tab(mx, my) instanceof Tab t) {
            turn(t);
            return true;
        }
        BigItemStack b = under(mx, my);
        if (b != null && parts.contains(b) && tab == Tab.CRAFT) return true;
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

    private boolean isReady() { return tab == Tab.KEEP ? known : !order.isEmpty() && (tab != Tab.CRAFT || plan != null && plan.isGood()); }

    private void send() {
        if (!isReady()) return;
        PacketDistributor.sendToServer(tab == Tab.CRAFT ? new OrderPacket.Craft(order.get(0), address) : back ? new OrderPacket.Back(List.copyOf(order)) : tab == Tab.KEEP ? new OrderPacket.Keep(List.copyOf(order)) : new OrderPacket.Order(List.copyOf(order), address));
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
        if (b != null && !(tab == Tab.CRAFT && parts.contains(b)) && (order.contains(b) && my >= top + ORDER_Y || hasShiftDown() || hasControlDown())) add(b.stack, sy + sx > 0 ? step(b.stack) : -step(b.stack)); // some systems turn the wheel sideways with Shift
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
        int tx = x + 4;
        for (Tab t : Tab.values()) {
            tab(g, tx, t);
            tx += tabWidth(t) + 2;
        }
        g.fill(x + 1, y, r - 1, b, EDGE);
        g.fill(x, y + 1, r, b - 1, EDGE);
        g.fill(x + 1, y + 1, r - 1, b - 1, BRASS);
        g.fill(x + 2, y + 2, r - 1, b - 1, BRASS_DARK);
        g.fill(x + 3, y + 3, r - 3, b - 3, WOOD);
        well(g, x + 8, y + 20, r - 8, y + 33);
        well(g, x + 7, y + GRID_Y - 1, x + 9 + COLS * CELL, y + GRID_Y + ROWS * CELL + 1);
        well(g, x + 7, y + ORDER_Y - 1, x + 9 + COLS * CELL, y + ORDER_Y + CELL + 1);
        if (hasAddress()) well(g, x + 8, y + FOOT_Y + 1, r - 63, y + FOOT_Y + 15);
    }

    private void tab(GuiGraphics g, int x, Tab t) {
        int y = top - TAB, w = tabWidth(t);
        boolean on = tab == t;
        g.fill(x, y, x + w, top, EDGE);
        g.fill(x + 1, y + 1, x + w - 1, top, on ? BRASS : BRASS_DARK);
        g.fill(x + 2, y + 2, x + w - 2, top, on ? WOOD : EDGE);
        g.drawString(font, tabName(t), x + 5, y + 3, on ? CREAM : FAINT, false);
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
        if (tab == Tab.CRAFT && known && benches == 0) {
            int ly = y + GRID_Y + 34;
            for (var line : font.split(Component.translatable("create_coglings.craft.nobody"), COLS * CELL - 16)) {
                g.drawCenteredString(font, line, x + COLS * CELL / 2, ly, FAINT);
                ly += 10;
            }
        } else if (ready() && shown.isEmpty()) g.drawCenteredString(font, Component.translatable(tab == Tab.CRAFT ? "create_coglings.craft.none" : all().isEmpty() ? back ? "create_coglings.order.no_pockets" : "create_coglings.order.empty" : back ? "create_coglings.order.not_on_you" : "create_coglings.order.none"), x + COLS * CELL / 2, y + GRID_Y + 50, FAINT);
        int bar = x + COLS * CELL + 2, ty = y + GRID_Y + (lastRow() == 0 ? 0 : (ROWS * CELL - thumb()) * first / lastRow());
        g.fill(bar, y + GRID_Y, bar + BAR - 1, y + GRID_Y + ROWS * CELL, SLATE_DARK);
        if (lastRow() > 0) {
            g.fill(bar, ty, bar + BAR - 1, ty + thumb(), BRASS_DARK);
            g.fill(bar, ty, bar + BAR - 2, ty + thumb() - 1, BRASS);
        }
        if (tab == Tab.CRAFT) g.drawString(font, plan == null ? Component.translatable("create_coglings.craft.hint") : Component.translatable(plan.isGood() ? plan.steps.size() == 1 ? "create_coglings.craft.takes" : "create_coglings.craft.takes_steps" : "create_coglings.craft.lacks", plan.steps.size()), x + 1, y + ORDER_Y - 11, plan == null ? FAINT : plan.isGood() ? CREAM : RED, false);
        else if (tab == Tab.KEEP) g.drawString(font, Component.translatable(order.isEmpty() ? "create_coglings.order.keep_hint" : "create_coglings.order.keep"), x + 1, y + ORDER_Y - 11, order.isEmpty() ? FAINT : CREAM, false);
        else g.drawString(font, Component.translatable(back ? order.isEmpty() ? "create_coglings.order.back_hint" : "create_coglings.order.back" : order.isEmpty() ? "create_coglings.order.hint" : "create_coglings.order.yours"), x + 1, y + ORDER_Y - 11, order.isEmpty() ? FAINT : CREAM, false);
        for (int k = 0; k < order.size(); k++) cell(g, order.get(k), x + k * CELL, y + ORDER_Y, order.get(k) == under, false);
        if (tab == Tab.CRAFT && plan != null) {
            g.drawString(font, plan.isGood() ? "←" : "?", x + CELL + 6, y + ORDER_Y + 6, plan.isGood() ? CREAM : RED, false);
            for (int k = 0; k < parts.size() && k < COLS - 2; k++) {
                if (!plan.isGood()) g.fill(x + (k + 2) * CELL, y + ORDER_Y, x + (k + 3) * CELL, y + ORDER_Y + CELL, 0x60D05040);
                cell(g, parts.get(k), x + (k + 2) * CELL, y + ORDER_Y, parts.get(k) == under, false);
            }
        }
        if (!hasAddress()) g.drawString(font, Component.translatable(back ? "create_coglings.order.collected" : "create_coglings.order.keep_when"), x + 1, y + FOOT_Y + 4, FAINT, false);
        boolean on = overSend(mx, my);
        int sx = r - 60, sy = y + FOOT_Y + 1;
        g.fill(sx, sy, r - 8, sy + 14, EDGE);
        g.fill(sx + 1, sy + 1, r - 9, sy + 13, !isReady() ? FRAME : on ? GOLD : BRASS);
        Component send = Component.translatable(tab == Tab.KEEP ? "create_coglings.order.save" : "create_coglings.order.send");
        g.drawString(font, send, sx + (52 - font.width(send)) / 2, sy + 3, 0x3A2412, false);
        if (under != null) {
            List<Component> tip = new ArrayList<>(getTooltipFromItem(Minecraft.getInstance(), under.stack));
            if (tab == Tab.CRAFT && plan != null && order.contains(under)) for (Plan.Step s : plan.steps) tip.add(s.entry().bench().says(s.times() * s.entry().out().getCount(), s.entry().out().getHoverName()).copy().withStyle(ChatFormatting.GOLD));
            if (tab == Tab.CRAFT && parts.contains(under)) tip.add(Component.translatable(plan != null && plan.isGood() ? "create_coglings.craft.used" : "create_coglings.craft.short", under.count).withStyle(plan != null && plan.isGood() ? ChatFormatting.GOLD : ChatFormatting.RED));
            tip.add(Component.translatable(back ? "create_coglings.order.with_you" : "create_coglings.order.there", tab == Tab.CRAFT ? inStock(under.stack) : there(under.stack)).withStyle(ChatFormatting.GRAY));
            g.renderTooltip(font, tip, under.stack.getTooltipImage(), under.stack, mx, my);
        } else if (hasAddress() && to.isMouseOver(mx, my) && !to.isFocused()) g.renderTooltip(font, font.split(Component.translatable("create_coglings.order.address_tip"), 190), mx, my);
    }

    static void cell(GuiGraphics g, BigItemStack s, int x, int y, boolean over, boolean chosen) {
        if (chosen) g.fill(x, y, x + CELL, y + CELL, 0x50FBCC68);
        if (over) g.fill(x, y, x + CELL, y + CELL, 0x30FFFFFF);
        g.renderItem(s.stack, x + 2, y + 1);
        var font = Minecraft.getInstance().font;
        g.renderItemDecorations(font, s.stack, x + 2, y + 1, "");
        if (s.count == 0) return;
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
