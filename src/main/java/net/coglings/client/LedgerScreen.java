package net.coglings.client;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import javax.annotation.Nullable;
import net.coglings.entity.CoglingStatus;
import net.coglings.entity.LedgerPacket;
import net.coglings.entity.Roster;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.neoforged.neoforge.network.PacketDistributor;

/**
 * The Crew Ledger: one line for each Cogling of the reader, those that need someone first. A click points one out: it glows through walls for a while.
 * Drawn without a texture, like the record press, so that it needs none from a resource pack either.
 */
public class LedgerScreen extends Screen {
    private static final int W = 316, ROWS = 14, ROW = 12, LIST_Y = 34, H = LIST_Y + ROWS * ROW + 24, BAR = 6;
    private static final int EDGE = 0xFF5B3A1E, BRASS = 0xFFD9A441, BRASS_DARK = 0xFF9A6A2B, WOOD = 0xFF4A3021, SLATE = 0xFF3B4048, SLATE_DARK = 0xFF2C3036, FRAME = 0xFF7C8580, CREAM = 0xF4E6C2, FAINT = 0xA9A08A;
    /** Where the columns begin, from the left edge of the list. */
    private static final int NAME = 12, JOB = 72, DOING = 141, SPRING = 220, PLACE = 250;

    private static List<Roster.Line> crew = List.of();
    private static boolean known;
    private List<Roster.Line> shown = List.of();
    private int left, top, first, age, note;
    private boolean onlyStuck, dragging;
    @Nullable private UUID pointed;
    private Component said = Component.empty();

    public LedgerScreen() {
        super(Component.translatable("item.create_coglings.crew_ledger"));
    }

    /** A page has come from the server. */
    public static void arrived(LedgerPacket.Page p) {
        crew = p.crew();
        known = true;
        if (Minecraft.getInstance().screen instanceof LedgerScreen s) {
            s.sift();
            if (p.pointed() != 0) s.say(Component.translatable(p.pointed() == 1 ? "create_coglings.ledger.pointed" : "create_coglings.ledger.asleep").withStyle(p.pointed() == 1 ? ChatFormatting.GREEN : ChatFormatting.GOLD));
        }
    }

    public static void open() {
        known = false;
        crew = List.of();
        Minecraft.getInstance().setScreen(new LedgerScreen());
    }

    @Override
    protected void init() {
        left = (width - W) / 2;
        top = (height - H) / 2;
        ask(null);
        sift();
    }

    private void ask(@Nullable UUID who) { PacketDistributor.sendToServer(new LedgerPacket.Ask(Optional.ofNullable(who))); }

    private void say(Component c) {
        said = c;
        note = 80;
    }

    private void sift() {
        shown = onlyStuck ? crew.stream().filter(Roster.Line::needsHelp).toList() : crew;
        first = Mth.clamp(first, 0, Math.max(0, shown.size() - ROWS));
    }

    @Override
    public void tick() {
        if (++age % 40 == 0) ask(null);
        if (note > 0) note--;
    }

    @Override public boolean isPauseScreen() { return false; }

    // ------------------------------------------------------------------------------------------------ mouse

    private int listX() { return left + 8; }
    private int listWidth() { return W - 16 - BAR - 1; }
    private int thumb() { return Math.max(12, ROWS * ROW * ROWS / Math.max(ROWS, shown.size())); }
    private boolean overSwitch(double mx, double my) { return mx >= left + W - 110 && mx < left + W - 8 && my >= top + H - 19 && my < top + H - 6; }

