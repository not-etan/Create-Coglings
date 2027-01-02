package net.coglings.client;

import com.mojang.blaze3d.platform.InputConstants;
import com.simibubi.create.content.logistics.BigItemStack;
import java.util.ArrayList;
import java.util.List;
import javax.annotation.Nullable;
import net.coglings.order.Dishes;
import net.coglings.order.MenuPacket;
import net.coglings.order.OrderPacket;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.network.PacketDistributor;

/** A steward's menu: a sheet of paper on a brass board. What is ready comes first, with its number; the rest would be made for the guest. */
public class MenuScreen extends Screen {
    private static final int COLS = 9, ROWS = 5, CELL = 20, GRID_Y = 30, W = COLS * CELL + 24, ORDER_Y = GRID_Y + ROWS * CELL + 18, H = ORDER_Y + CELL + 28;
    private static final int EDGE = 0xFF5B3A1E, BRASS = 0xFFD9A441, BRASS_DARK = 0xFF9A6A2B, GOLD = 0xFFFBCC68, PAPER = 0xFFF4E6C2, PAPER_DARK = 0xFFE3CF9F, GREY = 0xFFB9AE93, INK = 0x3A2412, FAINT = 0x8A7350;

    private final MenuPacket.Menu menu;
    private final List<BigItemStack> dishes = new ArrayList<>(), order = new ArrayList<>();
    private int left, top, first;

    public MenuScreen(MenuPacket.Menu menu) {
        super(Component.translatable("create_coglings.menu.title"));
        this.menu = menu;
        dishes.addAll(menu.ready());
        for (ItemStack s : menu.fresh()) dishes.add(new BigItemStack(s, 0));
    }

    public static void open(MenuPacket.Menu m) { Minecraft.getInstance().setScreen(new MenuScreen(m)); }

    @Override
    protected void init() {
        left = (width - W) / 2;
        top = (height - H) / 2;
    }

    @Override public boolean isPauseScreen() { return false; }

    /** The steward has gone, or the guest has. */
    @Override
    public void tick() {
        var p = Minecraft.getInstance().player;
        var c = Minecraft.getInstance().level.getEntity(menu.steward());
        if (c == null || p.distanceToSqr(c) > 32 * 32) onClose();
    }

    private int lastRow() { return Math.max(0, (dishes.size() + COLS - 1) / COLS - ROWS); }

    private int chosen() { return order.stream().mapToInt(o -> o.count).sum(); }

    private void add(ItemStack what, int n) {
        BigItemStack o = null;
        for (BigItemStack b : order) if (ItemStack.isSameItemSameComponents(b.stack, what)) o = b;
        if (n > 0) n = Math.min(n, Dishes.MOST - chosen());
        if (n == 0 || o == null && (n < 0 || order.size() >= OrderPacket.KINDS)) return;
        if (o == null) order.add(o = new BigItemStack(what.copyWithCount(1), 0));
        o.count += n;
        if (o.count <= 0) order.remove(o);
        OrderScreen.click(n > 0);
    }

    @Nullable
    private BigItemStack under(double mx, double my) {
        int col = Mth.floor((mx - left - 12) / CELL), row = Mth.floor((my - top - GRID_Y) / CELL);
        if (col < 0 || col >= COLS) return null;
        if (row >= 0 && row < ROWS) {
            int k = (first + row) * COLS + col;
            return k < dishes.size() ? dishes.get(k) : null;
        }
        return my >= top + ORDER_Y && my < top + ORDER_Y + CELL && col < order.size() ? order.get(col) : null;
    }

    private boolean overSend(double mx, double my) { return mx >= left + W - 72 && mx < left + W - 12 && my >= top + H - 22 && my < top + H - 8; }

    @Override
    public boolean mouseClicked(double mx, double my, int button) {
        BigItemStack b = under(mx, my);
        if (b != null) add(b.stack, button == InputConstants.MOUSE_BUTTON_RIGHT ? -1 : 1);
        else if (overSend(mx, my)) send();
        else return super.mouseClicked(mx, my, button);
        return true;
    }

    @Override
    public boolean mouseScrolled(double mx, double my, double sx, double sy) {
        BigItemStack b = under(mx, my);
        if (b != null && my >= top + ORDER_Y) add(b.stack, sy > 0 ? 1 : -1);
        else first = Mth.clamp(first - (int) Math.signum(sy), 0, lastRow());
        return true;
    }

