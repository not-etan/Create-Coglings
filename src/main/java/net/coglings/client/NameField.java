package net.coglings.client;

import com.mojang.blaze3d.platform.InputConstants;
import net.coglings.entity.LookMenu;
import net.coglings.entity.NamePacket;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.neoforged.neoforge.network.PacketDistributor;

/** A dark slot in a title bar, for the name of a Cogling or a workplace. Every change goes to the server at once, as on an anvil. */
class NameField extends EditBox {
    static final int HEIGHT = 11;
    private static final int SLOT = 0xFF2B1D14, EDGE = 0xFF7A5C40, ACTIVE = 0xFFFBCC68, CREAM = 0xF4E6C2, FAINT = 0xA58F72;

    NameField(Font font, int x, int y, int width, Component hint, String name) {
        super(font, x + 3, y + 2, width - 6, HEIGHT - 2, Component.translatable("create_coglings.screen.name"));
        setBordered(false);
        setMaxLength(NamePacket.LONGEST);
        setTextColor(CREAM);
        setHint(hint.copy().withColor(FAINT));
        setValue(name);
        moveCursorToStart(false); // a long name shows its beginning
    }

    /** From now on, so that a name that is only shown isn't sent back. */
    void listen(LookMenu menu) {
        setResponder(s -> {
            menu.rename(s); // the item in the hand isn't sent back while this screen is open
            PacketDistributor.sendToServer(new NamePacket(menu.containerId, s));
        });
    }

    void listen(int menu) { setResponder(s -> PacketDistributor.sendToServer(new NamePacket(menu, s))); }

    /** The letters belong to the name, also the one that closes the inventory. Enter ends it. */
    boolean takes(Screen screen, int key, int scan, int mods) {
        if (!isFocused() || key == InputConstants.KEY_ESCAPE || key == InputConstants.KEY_TAB) return false;
        if (key == InputConstants.KEY_RETURN || key == InputConstants.KEY_NUMPADENTER) screen.setFocused(null);
        else keyPressed(key, scan, mods);
        return true;
    }

    /** A click anywhere else ends it too. */
    void leave(Screen screen, double mx, double my) {
        if (isFocused() && !isMouseOver(mx, my)) screen.setFocused(null);
    }

    @Override
    public void renderWidget(GuiGraphics g, int mx, int my, float pt) {
        int x = getX() - 3, y = getY() - 2, w = getWidth() + 6;
        g.fill(x, y, x + w, y + HEIGHT, SLOT);
        g.renderOutline(x, y, w, HEIGHT, isFocused() ? ACTIVE : EDGE);
        super.renderWidget(g, mx, my, pt);
    }
}
