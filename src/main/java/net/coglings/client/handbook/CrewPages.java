package net.coglings.client.handbook;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.UUID;
import javax.annotation.Nullable;
import net.coglings.entity.CoglingStatus;
import net.coglings.entity.LedgerPacket;
import net.coglings.entity.Roster;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.neoforged.neoforge.network.PacketDistributor;

/**
 * "My crew" in the handbook: one line for each Cogling of the reader across both pages, those that need someone first. With Job Boards, each of them has its own part with its crew below.
 * A click points one out: it glows through walls for a while. If something is wrong with it, a button leads to the page that says what to do.
 */
final class CrewPages {
    private static final int ROW = 12, WIDE = 134, BAR = 4;
    /** Where the columns begin: two on the left page, three on the right. */
    private static final int NAME = 10, JOB = 74, SPRING = 84, PLACE = 88;

    /** One line of the list: a Cogling, or the head of a workplace; with neither, of those who work elsewhere. */
    private record Row(@Nullable Roster.Line one, @Nullable Roster.Place place) {}

    private static List<Roster.Place> places = List.of();
    private static List<Roster.Line> crew = List.of();
    private static boolean known;

    private final HandbookScreen book;
    private List<Row> shown = List.of();
    private int left, right, top, list, rows = 1, first, age, note;
    private boolean onlyStuck, dragging;
    @Nullable private UUID pointed;
    private Component said = Component.empty();
    private HandbookScreen.Plank sifter, help;

    CrewPages(HandbookScreen book) { this.book = book; }

    static void arrived(LedgerPacket.Page p) {
        crew = p.crew();
        places = p.places();
        known = true;
    }

    void open(int left, int right, int top, int bottom) {
        this.left = left;
        this.right = right;
        this.top = top;
        list = top + 26;
        rows = (bottom - 20 - list) / ROW;
        sifter = book.put(book.new Plank(right + 34, bottom - 15, 100, Component.empty(), () -> {
            onlyStuck = !onlyStuck;
            sift(null);
        }));
        help = book.put(book.new Plank(left, bottom - 15, 90, Component.translatable(Handbook.KEY + "crew.help"), () -> {
            if (chosen() instanceof Roster.Line l) book.help(l.state());
        }));
        known = false;
        crew = List.of();
        places = List.of();
        ask(null);
        sift(null);
    }

    private static void ask(@Nullable UUID who) { PacketDistributor.sendToServer(new LedgerPacket.Ask(Optional.ofNullable(who))); }

    @Nullable
    private Roster.Line chosen() {
        for (Row r : shown) if (r.one != null && r.one.id().equals(pointed)) return r.one;
        return null;
    }

    /** Workplace by workplace, then everyone else. Without any, or when only those in trouble are asked for, one list for all. */
    private List<Row> sorted() {
        List<Row> all = new ArrayList<>();
        if (onlyStuck || places.isEmpty()) {
            for (Roster.Line l : crew) if (!onlyStuck || l.needsHelp()) all.add(new Row(l, null));
            return all;
        }
        List<Roster.Line> rest = new ArrayList<>(crew);
        for (Roster.Place p : places) {
            all.add(new Row(null, p));
            for (Roster.Line l : crew) if (p.pos().equals(l.place()) && p.dim().equals(l.dim())) {
                all.add(new Row(l, null));
                rest.remove(l);
            }
        }
        if (!rest.isEmpty()) all.add(new Row(null, null));
        for (Roster.Line l : rest) all.add(new Row(l, null));
        return all;
    }

    void sift(@Nullable LedgerPacket.Page p) {
        shown = sorted();
        scroll(0);
        sifter.setMessage(Component.translatable(onlyStuck ? "create_coglings.ledger.all" : "create_coglings.ledger.only_stuck"));
        help.visible = chosen() instanceof Roster.Line l && Handbook.of(l.state()) != null;
        if (p == null || p.pointed() == 0) return;
        said = Component.translatable(p.pointed() == 1 ? "create_coglings.ledger.pointed" : "create_coglings.ledger.asleep");
        note = 80;
    }

    void tick() {
        if (++age % 40 == 0) ask(null);
        if (note > 0) note--;
    }

    void scroll(int by) { first = Mth.clamp(first + by, 0, Math.max(0, shown.size() - rows)); }