    @Override
    public boolean mouseClicked(double mx, double my, int button) {
        int row = Mth.floor((my - top - LIST_Y) / ROW);
        if (row >= 0 && row < ROWS && my >= top + LIST_Y) {
            if (mx >= listX() && mx < listX() + listWidth() && first + row < shown.size()) {
                Roster.Line l = shown.get(first + row);
                Minecraft.getInstance().getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK.value(), 1.4F, 0.15F));
                pointed = l.id();
                ask(l.id());
                return true;
            }
            if (mx >= listX() + listWidth() && mx < left + W - 6) {
                dragging = true;
                return mouseDragged(mx, my, button, 0, 0);
            }
        }
        if (overSwitch(mx, my)) {
            Minecraft.getInstance().getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK.value(), 1F, 0.15F));
            onlyStuck = !onlyStuck;
            sift();
            return true;
        }
        return super.mouseClicked(mx, my, button);
    }

    @Override
    public boolean mouseDragged(double mx, double my, int button, double dx, double dy) {
        if (!dragging) return super.mouseDragged(mx, my, button, dx, dy);
        first = Mth.clamp((int) Math.round((my - top - LIST_Y - thumb() / 2.0) / Math.max(1, ROWS * ROW - thumb()) * (shown.size() - ROWS)), 0, Math.max(0, shown.size() - ROWS));
        return true;
    }

    @Override
    public boolean mouseReleased(double mx, double my, int button) {
        dragging = false;
        return super.mouseReleased(mx, my, button);
    }

    @Override
    public boolean mouseScrolled(double mx, double my, double sx, double sy) {
        first = Mth.clamp(first - (int) Math.signum(sy) * 3, 0, Math.max(0, shown.size() - ROWS));
        return true;
    }

    // ------------------------------------------------------------------------------------------------ drawing

    @Override
    public void render(GuiGraphics g, int mx, int my, float pt) {
        super.render(g, mx, my, pt);
        int x = left, y = top, r = x + W, b = y + H;
        g.fill(x + 1, y, r - 1, b, EDGE);
        g.fill(x, y + 1, r, b - 1, EDGE);
        g.fill(x + 1, y + 1, r - 1, b - 1, BRASS);
        g.fill(x + 2, y + 2, r - 1, b - 1, BRASS_DARK);
        g.fill(x + 3, y + 3, r - 3, b - 3, WOOD);
        g.drawString(font, title, x + 9, y + 7, CREAM, false);
        long stuck = crew.stream().filter(Roster.Line::needsHelp).count();
        Component count = !known ? Component.translatable("create_coglings.ledger.reading") : Component.translatable(stuck == 0 ? "create_coglings.ledger.count" : "create_coglings.ledger.count_stuck", crew.size(), stuck);
        g.drawString(font, count, r - 9 - font.width(count), y + 7, stuck == 0 ? FAINT : 0xFFB347, false);
        int lx = listX();
        head(g, "name", lx + NAME, y + 22);
        head(g, "job", lx + JOB, y + 22);
        head(g, "doing", lx + DOING, y + 22);
        head(g, "spring", lx + PLACE - 6 - font.width(Component.translatable("create_coglings.ledger.spring")), y + 22);
        head(g, "place", lx + PLACE, y + 22);
        well(g, x + 7, y + LIST_Y - 1, r - 7, y + LIST_Y + ROWS * ROW + 1);
        Roster.Line under = null;
        for (int i = 0; i < ROWS && first + i < shown.size(); i++) {
            Roster.Line l = shown.get(first + i);
            int ry = y + LIST_Y + i * ROW;
            boolean over = mx >= lx && mx < lx + listWidth() && my >= ry && my < ry + ROW;
            if (over) under = l;
            if (i % 2 == 1) g.fill(lx, ry, lx + listWidth(), ry + ROW, 0x18FFFFFF);
            if (l.id().equals(pointed)) g.fill(lx, ry, lx + listWidth(), ry + ROW, 0x50FBCC68);
            else if (over) g.fill(lx, ry, lx + listWidth(), ry + ROW, 0x30FFFFFF);
            int ink = l.awake() ? CREAM : FAINT;
            // a lamp: red for one that needs someone, green at work, dark while its chunk sleeps
            int lamp = l.needsHelp() ? 0xFFE0523A : !l.awake() ? 0xFF5A5D62 : l.called() == null ? 0xFFB9A25A : 0xFF6FC04A;
            g.fill(lx + 3, ry + 3, lx + 9, ry + 9, 0xFF17181B);
            g.fill(lx + 4, ry + 4, lx + 8, ry + 8, lamp);
            g.drawString(font, fit(l.name().getString(), JOB - NAME - 4), lx + NAME, ry + 2, ink, false);
            g.drawString(font, fit((l.called() == null ? Component.translatable("create_coglings.crew.no_job") : l.called()).getString(), DOING - JOB - 4), lx + JOB, ry + 2, ink, false);
            Integer colour = l.state().text().getStyle().getColor() == null ? null : l.state().text().getStyle().getColor().getValue();
            g.drawString(font, fit(l.state().text().getString(), SPRING - DOING - 4), lx + DOING, ry + 2, !l.awake() || colour == null ? ink : colour, false);
            String spring = Math.round(100 * l.wound()) + "%";
            g.drawString(font, spring, lx + PLACE - 6 - font.width(spring), ry + 2, l.wound() > 0.5F ? 0x8FD16A : l.wound() > 0.2F ? 0xFFB347 : 0xE0523A, false);
            g.drawString(font, fit(place(l), listWidth() - PLACE - 2), lx + PLACE, ry + 2, ink, false);
        }
        if (known && shown.isEmpty()) g.drawCenteredString(font, Component.translatable(crew.isEmpty() ? "create_coglings.crew.none" : "create_coglings.ledger.none_stuck"), x + W / 2, y + LIST_Y + 60, FAINT);
        int bx = lx + listWidth() + 1, ty = y + LIST_Y + (shown.size() <= ROWS ? 0 : (ROWS * ROW - thumb()) * first / (shown.size() - ROWS));
        g.fill(bx, y + LIST_Y, bx + BAR, y + LIST_Y + ROWS * ROW, SLATE_DARK);
        if (shown.size() > ROWS) {
            g.fill(bx, ty, bx + BAR, ty + thumb(), BRASS_DARK);
            g.fill(bx, ty, bx + BAR - 1, ty + thumb() - 1, BRASS);
        }
        // below: what the last click did, or what a click does; and the switch for "only those that need me"
        g.drawString(font, note > 0 ? said : Component.translatable("create_coglings.ledger.hint"), x + 9, b - 16, FAINT, false);
        boolean on = overSwitch(mx, my);
        int sx = r - 110, sy = b - 19;
        g.fill(sx, sy, r - 8, sy + 13, EDGE);
        g.fill(sx + 1, sy + 1, r - 9, sy + 12, onlyStuck ? 0xFFFBCC68 : on ? BRASS : BRASS_DARK);
        Component label = Component.translatable(onlyStuck ? "create_coglings.ledger.all" : "create_coglings.ledger.only_stuck");
        g.drawString(font, label, sx + (102 - font.width(label)) / 2, sy + 3, 0x3A2412, false);
        if (under != null) g.renderComponentTooltip(font, about(under), mx, my);
    }

    private void head(GuiGraphics g, String key, int x, int y) {
        g.drawString(font, Component.translatable("create_coglings.ledger." + key), x, y, FAINT, false);
    }

    private String fit(String s, int room) {
        return font.width(s) <= room ? s : font.plainSubstrByWidth(s, room - font.width("...")) + "...";
    }

    /** How far and which way, where that can be said; otherwise where on the map. */
    private String place(Roster.Line l) {
        var p = Minecraft.getInstance().player;
        if (p == null || !p.level().dimension().location().equals(l.dim())) return l.dim().getPath();
        double dx = l.pos().getX() + 0.5 - p.getX(), dz = l.pos().getZ() + 0.5 - p.getZ();
        int far = (int) Math.round(Math.sqrt(dx * dx + dz * dz));
        if (far < 2) return Component.translatable("create_coglings.ledger.here").getString();
        String[] winds = {"S", "SW", "W", "NW", "N", "NE", "E", "SE"};
        int w = Math.floorMod(Math.round((float) (Mth.atan2(-dx, dz) * 4 / Math.PI)), 8);
        return far + " " + Component.translatable("create_coglings.ledger.wind." + winds[w].toLowerCase(java.util.Locale.ROOT)).getString();
    }

    private List<Component> about(Roster.Line l) {
        List<Component> t = new ArrayList<>();
        t.add(l.name().copy().withStyle(ChatFormatting.WHITE));
        t.add(Component.empty().append(l.called() == null ? Component.translatable("create_coglings.crew.no_job") : l.called()).append(l.hired() ? Component.literal(" · ").append(Component.translatable("create_coglings.ledger.hired")) : Component.empty()).withStyle(ChatFormatting.GRAY));
        t.add(l.state().text());
        if (!l.at().getString().isEmpty() && l.state() != CoglingStatus.UNWOUND) t.add(l.at().copy().withStyle(ChatFormatting.GRAY));
        t.add(CoglingStatus.bar(l.wound()));
        t.add(Component.translatable("create_coglings.crew.at", l.pos().getX(), l.pos().getY(), l.pos().getZ()).append(Minecraft.getInstance().player != null && Minecraft.getInstance().player.level().dimension().location().equals(l.dim()) ? "" : " · " + l.dim()).withStyle(ChatFormatting.GRAY));
        if (!l.awake()) t.add(Component.translatable("create_coglings.ledger.last_seen").withStyle(ChatFormatting.DARK_GRAY));
        return t;
    }

    private static void well(GuiGraphics g, int x, int y, int r, int b) {
        g.fill(x, y, r, b, FRAME);
        g.fill(x, y, r - 1, b - 1, SLATE_DARK);
        g.fill(x + 1, y + 1, r - 1, b - 1, SLATE);
    }
}
