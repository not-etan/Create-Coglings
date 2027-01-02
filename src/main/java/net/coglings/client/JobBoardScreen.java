package net.coglings.client;

import javax.annotation.Nullable;
import net.coglings.Upgrade;
import net.coglings.board.JobBoardBlockEntity;
import net.coglings.board.JobBoardMenu;
import net.coglings.card.PunchCardItem;
import net.coglings.card.Trade;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;

/** The cards pinned to a Job Board, one line each: the card, its job, how many work on it, by day or by night, and how many are wanted. On top the name of the workplace. Drawn without a texture. */
public class JobBoardScreen extends AbstractContainerScreen<JobBoardMenu> {
    private static final int EDGE = 0xFF5B3A1E, BRASS = 0xFFD9A441, BRASS_DARK = 0xFF9A6A2B, WOOD = 0xFF4A3021, SLATE = 0xFF3B4048, SLATE_DARK = 0xFF2C3036, FRAME = 0xFF7C8580, CREAM = 0xF4E6C2, FAINT = 0xA9A08A;
    /** The small buttons of a line, from the left edge. */
    private static final int SHIFT = 118, LESS = 132, MORE = 156, KNOB = 12;

    private static final int SUN = 0xFFFFD34D, MOON = 0xFFC9D6F2, DUSK = 0xFF55504A;
    private static final String[] SUN_SHAPE = {"...#....", ".#...#..", "..###...", "#.###.#.", "..###...", ".#...#..", "...#...."}, MOON_SHAPE = {"..##....", ".##.....", "##......", "##......", "###...#.", ".#####..", "..###..."};
    private NameField name;

    public JobBoardScreen(JobBoardMenu menu, Inventory inv, Component title) {
        super(menu, inv, title);
        imageWidth = 176;
        imageHeight = JobBoardMenu.INV_Y + 58 + 18 + 7;
        titleLabelX = 8;
        titleLabelY = 6;
        inventoryLabelX = 8;
        inventoryLabelY = JobBoardMenu.INV_Y - 11;
    }

    @Override
    protected void init() {
        super.init();
        name = addRenderableWidget(new NameField(font, leftPos + 7, topPos + 4, imageWidth - 14, Component.translatable("create_coglings.board.name"), name == null ? menu.name() : name.getValue()));
        name.setMaxLength(JobBoardBlockEntity.LONGEST);
        name.listen(menu.containerId);
    }

    @Override
    public boolean keyPressed(int key, int scan, int mods) { return name.takes(this, key, scan, mods) || super.keyPressed(key, scan, mods); }

    private int rowY(int i) { return topPos + JobBoardMenu.TOP + i * JobBoardMenu.ROW; }

    private boolean over(int x, int y, double mx, double my) { return mx >= x && mx < x + KNOB && my >= y && my < y + KNOB; }

