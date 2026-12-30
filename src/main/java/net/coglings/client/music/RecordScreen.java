package net.coglings.client.music;

import com.mojang.blaze3d.platform.InputConstants;
import java.util.List;
import java.util.Locale;
import javax.annotation.Nullable;
import net.coglings.record.RecordMenu;
import net.coglings.record.Records;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractButton;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;

/** Everything that can be pressed onto a blank record, with a search, and a button to listen to it first. Drawn in the colours of the look screen. */
public class RecordScreen extends AbstractContainerScreen<RecordMenu> {
    private static final int ROWS = 11, ROW = 12, LIST_Y = 38, BAR = 6;
    private static final int EDGE = 0xFF5B3A1E, BRASS = 0xFFD9A441, BRASS_DARK = 0xFF9A6A2B, WOOD = 0xFF4A3021, SLATE = 0xFF3B4048, SLATE_DARK = 0xFF2C3036, FRAME = 0xFF7C8580, CREAM = 0xF4E6C2, FAINT = 0xA9A08A, CHOSEN = 0xFFFBCC68;

    private EditBox search;
    private Knob listen, press;
    private List<RecordMenu.Choice> shown = List.of();
    private int known = -1, top;
    private boolean dragging;
    @Nullable private RecordMenu.Choice chosen, heard;
    @Nullable private TuneSounds.Sample sample;

    public RecordScreen(RecordMenu menu, Inventory inv, Component title) {
        super(menu, inv, title);
        imageWidth = 252;
        imageHeight = LIST_Y + ROWS * ROW + 32;
        titleLabelX = 9;
        titleLabelY = 7;
    }

    @Override
    protected void init() {
        super.init();
        String text = search == null ? "" : search.getValue();
        search = addRenderableWidget(new EditBox(font, leftPos + 12, topPos + 25, imageWidth - 24, 10, Component.translatable("create_coglings.screen.search")));
        search.setBordered(false);
        search.setMaxLength(50);
        search.setTextColor(CREAM);

        search.setValue(text);
        search.setResponder(s -> { known = -1; top = 0; });
        listen = addRenderableWidget(new Knob(leftPos + 8, topPos + imageHeight - 25, 68, this::listen));
        press = addRenderableWidget(new Knob(leftPos + 80, topPos + imageHeight - 25, 68, this::press));
        setInitialFocus(search);
    }

    @Override
    protected void containerTick() {
        super.containerTick();
        if (known != menu.choices.size()) {
            known = menu.choices.size();
            String want = search.getValue().toLowerCase(Locale.ROOT).strip();
            shown = menu.choices.stream().filter(c -> want.isEmpty() || c.title().getString().toLowerCase(Locale.ROOT).contains(want)).toList();
            if (!shown.contains(chosen)) chosen = shown.isEmpty() ? null : shown.get(0);
        }
        top = Mth.clamp(top, 0, Math.max(0, shown.size() - ROWS));
        if (sample != null && !minecraft.getSoundManager().isActive(sample)) quiet();
        listen.active = chosen != null;
        press.active = chosen != null && menu.blanks() > 0;
        listen.setMessage(Component.translatable(sample != null && heard == chosen ? "create_coglings.screen.stop" : "create_coglings.screen.listen"));
        press.setMessage(Component.translatable("create_coglings.screen.press"));
    }

    private void quiet() {
        if (sample != null) minecraft.getSoundManager().stop(sample);
        sample = null;
        heard = null;
    }

    private void listen() {
        boolean stop = sample != null && heard == chosen;
        quiet();
        if (stop || chosen == null || minecraft.level == null) return;
        var song = chosen.melody() ? null : minecraft.level.registryAccess().registryOrThrow(Registries.JUKEBOX_SONG).get(ResourceKey.create(Registries.JUKEBOX_SONG, chosen.id()));
        if (!chosen.melody() && song == null) return;
        heard = chosen;
        sample = new TuneSounds.Sample(chosen.melody() ? net.coglings.Coglings.id(Records.MELODIES) : song.soundEvent().value().getLocation(), chosen.melody() ? chosen.id() : null);
        minecraft.getSoundManager().play(sample);
    }

