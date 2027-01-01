package net.coglings.client;

import java.util.EnumMap;
import java.util.Map;
import net.coglings.Coglings;
import net.coglings.Hat;
import net.coglings.Look;
import net.coglings.ModRegistry;
import net.coglings.entity.Cogling;
import net.coglings.entity.LookMenu;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.components.AbstractButton;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Inventory;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/** Little stages, one for each look, and a row of hats. The one under the mouse starts walking. */
public class LookScreen extends AbstractContainerScreen<LookMenu> {
    private static final ResourceLocation PANEL = Coglings.id("textures/gui/looks.png");
    private static final int COLUMNS = 5, STEP_X = 59, STEP_Y = 61, WIDTH = 57, HEIGHT = 59, PICTURE = HEIGHT - 13;
    /** The size of the sheet, and where the hats are on it. */
    private static final int SHEET_W = 512, SHEET_H = 256, ICONS = 238;
    private static final int CHOSEN = 0xFFFBCC68, HOVER = 0xFFB4BDB4;
    private NameField name;
    private final Map<Look, Cogling> actors = new EnumMap<>(Look.class);

    public LookScreen(LookMenu menu, Inventory inv, Component title) {
        super(menu, inv, title);
        imageWidth = 305;
        imageHeight = 232;
        titleLabelX = 9;
        titleLabelY = 7;
    }

    @Override
    protected void init() {
        super.init();
        for (Look l : Look.values()) {
            if (minecraft.level != null) actors.computeIfAbsent(l, k -> {
                Cogling c = new Cogling(ModRegistry.COGLING.get(), minecraft.level);
                c.setLook(k);
                c.showWound(0.8F);
                menu.dress(c);
                c.tickInScreen(false);
                return c;
            });
            int row = l.ordinal() / COLUMNS, last = Math.min(COLUMNS, Look.values().length - row * COLUMNS); // the last row stands in the middle
            addRenderableWidget(new Stage(leftPos + 6 + (COLUMNS - last) * STEP_X / 2 + l.ordinal() % COLUMNS * STEP_X, topPos + 20 + row * STEP_Y, l));
        }
        int left = titleLabelX + font.width(title) + 10, width = Math.clamp(imageWidth - 7 - left, 80, 170);
        name = addRenderableWidget(new NameField(font, leftPos + imageWidth - 7 - width, topPos + 5, width, Component.translatable("create_coglings.screen.name.hint"), name == null ? menu.name() : name.getValue()));
        name.listen(menu);
        for (Hat h : Hat.values()) addRenderableWidget(new Peg(leftPos + 37 + h.ordinal() * 29, topPos + 204, h));
        addRenderableWidget(new Plate(leftPos + 7, topPos + 204));
    }

    @Override
    protected void containerTick() {
        super.containerTick();
        for (var w : children())
            if (w instanceof Stage s && actors.get(s.look) != null) {
                Cogling c = actors.get(s.look);
                menu.dress(c);
                c.tickInScreen(s.isHovered() || s.isFocused() && minecraft.getLastInputType().isKeyboard());
            }
    }

    @Override
    protected void renderBg(GuiGraphics g, float pt, int mx, int my) {
        g.blit(PANEL, leftPos, topPos, 0, 0, imageWidth, imageHeight, SHEET_W, SHEET_H);
    }

    @Override
    protected void renderLabels(GuiGraphics g, int mx, int my) {
        g.drawString(font, title, titleLabelX, titleLabelY, 0xF4E6C2, false);
    }

    @Override
    public boolean keyPressed(int key, int scan, int mods) {
        return name.takes(this, key, scan, mods) || super.keyPressed(key, scan, mods);
    }

    @Override
    public boolean mouseClicked(double mx, double my, int button) {
        name.leave(this, mx, my);
        return super.mouseClicked(mx, my, button);
    }

    /** Changed here at once, and by the server when the click arrives. */
    private void choose(int button) {
        if (minecraft != null && minecraft.player != null && minecraft.gameMode != null && menu.clickMenuButton(minecraft.player, button))
            minecraft.gameMode.handleInventoryButtonClick(menu.containerId, button);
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

    private class Stage extends AbstractButton {
        private final Look look;

        Stage(int x, int y, Look look) {
            super(x, y, WIDTH, HEIGHT, look.title());
            this.look = look;
        }

        @Override
        public void onPress() { choose(look.ordinal()); }

        @Override
        protected void renderWidget(GuiGraphics g, int mx, int my, float pt) {
            boolean chosen = menu.look() == look;
            if (chosen) g.fill(getX() + 1, getY() + 1, getX() + width - 1, getY() + PICTURE, 0x40FBCC68);
            Cogling c = actors.get(look);
            if (c != null) {
                g.enableScissor(getX() + 1, getY() + 1, getX() + width - 1, getY() + PICTURE);
                pose(c, 205);
                Quaternionf up = new Quaternionf().rotateZ(Mth.PI), tilt = new Quaternionf().rotateX(-0.2F);
                InventoryScreen.renderEntityInInventory(g, getX() + width / 2F, getY() + PICTURE - 6, c.shownHat() == Hat.NONE ? 32 : c.shownHat() == Hat.TOP ? 25 : 27, new Vector3f(), up.mul(tilt), tilt.conjugate(new Quaternionf()), c);
                g.disableScissor();
            }
            g.drawCenteredString(font, getMessage(), getX() + width / 2, getY() + HEIGHT - 10, chosen ? 0xFFEB94 : 0xF4E6C2);
            if (chosen || isHoveredOrFocused()) g.renderOutline(getX(), getY(), width, height, chosen ? CHOSEN : HOVER);
        }

        private void pose(Cogling c, float yaw) {
            c.faceYaw(yaw);
            c.yRotO = c.yBodyRotO = c.yHeadRotO = yaw;
        }

        @Override
        protected void updateWidgetNarration(NarrationElementOutput out) {
            defaultButtonNarrationText(out);
        }
    }
}