    boolean clicked(double mx, double my) {
        int row = Mth.floor((my - list) / ROW);
        if (row < 0 || row >= rows || my < list) return false;
        if (shown.size() > rows && mx >= right + WIDE - BAR && mx < right + WIDE + 4) {
            dragging = true;
            return dragged(my);
        }
        if (!isOver(mx) || first + row >= shown.size()) return false;
        if (shown.get(first + row).one == null) return false;
        Minecraft.getInstance().getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK.value(), 1.4F, 0.15F));
        pointed = shown.get(first + row).one.id();
        ask(pointed);
        sift(null);
        return true;
    }

    boolean dragged(double my) {
        if (!dragging) return false;
        first = 0;
        scroll((int) Math.round((my - list - thumb() / 2.0) / Math.max(1, rows * ROW - thumb()) * (shown.size() - rows)));
        return true;
    }

    void letGo() { dragging = false; }

    private int thumb() { return Math.max(12, rows * ROW * rows / Math.max(rows, shown.size())); }
    private boolean isOver(double mx) { return mx >= left && mx < left + WIDE || mx >= right && mx < right + WIDE; }

    void draw(GuiGraphics g, Font font, int mx, int my) {
        g.drawString(font, Component.translatable(Handbook.KEY + "crew").withStyle(ChatFormatting.BOLD), left, top, Words.INK, false);
        long stuck = crew.stream().filter(Roster.Line::needsHelp).count();
        Component count = !known ? Component.translatable("create_coglings.ledger.reading") : Component.translatable(stuck == 0 ? "create_coglings.ledger.count" : "create_coglings.ledger.count_stuck", crew.size(), stuck);
        g.drawString(font, count, right, top, stuck == 0 ? Words.FAINT : 0xB03A1E, false);
        head(g, font, "name", left + NAME);
        head(g, font, "job", left + JOB);
        head(g, font, "doing", right);
        head(g, font, "place", right + PLACE);
        for (int x : new int[] {left, right}) g.fill(x, list - 2, x + WIDE, list - 1, 0xFFD3BC88);
        int place = WIDE - PLACE - (shown.size() > rows ? BAR + 1 : 0);
        for (int i = 0; i < rows && first + i < shown.size(); i++) {
            Roster.Line l = shown.get(first + i).one;
            if (l == null) {
                head(g, font, shown.get(first + i).place, list + i * ROW, mx, my);
                continue;
            }
            int y = list + i * ROW, ink = l.awake() ? Words.INK : 0x9A8765;
            boolean over = isOver(mx) && my >= y && my < y + ROW;
            int shade = l.id().equals(pointed) ? 0x80FBCC68 : over ? 0x50FBCC68 : i % 2 == 1 ? 0x18A0722A : 0;
            if (shade != 0) for (int x : new int[] {left, right}) g.fill(x, y, x + WIDE, y + ROW, shade);
            // a lamp: red for one that needs someone, green at work, dark while its chunk sleeps
            g.fill(left + 1, y + 3, left + 7, y + 9, 0xFF3A2C1C);
            g.fill(left + 2, y + 4, left + 6, y + 8, l.needsHelp() ? 0xFFE0523A : !l.awake() ? 0xFF8A8272 : l.called() == null ? 0xFFD8B95A : 0xFF6FC04A);
            g.drawString(font, fit(font, l.name().getString(), JOB - NAME - 3), left + NAME, y + 2, ink, false);
            g.drawString(font, fit(font, called(l).getString(), WIDE - JOB), left + JOB, y + 2, ink, false);
            String spring = Math.round(100 * l.wound()) + "%";
            g.drawString(font, fit(font, brief(l.state()), SPRING - 26), right, y + 2, l.needsHelp() ? 0xB03A1E : ink, false);
            g.drawString(font, spring, right + SPRING - font.width(spring), y + 2, l.wound() > 0.5F ? 0x4E7F2C : l.wound() > 0.2F ? 0xB06A12 : 0xB03A1E, false);
            g.drawString(font, fit(font, place(l), place), right + PLACE, y + 2, ink, false);
            if (over) book.setTooltipForNextRenderPass(about(l).stream().map(Component::getVisualOrderText).toList());
        }
        if (known && shown.isEmpty()) g.drawWordWrap(font, Component.translatable(crew.isEmpty() ? "create_coglings.crew.none" : "create_coglings.ledger.none_stuck"), left, list + 6, WIDE, Words.FAINT);
        if (shown.size() > rows) {
            int all = rows * ROW, y = list + (all - thumb()) * first / (shown.size() - rows), x = right + WIDE - BAR + 2;
            g.fill(x, list, x + BAR, list + all, 0xFFE3CF9F);
            g.fill(x, y, x + BAR, y + thumb(), 0xFF9A6A2B);
            g.fill(x, y, x + BAR - 1, y + thumb() - 1, 0xFFD9A441);
        }
        Component hint = note > 0 ? said : Component.translatable("create_coglings.ledger.hint");
        if (!shown.isEmpty() && (!help.visible || note > 0)) {
            if (!help.visible) g.drawWordWrap(font, hint, left, list + rows * ROW + 5, WIDE, Words.FAINT);
        }
    }

    private void head(GuiGraphics g, Font font, String key, int x) { g.drawString(font, Component.translatable("create_coglings.ledger." + key), x, top + 14, Words.FAINT, false); }

    /** The name of a workplace on the left page, and how it stands there on the right one. */
    private void head(GuiGraphics g, Font font, @Nullable Roster.Place p, int y, int mx, int my) {
        for (int x : new int[] {left, right}) {
            g.fill(x, y, x + WIDE, y + ROW, 0x38A0722A);
            g.fill(x, y + ROW - 1, x + WIDE, y + ROW, 0x70A0722A);
        }
        Component title = p == null ? Component.translatable("create_coglings.place.elsewhere") : p.title();
        g.drawString(font, Component.literal(fit(font, title.getString(), WIDE - 16)).withStyle(ChatFormatting.BOLD), left + 1, y + 2, Words.INK, false);
        if (p == null) return;
        g.drawString(font, fit(font, p.state().getString(), WIDE + (shown.size() > rows ? -BAR - 1 : 5)), right, y + 2, p.want() == 0 ? Words.FAINT : p.have() < p.want() ? 0xB06A12 : 0x4E7F2C, false);
        if (!isOver(mx) || my < y || my >= y + ROW) return;
        List<Component> t = List.of(title.copy().withStyle(ChatFormatting.WHITE), p.state().withStyle(ChatFormatting.GRAY), Component.translatable("create_coglings.crew.at", p.pos().getX(), p.pos().getY(), p.pos().getZ()).withStyle(ChatFormatting.GRAY));
        book.setTooltipForNextRenderPass(t.stream().map(Component::getVisualOrderText).toList());
    }

    private static Component called(Roster.Line l) { return l.called() == null && l.state() == CoglingStatus.OFF_SHIFT ? Component.translatable("create_coglings.place.resting") : l.called() == null ? Component.translatable("create_coglings.crew.no_job") : l.called(); }

    /** In a word or two, where the whole text is too long for the column. */
    private static String brief(CoglingStatus s) {
        String key = Handbook.KEY + "crew.brief." + s.name().toLowerCase(Locale.ROOT);
        return net.minecraft.locale.Language.getInstance().has(key) ? Component.translatable(key).getString() : s.text().getString();
    }

    private static String fit(Font font, String s, int room) { return font.width(s) <= room ? s : font.plainSubstrByWidth(s, room - font.width("..")) + ".."; }

    /** How far and which way, where that can be said; otherwise where on the map. */
    private static String place(Roster.Line l) {
        var p = Minecraft.getInstance().player;
        if (p == null || !p.level().dimension().location().equals(l.dim())) return world(l.dim());
        double dx = l.pos().getX() + 0.5 - p.getX(), dz = l.pos().getZ() + 0.5 - p.getZ();
        int far = (int) Math.round(Math.sqrt(dx * dx + dz * dz));
        if (far < 2) return Component.translatable("create_coglings.ledger.here").getString();
        String[] winds = {"S", "SW", "W", "NW", "N", "NE", "E", "SE"};
        int w = Math.floorMod(Math.round((float) (Mth.atan2(-dx, dz) * 4 / Math.PI)), 8);
        String length = far < 1000 ? "" + far : (far < 9950 ? "" + Math.round(far / 100.0) / 10.0 : "" + Math.round(far / 1000.0)) + "k"; // the unit comes with the direction
        return length + Component.translatable("create_coglings.ledger.wind." + winds[w].toLowerCase(Locale.ROOT)).getString();
    }

    /** Another world by its name: those of the game have a short one here, others are called what their id says. */
    private static String world(net.minecraft.resources.ResourceLocation id) {
        String key = Handbook.KEY + "crew.world." + id.getPath();
        if (id.getNamespace().equals("minecraft") && net.minecraft.locale.Language.getInstance().has(key)) return Component.translatable(key).getString();
        return org.apache.commons.lang3.StringUtils.capitalize(id.getPath().substring(id.getPath().lastIndexOf('/') + 1).replace('_', ' '));
    }

    private static List<Component> about(Roster.Line l) {
        var p = Minecraft.getInstance().player;
        List<Component> t = new ArrayList<>();
        t.add(l.name().copy().withStyle(ChatFormatting.WHITE));
        t.add(Component.empty().append(called(l)).append(l.hired() ? Component.literal(" \u00b7 ").append(Component.translatable("create_coglings.ledger.hired")) : Component.empty()).withStyle(ChatFormatting.GRAY));
        t.add(l.state().text());
        if (!l.at().getString().isEmpty() && l.state() != CoglingStatus.UNWOUND) t.add(l.at().copy().withStyle(ChatFormatting.GRAY));
        t.add(CoglingStatus.bar(l.wound()));
        t.add(Component.translatable("create_coglings.crew.at", l.pos().getX(), l.pos().getY(), l.pos().getZ()).append(p != null && p.level().dimension().location().equals(l.dim()) ? "" : " \u00b7 " + world(l.dim())).withStyle(ChatFormatting.GRAY));
        if (!l.awake()) t.add(Component.translatable("create_coglings.ledger.last_seen").withStyle(ChatFormatting.DARK_GRAY));
        return t;
    }
}