    private void press() {
        int i = menu.choices.indexOf(chosen);
        if (i >= 0 && minecraft.gameMode != null) minecraft.gameMode.handleInventoryButtonClick(menu.containerId, i);
    }

    @Override
    public void removed() {
        quiet();
        super.removed();
    }

    // ------------------------------------------------------------------------------------------------ mouse and keys

    private int listX() { return leftPos + 8; }
    private int listWidth() { return imageWidth - 16 - BAR - 1; }

    @Override
    public boolean mouseClicked(double mx, double my, int button) {
        int row = Mth.floor((my - topPos - LIST_Y) / ROW);
        if (row >= 0 && row < ROWS && my >= topPos + LIST_Y) {
            if (mx >= listX() && mx < listX() + listWidth() && top + row < shown.size()) {
                RecordMenu.Choice c = shown.get(top + row);
                minecraft.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK.value(), 1.4F, 0.15F));
                chosen = c;
                return true;
            }
            if (mx >= listX() + listWidth() && mx < leftPos + imageWidth - 6) {
                dragging = true;
                return mouseDragged(mx, my, button, 0, 0);
            }
        }
        return super.mouseClicked(mx, my, button);
    }

    @Override
    public boolean mouseDragged(double mx, double my, int button, double dx, double dy) {
        if (!dragging) return super.mouseDragged(mx, my, button, dx, dy);
        top = Mth.clamp((int) Math.round((my - topPos - LIST_Y - thumb() / 2.0) / Math.max(1, ROWS * ROW - thumb()) * (shown.size() - ROWS)), 0, Math.max(0, shown.size() - ROWS));
        return true;
    }

    @Override
    public boolean mouseReleased(double mx, double my, int button) {
        dragging = false;
        return super.mouseReleased(mx, my, button);
    }

    @Override
    public boolean mouseScrolled(double mx, double my, double sx, double sy) {
        top = Mth.clamp(top - (int) Math.signum(sy) * 3, 0, Math.max(0, shown.size() - ROWS));
        return true;
    }

    @Override
    public boolean keyPressed(int key, int scan, int mods) {
        if (key == InputConstants.KEY_ESCAPE) return super.keyPressed(key, scan, mods);
        if (key == InputConstants.KEY_DOWN || key == InputConstants.KEY_UP) {
            if (shown.isEmpty()) return true;
            int i = Mth.clamp(shown.indexOf(chosen) + (key == InputConstants.KEY_DOWN ? 1 : -1), 0, shown.size() - 1);
            chosen = shown.get(i);
            top = Mth.clamp(top, i - ROWS + 1, i);
            return true;
        }
        // the letters belong to the search, also the one that closes the inventory
        return search.isFocused() ? search.keyPressed(key, scan, mods) || key != InputConstants.KEY_TAB || super.keyPressed(key, scan, mods) : super.keyPressed(key, scan, mods);
    }

    // ------------------------------------------------------------------------------------------------ drawing

    private int thumb() { return Math.max(12, ROWS * ROW * ROWS / Math.max(ROWS, shown.size())); }

    @Override
    protected void renderBg(GuiGraphics g, float pt, int mx, int my) {
        int x = leftPos, y = topPos, r = x + imageWidth, b = y + imageHeight;
        g.fill(x + 1, y, r - 1, b, EDGE);
        g.fill(x, y + 1, r, b - 1, EDGE);
        g.fill(x + 1, y + 1, r - 1, b - 1, BRASS);
        g.fill(x + 2, y + 2, r - 1, b - 1, BRASS_DARK);
        g.fill(x + 3, y + 3, r - 3, b - 3, WOOD);
        well(g, x + 7, y + 21, r - 7, y + 35);
        if (search.getValue().isEmpty()) g.drawString(font, search.getMessage(), x + 17, y + 25, FAINT, false);
        well(g, x + 7, y + LIST_Y - 1, r - 7, y + LIST_Y + ROWS * ROW + 1);
        for (int i = 0; i < ROWS && top + i < shown.size(); i++) {
            RecordMenu.Choice c = shown.get(top + i);
            int ry = y + LIST_Y + i * ROW, rx = listX();
            boolean over = mx >= rx && mx < rx + listWidth() && my >= ry && my < ry + ROW;
            if (i % 2 == 1) g.fill(rx, ry, rx + listWidth(), ry + ROW, 0x18FFFFFF);
            if (c == chosen) g.fill(rx, ry, rx + listWidth(), ry + ROW, 0x50FBCC68);
            else if (over) g.fill(rx, ry, rx + listWidth(), ry + ROW, 0x30FFFFFF);
            // a small disc with the colour of its label
            int label = 0xFF000000 | Records.colour(c.melody() ? melody(c) : Records.of(c.id()));
            g.fill(rx + 3, ry + 2, rx + 10, ry + 10, 0xFF17181B);
            g.fill(rx + 2, ry + 3, rx + 11, ry + 9, 0xFF17181B);
            g.fill(rx + 5, ry + 4, rx + 8, ry + 8, label);
            if (c == heard) g.drawString(font, "\u266A", rx + listWidth() - 9, ry + 2, 0xE59BD9, false);
            String time = c.seconds() <= 0 ? "" : String.format(Locale.ROOT, "%d:%02d", c.seconds() / 60, c.seconds() % 60);
            int right = listWidth() - 12 - font.width(time);
            g.drawString(font, time, rx + right, ry + 2, FAINT, false);
            String name = c.title().getString();
            int room = right - 18;
            if (font.width(name) > room) name = font.plainSubstrByWidth(name, room - font.width("...")) + "...";
            g.drawString(font, name, rx + 15, ry + 2, c == chosen ? 0xFFEB94 : CREAM, false);
        }
        if (shown.isEmpty()) g.drawCenteredString(font, Component.translatable("create_coglings.screen.no_music"), x + imageWidth / 2, y + LIST_Y + 50, FAINT);
        int bx = listX() + listWidth() + 1, ty = y + LIST_Y + (shown.size() <= ROWS ? 0 : (ROWS * ROW - thumb()) * top / (shown.size() - ROWS));
        g.fill(bx, y + LIST_Y, bx + BAR, y + LIST_Y + ROWS * ROW, SLATE_DARK);
        if (shown.size() > ROWS) {
            g.fill(bx, ty, bx + BAR, ty + thumb(), BRASS_DARK);
            g.fill(bx, ty, bx + BAR - 1, ty + thumb() - 1, BRASS);
        }
    }

    private static ItemStack melody(RecordMenu.Choice c) {
        ItemStack s = new ItemStack(Records.RECORD.get());
        s.set(Records.MELODY.get(), new net.coglings.record.Pressed(c.id(), ""));
        return s;
    }

    private static void well(GuiGraphics g, int x, int y, int r, int b) {
        g.fill(x, y, r, b, FRAME);
        g.fill(x, y, r - 1, b - 1, SLATE_DARK);
        g.fill(x + 1, y + 1, r - 1, b - 1, SLATE);
    }

    @Override
    protected void renderLabels(GuiGraphics g, int mx, int my) {
        g.drawString(font, title, titleLabelX, titleLabelY, CREAM, false);
        Component left = Component.translatable("create_coglings.screen.blanks", menu.blanks());
        g.renderItem(new ItemStack(Records.BLANK.get()), imageWidth - 26, imageHeight - 25);
        g.drawString(font, left, imageWidth - 30 - font.width(left), imageHeight - 20, FAINT, false);
    }

    private class Knob extends AbstractButton {
        private final Runnable does;

        Knob(int x, int y, int width, Runnable does) {
            super(x, y, width, 18, Component.empty());
            this.does = does;
        }

        @Override public void onPress() { does.run(); }

        @Override
        protected void renderWidget(GuiGraphics g, int mx, int my, float pt) {
            int x = getX(), y = getY(), r = x + width, b = y + height;
            g.fill(x, y, r, b, EDGE);
            g.fill(x + 1, y + 1, r - 1, b - 1, active ? BRASS_DARK : 0xFF6B6250);
            g.fill(x + 1, y + 1, r - 2, b - 2, !active ? 0xFF7D735E : isHoveredOrFocused() ? CHOSEN : BRASS);
            g.drawString(font, getMessage(), x + (width - font.width(getMessage())) / 2, y + 5, active ? 0x3A2412 : 0x4A4436, false);
        }

        @Override protected void updateWidgetNarration(NarrationElementOutput out) { defaultButtonNarrationText(out); }
    }
}