    @Override
    public boolean keyPressed(int key, int scan, int mods) {
        if (key == InputConstants.KEY_RETURN || key == InputConstants.KEY_NUMPADENTER) {
            send();
            return true;
        }
        if (Minecraft.getInstance().options.keyInventory.matches(key, scan)) {
            onClose();
            return true;
        }
        return super.keyPressed(key, scan, mods);
    }

    private void send() {
        if (order.isEmpty()) return;
        PacketDistributor.sendToServer(new MenuPacket.Choice(menu.steward(), List.copyOf(order)));
        onClose();
    }

    @Override
    public void renderBackground(GuiGraphics g, int mx, int my, float pt) {
        super.renderBackground(g, mx, my, pt);
        int x = left, y = top, r = x + W, b = y + H;
        g.fill(x + 1, y, r - 1, b, EDGE);
        g.fill(x, y + 1, r, b - 1, EDGE);
        g.fill(x + 1, y + 1, r - 1, b - 1, BRASS);
        g.fill(x + 2, y + 2, r - 1, b - 1, BRASS_DARK);
        g.fill(x + 4, y + 4, r - 4, b - 4, PAPER);
        g.fill(x + W / 2 - 22, y - 4, x + W / 2 + 22, y + 7, EDGE); // the clip
        g.fill(x + W / 2 - 21, y - 3, x + W / 2 + 21, y + 6, BRASS);
        g.fill(x + W / 2 - 20, y - 2, x + W / 2 + 21, y + 6, GOLD);
        g.fill(x + 12, y + 24, r - 12, y + 25, PAPER_DARK);
        g.fill(x + 11, y + ORDER_Y - 1, r - 11, y + ORDER_Y + CELL + 1, PAPER_DARK);
    }

    @Override
    public void render(GuiGraphics g, int mx, int my, float pt) {
        super.render(g, mx, my, pt);
        int x = left + 12, y = top;
        g.drawString(font, title, left + (W - font.width(title)) / 2, y + 12, INK, false);
        BigItemStack under = under(mx, my);
        for (int k = 0; k < ROWS * COLS && first * COLS + k < dishes.size(); k++) {
            BigItemStack s = dishes.get(first * COLS + k);
            OrderScreen.cell(g, s, x + k % COLS * CELL, y + GRID_Y + k / COLS * CELL, s == under, order.stream().anyMatch(o -> ItemStack.isSameItemSameComponents(o.stack, s.stack)));
        }
        if (dishes.isEmpty()) g.drawWordWrap(font, Component.translatable("create_coglings.menu.nothing"), x + 10, y + GRID_Y + 36, COLS * CELL - 20, FAINT);
        if (lastRow() > 0) { // a slim bar at the edge of the paper
            int all = ROWS * CELL, thumb = Math.max(10, all * ROWS / (ROWS + lastRow())), ty = y + GRID_Y + (all - thumb) * first / lastRow();
            g.fill(left + W - 9, y + GRID_Y, left + W - 6, y + GRID_Y + all, PAPER_DARK);
            g.fill(left + W - 9, ty, left + W - 6, ty + thumb, BRASS_DARK);
        }
        g.drawString(font, Component.translatable("create_coglings.menu.order", chosen(), Dishes.MOST), x, y + ORDER_Y - 11, order.isEmpty() ? FAINT : INK, false);
        for (int k = 0; k < order.size(); k++) OrderScreen.cell(g, order.get(k), x + k * CELL, y + ORDER_Y, order.get(k) == under, false);
        int sx = left + W - 72, sy = y + H - 22;
        g.fill(sx, sy, sx + 60, sy + 14, EDGE);
        g.fill(sx + 1, sy + 1, sx + 59, sy + 13, order.isEmpty() ? GREY : overSend(mx, my) ? GOLD : BRASS);
        Component send = Component.translatable("create_coglings.menu.send");
        g.drawString(font, send, sx + (60 - font.width(send)) / 2, sy + 3, INK, false);
        if (under == null) return;
        List<Component> tip = new ArrayList<>(getTooltipFromItem(Minecraft.getInstance(), under.stack));
        int there = menu.ready().stream().filter(r -> ItemStack.isSameItemSameComponents(r.stack, under.stack)).mapToInt(r -> r.count).sum();
        tip.add((there > 0 ? Component.translatable("create_coglings.menu.ready", there) : Component.translatable("create_coglings.menu.fresh")).withStyle(there > 0 ? ChatFormatting.GRAY : ChatFormatting.GOLD));
        g.renderTooltip(font, tip, under.stack.getTooltipImage(), under.stack, mx, my);
    }
}
