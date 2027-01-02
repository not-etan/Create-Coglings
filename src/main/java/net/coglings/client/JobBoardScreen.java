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

/** The cards pinned to a Job Board, one line each: the card, its job, how many work on it, and how many are wanted. Drawn without a texture. */
public class JobBoardScreen extends AbstractContainerScreen<JobBoardMenu> {
    private static final int EDGE = 0xFF5B3A1E, BRASS = 0xFFD9A441, BRASS_DARK = 0xFF9A6A2B, WOOD = 0xFF4A3021, SLATE = 0xFF3B4048, SLATE_DARK = 0xFF2C3036, FRAME = 0xFF7C8580, CREAM = 0xF4E6C2, FAINT = 0xA9A08A;
    /** The two small buttons of a line, from the left edge. */
    private static final int LESS = 132, MORE = 156, KNOB = 12;

    public JobBoardScreen(JobBoardMenu menu, Inventory inv, Component title) {
        super(menu, inv, title);
        imageWidth = 176;
        imageHeight = JobBoardMenu.INV_Y + 58 + 18 + 7;
        titleLabelX = 8;
        titleLabelY = 6;
        inventoryLabelX = 8;
        inventoryLabelY = JobBoardMenu.INV_Y - 11;
    }

    private int rowY(int i) { return topPos + JobBoardMenu.TOP + i * JobBoardMenu.ROW; }

    private boolean over(int x, int y, double mx, double my) { return mx >= x && mx < x + KNOB && my >= y && my < y + KNOB; }

    @Override
    public boolean mouseClicked(double mx, double my, int button) {
        for (int i = 0; i < JobBoardBlockEntity.SLOTS; i++) {
            if (menu.getSlot(i).getItem().isEmpty()) continue;
            int y = rowY(i) + 3;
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

    /** What a Cogling must have built in to take this card, as long as a place is open. */
    @Nullable
    private Upgrade asked(int i) {
        ItemStack card = menu.getSlot(i).getItem();
        return card.isEmpty() || menu.taken(i) >= menu.wanted(i) ? null : Trade.part(PunchCardItem.read(card));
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
            g.drawString(font, PunchCardItem.shortLabel(card), x + 30, ry + 1, CREAM, false);
            g.drawString(font, want == 0 ? Component.translatable("create_coglings.board.kept") : Component.translatable("create_coglings.board.hands", have, want), x + 30, ry + 10, want == 0 ? FAINT : have >= want ? 0x8FD16A : 0xFFB347, false);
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

    private static void well(GuiGraphics g, int x, int y, int r, int b) {
        g.fill(x, y, r, b, FRAME);
        g.fill(x, y, r - 1, b - 1, SLATE_DARK);
        g.fill(x + 1, y + 1, r - 1, b - 1, SLATE);
    }

    @Override
    protected void renderLabels(GuiGraphics g, int mx, int my) {
        g.drawString(font, title, titleLabelX, titleLabelY, CREAM, false);
        g.drawString(font, playerInventoryTitle, inventoryLabelX, inventoryLabelY, FAINT, false);
    }
}