    @Override
    public boolean mouseClicked(double mx, double my, int button) {
        name.leave(this, mx, my);
        for (int i = 0; i < JobBoardBlockEntity.SLOTS; i++) {
            if (menu.getSlot(i).getItem().isEmpty()) continue;
            int y = rowY(i) + 3;
            if (over(leftPos + SHIFT, y, mx, my) && !JobBoardBlockEntity.isOnlyKept(menu.getSlot(i).getItem()) && minecraft != null && minecraft.gameMode != null) {
                minecraft.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK.value(), 1F, 0.2F));
                minecraft.gameMode.handleInventoryButtonClick(menu.containerId, JobBoardMenu.SHIFTS + i);
                return true;
            }
            int which = over(leftPos + LESS, y, mx, my) ? 0 : over(leftPos + MORE, y, mx, my) ? 1 : -1;
            if (which < 0 || minecraft == null || minecraft.gameMode == null) continue;
            minecraft.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK.value(), which == 1 ? 1.2F : 0.9F, 0.2F));
            minecraft.gameMode.handleInventoryButtonClick(menu.containerId, i * 2 + which);
            return true;
        }
        return super.mouseClicked(mx, my, button);
    }

    @Override
    public void render(GuiGraphics g, int mx, int my, float pt) {
        super.render(g, mx, my, pt);
        for (int i = 0; i < JobBoardBlockEntity.SLOTS; i++) {
            ItemStack card = menu.getSlot(i).getItem();
            if (!card.isEmpty()) {
                if (!JobBoardBlockEntity.isOnlyKept(card) && over(leftPos + SHIFT, rowY(i) + 3, mx, my)) g.renderTooltip(font, Component.translatable("create_coglings.board.shift." + menu.shift(i)), mx, my);
                if (font.width(PunchCardItem.shortLabel(card)) > ROOM && mx >= leftPos + 30 && mx < leftPos + 30 + ROOM && my >= rowY(i) && my < rowY(i) + 9) g.renderTooltip(font, PunchCardItem.shortLabel(card), mx, my);
            }
            if (menu.helpers(i) > 0 && mx >= partX(i) && mx < partX(i) + 14 && my >= rowY(i) + 9 && my < rowY(i) + 18) g.renderTooltip(font, Component.translatable("create_coglings.board.helpers", menu.helpers(i)), mx, my);
            Upgrade u = asked(i);
            int x = partX(i), y = rowY(i) + 9;
            if (u == null) continue;
            g.pose().pushPose();
            g.pose().translate(x, y, 0);
            g.pose().scale(0.625F, 0.625F, 1);
            g.renderItem(u.item().getDefaultInstance(), 0, 0);
            g.pose().popPose();
            if (mx >= x && mx < x + 10 && my >= y && my < y + 10) g.renderTooltip(font, Component.translatable("create_coglings.board.needs", u.item().getDescription()), mx, my);
        }
        renderTooltip(g, mx, my);
    }

    /** How wide the name of a card may be. */
    private static final int ROOM = SHIFT - 32;

    /** Its shift has not begun yet. */
    private boolean isOff(int i) { return minecraft != null && menu.wanted(i) > 0 && !JobBoardBlockEntity.isOn(menu.shift(i), minecraft.level); }

    /** What a Cogling must have built in to take this card, as long as a place is open. */
    @Nullable
    private Upgrade asked(int i) {
        ItemStack card = menu.getSlot(i).getItem();
        return card.isEmpty() || isOff(i) || menu.taken(i) + menu.helpers(i) >= menu.wanted(i) || menu.helpers(i) > 0 ? null : Trade.part(PunchCardItem.read(card));
    }

    private int partX(int i) { return leftPos + 33 + font.width(Component.translatable("create_coglings.board.hands", menu.taken(i), menu.wanted(i))); }

    @Override
    protected void renderBg(GuiGraphics g, float pt, int mx, int my) {
        int x = leftPos, y = topPos, r = x + imageWidth, b = y + imageHeight;
        g.fill(x + 1, y, r - 1, b, EDGE);
        g.fill(x, y + 1, r, b - 1, EDGE);
        g.fill(x + 1, y + 1, r - 1, b - 1, BRASS);
        g.fill(x + 2, y + 2, r - 1, b - 1, BRASS_DARK);
        g.fill(x + 3, y + 3, r - 3, b - 3, WOOD);
        for (int i = 0; i < JobBoardBlockEntity.SLOTS; i++) {
            int ry = rowY(i);
            well(g, x + JobBoardMenu.CARD_X - 1, ry, x + JobBoardMenu.CARD_X + 17, ry + 18);
            ItemStack card = menu.getSlot(i).getItem();
            if (card.isEmpty()) {
                if (i == firstEmpty()) g.drawString(font, Component.translatable("create_coglings.board.put_card"), x + 30, ry + 5, FAINT, false);
                continue;
            }
            int have = menu.taken(i), want = menu.wanted(i);
            String label = PunchCardItem.shortLabel(card).getString();
            g.drawString(font, font.width(label) <= ROOM ? label : font.plainSubstrByWidth(label, ROOM - 5) + "..", x + 30, ry + 1, CREAM, false);
            boolean off = isOff(i);
            if (menu.helpers(i) > 0) g.drawString(font, "+" + menu.helpers(i), partX(i), ry + 10, 0x8FD16A, false);
            g.drawString(font, off ? Component.translatable("create_coglings.place.off") : want == 0 ? Component.translatable("create_coglings.board.kept") : Component.translatable("create_coglings.board.hands", have, want), x + 30, ry + 10, off || want == 0 ? FAINT : have >= want ? 0x8FD16A : 0xFFB347, false);
            if (!JobBoardBlockEntity.isOnlyKept(card)) sky(g, x + SHIFT, ry + 3, menu.shift(i), over(x + SHIFT, ry + 3, mx, my));
            knob(g, x + LESS, ry + 3, "-", want > 0, mx, my);
            String n = Integer.toString(want);
            g.drawString(font, n, x + LESS + KNOB + (MORE - LESS - KNOB - font.width(n)) / 2 + 1, ry + 5, CREAM, false);
            knob(g, x + MORE, ry + 3, "+", want < JobBoardBlockEntity.MOST && !JobBoardBlockEntity.isOnlyKept(card), mx, my);
        }
        int iy = y + JobBoardMenu.INV_Y;
        for (int row = 0; row < 3; row++) for (int col = 0; col < 9; col++) well(g, x + JobBoardMenu.INV_X + col * 18 - 1, iy + row * 18 - 1, x + JobBoardMenu.INV_X + col * 18 + 17, iy + row * 18 + 17);
        for (int col = 0; col < 9; col++) well(g, x + JobBoardMenu.INV_X + col * 18 - 1, iy + 57, x + JobBoardMenu.INV_X + col * 18 + 17, iy + 75);
    }

    private int firstEmpty() {
        for (int i = 0; i < JobBoardBlockEntity.SLOTS; i++) if (menu.getSlot(i).getItem().isEmpty()) return i;
        return -1;
    }

    private void knob(GuiGraphics g, int x, int y, String sign, boolean active, int mx, int my) {
        g.fill(x, y, x + KNOB, y + KNOB, EDGE);
        g.fill(x + 1, y + 1, x + KNOB - 1, y + KNOB - 1, active ? BRASS_DARK : 0xFF6B6250);
        g.fill(x + 1, y + 1, x + KNOB - 2, y + KNOB - 2, !active ? 0xFF7D735E : over(x, y, mx, my) ? 0xFFFBCC68 : BRASS);
        g.drawString(font, sign, x + (KNOB - font.width(sign)) / 2, y + 2, active ? 0x3A2412 : 0x4A4436, false);
    }

    /** Sun, moon, or both: when the card is worked on. What it is not worked on at stays dark. */
    private static void sky(GuiGraphics g, int x, int y, int shift, boolean over) {
        g.fill(x, y, x + KNOB, y + KNOB, over ? 0xFFFBCC68 : EDGE);
        g.fill(x + 1, y + 1, x + KNOB - 1, y + KNOB - 1, 0xFF22262E);
        if (shift != JobBoardBlockEntity.ALWAYS) shape(g, shift == JobBoardBlockEntity.DAY ? SUN_SHAPE : MOON_SHAPE, x + 3, y + 3, 0, 7, shift == JobBoardBlockEntity.DAY ? SUN : MOON);
        else { // the left half of the sun and the right half of a round moon
            shape(g, SUN_SHAPE, x + 2, y + 3, 0, 4, SUN);
            g.fill(x + 6, y + 2, x + 7, y + 10, DUSK);
            g.fill(x + 7, y + 4, x + 9, y + 8, MOON);
            g.fill(x + 9, y + 5, x + 10, y + 7, MOON);
        }
    }

    private static void shape(GuiGraphics g, String[] rows, int x, int y, int from, int to, int color) {
        for (int j = 0; j < rows.length; j++) for (int k = from; k < to; k++) if (rows[j].charAt(k) == '#') g.fill(x + k, y + j, x + k + 1, y + j + 1, color);
    }

    private static void well(GuiGraphics g, int x, int y, int r, int b) {
        g.fill(x, y, r, b, FRAME);
        g.fill(x, y, r - 1, b - 1, SLATE_DARK);
        g.fill(x + 1, y + 1, r - 1, b - 1, SLATE);
    }

    @Override
    protected void renderLabels(GuiGraphics g, int mx, int my) {
        g.drawString(font, playerInventoryTitle, inventoryLabelX, inventoryLabelY, FAINT, false);
    }
}
