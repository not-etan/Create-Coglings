package net.coglings.client.handbook;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.EnumMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import javax.annotation.Nullable;
import net.coglings.Coglings;
import net.coglings.ModRegistry;
import net.coglings.card.Trade;
import net.coglings.client.handbook.Handbook.Chapter;
import net.coglings.client.handbook.Handbook.Entry;
import net.coglings.entity.Cogling;
import net.coglings.entity.CoglingStatus;
import net.coglings.entity.LedgerPacket;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractButton;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.CraftingRecipe;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.ShapedRecipe;
import net.minecraft.world.level.ItemLike;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/**
 * The Cogling Handbook, open at two pages. Every subject looks the same: on the left a picture and what it is, on the right what you need and what to do, step by step.
 * What only some want to know stands behind "Read more", on pages of its own, and there it can be as long as it likes.
 */
public class HandbookScreen extends Screen {
    private static final ResourceLocation BOOK = Coglings.id("textures/gui/handbook.png");
    private static final int SHEET = 512, SHEET_H = 256, W = 312, H = 218, TAB = 14, LEFT = 14, RIGHT = 164, TOP = 13, WIDE = 134, BOTTOM = 190, LINE = 9;
    private static final int INK = Words.INK, FAINT = Words.FAINT, RULE = 0xFFD3BC88, GOLD = 0xFFFBCC68, SHADE = 0x22A0722A;

    /** Two pages that lie open together: the cover page, the contents of a chapter, or a part of an entry (0: how to, from 1 on: more). */
    private record Spread(@Nullable Chapter chapter, @Nullable Entry entry, int part) {}
    private static final Spread HOME = new Spread(null, null, 0), CREW = new Spread(null, null, 1);

    /** Where it was open last, for the next time. */
    private static Spread last = HOME;
    @Nullable private final Screen parent;
    private final Deque<Spread> past = new ArrayDeque<>();
    private final List<Spread> order = new ArrayList<>();
    private final Map<Trade, Cogling> models = new EnumMap<>(Trade.class);
    private final List<Picture> pictures = new ArrayList<>();
    private Spread at;
    @Nullable private EditBox search;
    private String sought = "";
    private int left, top;
    @Nullable private Cogling greeter;
    private final CrewPages crew = new CrewPages(this);

    private interface Picture { void draw(GuiGraphics g, int mx, int my, float pt); }

    private HandbookScreen(@Nullable Screen parent, Spread at) {
        super(Component.translatable("item.create_coglings.handbook"));
        this.parent = parent;
        this.at = at;
    }

    public static void open() { Minecraft.getInstance().setScreen(new HandbookScreen(null, last)); }

    /** From another screen, which comes back when the book is closed. */
    public static void open(@Nullable Screen parent, @Nullable Trade t) { Minecraft.getInstance().setScreen(new HandbookScreen(parent, page(Handbook.of(t)))); }

    /** The page this Cogling needs: for its trouble, or for its trade. */
    public static void ask(Cogling c) {
        Entry e = Handbook.of(c.status());
        Minecraft.getInstance().setScreen(new HandbookScreen(null, page(e != null ? e : Handbook.of(c.trade()))));
    }

    /** By the name of an entry or a chapter. */
    public static void open(String id) {
        Entry e = Handbook.find(id);
        Spread s = e != null ? page(e) : HOME;
        if (id.equals("crew")) s = CREW;
        if (e == null) for (Chapter c : Chapter.values()) if (c.name().equalsIgnoreCase(id)) s = new Spread(c, null, 0);
        Minecraft.getInstance().setScreen(new HandbookScreen(null, s));
    }

    /** The server has sent who is in the crew, and what they are doing. */
    public static void arrived(LedgerPacket.Page p) {
        CrewPages.arrived(p);
        if (Minecraft.getInstance().screen instanceof HandbookScreen s && s.at == CREW) s.crew.sift(p);
    }

    /** To the page that says what to do about this. */
    void help(CoglingStatus s) { if (Handbook.of(s) instanceof Entry e) go(page(e)); }

    private static Spread page(@Nullable Entry e) { return e == null ? HOME : new Spread(e.chapter, e, 0); }

    // ------------------------------------------------------------------------------------------------ turning pages

    @Override
    protected void init() {
        left = (width - W) / 2;
        top = Math.max(TAB, (height - H + TAB) / 2);
        order.clear();
        order.add(HOME);
        Handbook.all();
        for (Chapter c : Chapter.values()) {
            if (c.entries.isEmpty()) continue;
            order.add(new Spread(c, null, 0));
            if (c == Chapter.UPGRADES) for (int i = 1; (2 * i - 1) * ROWS < plain(c).size(); i++) order.add(new Spread(c, null, i));
            for (Entry e : c.entries) for (int i = 0; i <= extra(e); i++) order.add(new Spread(c, e, i));
        }
        lay();
    }

    private void go(Spread s) {
        if (s.equals(at)) return;
        past.push(at);
        if (s == HOME) sought = "";
        turn(s);
    }

    private void turn(Spread s) {
        at = s;
        minecraft.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.BOOK_PAGE_TURN, 1F, 0.6F));
        lay();
    }

    private void leaf(int by) {
        int i = order.indexOf(at) + by;
        if (i >= 0 && i < order.size()) go(order.get(i));
    }

    private void back() {
        if (!past.isEmpty()) turn(past.pop());
    }

    @Override
    public boolean keyPressed(int key, int scan, int mods) {
        boolean typing = search != null && search.isFocused();
        if (!typing && minecraft.options.keyInventory.matches(key, scan)) {
            onClose();
            return true;
        }
        if (!typing && key == 259) { // backspace
            back();
            return true;
        }
        if (typing && key == 257) for (var w : children()) if (w instanceof Row r) { // enter: the first one found
            r.onPress();
            return true;
        }
        if (key == 266 || key == 267) { // page up, page down
            leaf(key == 266 ? -1 : 1);
            return true;
        }
        return super.keyPressed(key, scan, mods);
    }

    /** Whoever starts to type on the first page is looking for something. */
    @Override
    public boolean charTyped(char c, int mods) {
        if (search != null && !search.isFocused() && !Character.isISOControl(c)) setFocused(search);
        return super.charTyped(c, mods);
    }

    @Override
    public boolean mouseClicked(double mx, double my, int button) {
        if (button == 3 || button == 1 && (search == null || !search.isMouseOver(mx, my))) { // a mouse's back button, or a right-click
            back();
            return true;
        }
        return at == CREW && crew.clicked(mx, my) || super.mouseClicked(mx, my, button);
    }

    @Override public boolean mouseDragged(double mx, double my, int button, double dx, double dy) { return at == CREW && crew.dragged(my) || super.mouseDragged(mx, my, button, dx, dy); }

    @Override
    public boolean mouseReleased(double mx, double my, int button) {
        crew.letGo();
        return super.mouseReleased(mx, my, button);
    }

    @Override
    public boolean mouseScrolled(double mx, double my, double sx, double sy) {
        if (at == CREW) crew.scroll(sy > 0 ? -2 : 2);
        else if (sy != 0) leaf(sy > 0 ? -1 : 1);
        return true;
    }

    /** The pictures hold on to the world they were made in. */
    @Override public void removed() { for (Entry e : Handbook.all()) if (e.scene != null) e.scene.forget(); }

    @Override public boolean isPauseScreen() { return false; }

    @Override
    public void onClose() {
        last = at;
        boolean gone = parent instanceof net.minecraft.client.gui.screens.inventory.AbstractContainerScreen<?> c && minecraft.player.containerMenu != c.getMenu(); // closed by the server in the meantime
        minecraft.setScreen(gone ? null : parent);
    }

    @Override
    public void tick() {
        for (Cogling c : models.values()) c.tickInScreen(false);
        if (greeter != null) greeter.tickInScreen(true);
        if (at.entry != null && at.entry.scene != null) at.entry.scene.tick();
        if (at == CREW) crew.tick();
    }

    // ------------------------------------------------------------------------------------------------ what is on the pages

    private void lay() {
        boolean kept = search != null && search.isFocused() && at == HOME;
        clearWidgets();
        pictures.clear();
        search = null;
        last = at;
        ItemLike[] icons = {ModRegistry.HANDBOOK.get(), ModRegistry.COGLING_ITEM.get(), com.simibubi.create.AllBlocks.CLIPBOARD.get(), net.coglings.Upgrade.GEARS.item(), ModRegistry.JOB_BOARD_ITEM.get(), net.coglings.Upgrade.JUKEBOX.item(), com.simibubi.create.AllItems.WRENCH.get()};
        Spread[] to = {HOME, new Spread(Chapter.START, null, 0), CREW, new Spread(Chapter.UPGRADES, null, 0), new Spread(Chapter.CREWS, null, 0), new Spread(Chapter.FUN, null, 0), new Spread(Chapter.HELP, null, 0)};
        for (int i = 0; i < to.length; i++) addRenderableWidget(new Tab(left + 16 + i * 26, top - TAB, new ItemStack(icons[i]), to[i]));
        int i = order.indexOf(at);
        if (i > 0) addRenderableWidget(new Arrow(left + 12, top + H - 22, -1));
        if (i >= 0 && i < order.size() - 1) addRenderableWidget(new Arrow(left + W - 30, top + H - 22, 1));
        if (at.entry != null) {
            addRenderableWidget(new Foot(at.entry.chapter));
            if (at.part == 0) entry(at.entry);
            else more(at.entry, at.part);
        } else if (at.chapter != null && at.part > 0) plain(at.chapter, at.part);
        else if (at.chapter != null) contents(at.chapter);
        else if (at == CREW) crew.open(px(0), px(1), top + TOP, top + BOTTOM);
        else home(kept);
    }

    private int px(int page) { return left + (page == 0 ? LEFT : RIGHT); }

    /** Writes a text and says where the next line would be. */
    private int write(List<FormattedCharSequence> lines, int x, int y) {
        int from = y;
        pictures.add((g, mx, my, pt) -> { for (int i = 0; i < lines.size(); i++) g.drawString(font, lines.get(i), x, from + i * LINE, INK, false); });
        return y + lines.size() * LINE;
    }

    private int write(String text, int x, int y, int wide) { return text.isEmpty() ? y : write(font.split(Words.of(text), wide), x, y); }

    /** The two buttons of the card, small, with their names: side by side if there is room. */
    private int choice(Trade t, int x, int y) {
        Component group = t.group.title(), trade = t.title();
        int second = 14 + font.width(group) + 6;
        boolean beside = second + 14 + font.width(trade) <= WIDE - 15;
        int tx = beside ? x + second : x, ty = beside ? y : y + 11;
        ItemStack icon = t.group.icon();
        pictures.add((g, mx, my, pt) -> {
            small(g, x, y, () -> g.renderItem(icon, 0, 0));
            small(g, tx, ty, () -> net.coglings.client.TradeHat.icon(g, t, 0, 0));
            g.drawString(font, group, x + 14, y + 1, Words.STRONG, false);
            g.drawString(font, trade, tx + 14, ty + 1, Words.STRONG, false);
        });
        return ty + 10;
    }

    /** A picture of sixteen pixels in a square of eleven. */
    private static void small(GuiGraphics g, int x, int y, Runnable picture) {
        g.fill(x, y - 1, x + 11, y + 10, 0xFF4A5260);
        g.fill(x + 1, y, x + 10, y + 9, 0xFF6F7887);
        g.pose().pushPose();
        g.pose().translate(x + 0.5F, y - 0.5F, 0);
        g.pose().scale(0.625F, 0.625F, 0.625F);
        picture.run();
        g.pose().popPose();
    }

    private int heading(Component title, int page, int y) {
        int x = px(page);
        pictures.add((g, mx, my, pt) -> {
            Component bold = title.copy().withStyle(net.minecraft.ChatFormatting.BOLD);
            float fits = Math.min(1, (float) WIDE / font.width(bold)); // a long name gets a little smaller
            g.pose().pushPose();
            g.pose().translate(x, y + 4 * (1 - fits), 0);
            g.pose().scale(fits, fits, 1);
            g.drawString(font, bold, 0, 0, INK, false);
            g.pose().popPose();
            g.fill(x, y + 10, x + WIDE, y + 11, RULE);
        });
        return y + 15;
    }

    private static String say(String key) { return Words.fill(net.minecraft.locale.Language.getInstance().getOrDefault(Handbook.KEY + key), null); }

    private void home(boolean typing) {
        int x = px(0), y = heading(title, 0, top + TOP);
        if (greeter == null) {
            greeter = new Cogling(ModRegistry.COGLING.get(), minecraft.level);
            greeter.showWound(0.8F);
        }
        pictures.add((g, mx, my, pt) -> {
            panel(g, x, y, WIDE, 68);
            stand(g, greeter, x + WIDE / 2, y + 60, 48, 200, x, y, WIDE, 68);
        });
        int yy = write(say("home.text"), x, y + 73, WIDE);
        addRenderableWidget(new Plank(x, yy + 4, WIDE, Component.translatable(Handbook.KEY + "home.start"), () -> go(page(Chapter.START.entries.getFirst()))));
        search = addRenderableWidget(new EditBox(font, x + 4, top + BOTTOM - 11, WIDE - 8, 10, Component.translatable(Handbook.KEY + "home.search")));
        search.setBordered(false);
        search.setTextColor(0xFF000000 | INK);
        search.setTextShadow(false);
        search.setValue(sought);
        search.setResponder(s -> {
            if (s.equals(sought)) return;
            sought = s;
            lay();
        });
        if (typing) setFocused(search);
        pictures.add((g, mx, my, pt) -> {
            g.fill(x, top + BOTTOM - 15, x + WIDE, top + BOTTOM, 0xFFB99A5E);
            g.fill(x + 1, top + BOTTOM - 14, x + WIDE - 1, top + BOTTOM - 1, 0xFFFFF8E4);
            if (sought.isEmpty() && !search.isFocused()) g.drawString(font, search.getMessage(), x + 4, top + BOTTOM - 11, FAINT, false);
        });
        if (!sought.isBlank()) {
            results();
            return;
        }
        int r = px(1), ry = heading(Component.translatable(Handbook.KEY + "home.jobs"), 1, top + TOP);
        for (Chapter c : Chapter.values())
            if (c.isWork()) {
                int k = c.ordinal() - Chapter.DELIVER.ordinal();
                addRenderableWidget(new Group(r + k % 2 * 68, ry + k / 2 * 35, c));
            }
        if (!Chapter.HELP.entries.isEmpty()) addRenderableWidget(new Plank(r, top + BOTTOM - 16, WIDE, Chapter.HELP.title(), () -> go(new Spread(Chapter.HELP, null, 0))));
    }

    private void results() {
        int r = px(1), y = heading(Component.translatable(Handbook.KEY + "home.found"), 1, top + TOP);
        String s = sought.toLowerCase(Locale.ROOT).trim();
        List<Entry> hits = new ArrayList<>();
        for (int round = 0; round < 3; round++)
            for (Entry e : Handbook.all()) {
                String where = (round == 0 ? e.title().getString() : round == 1 ? e.line().getString() + " " + e.text("words") : e.text("text") + String.join(" ", e.all("step")) + e.text("tip") + String.join(" ", e.all("more")));
                if (!hits.contains(e) && Words.plain(where).toLowerCase(Locale.ROOT).contains(s)) hits.add(e);
            }
        if (hits.isEmpty()) write(say("home.nothing"), r, y, WIDE);
        for (int i = 0; i < hits.size() && y + 21 <= top + BOTTOM; i++, y += 21) addRenderableWidget(new Row(r, y, hits.get(i)));
    }

    private static String about(Chapter c) {
        return say("chapter." + c.name().toLowerCase(Locale.ROOT) + ".text" + (c == Chapter.UPGRADES && !net.coglings.Upgrade.hasEquipmentSlot() ? ".same" : ""));
    }

    private void contents(Chapter c) {
        int x = px(0), y = heading(c.title(), 0, top + TOP);
        y = write(about(c), x, y, WIDE) + 6;
        if (c.isWork()) { // everybody who does this kind of work, side by side
            int py = y;
            List<Trade> crew = c.entries.stream().map(e -> e.trade).filter(t -> t != null && t.hasHat()).toList();
            pictures.add((g, mx, my, pt) -> {
                panel(g, x, py, WIDE, 72);
                int size = crew.size() > 4 ? 24 : 32;
                for (int i = 0; i < crew.size(); i++) stand(g, model(crew.get(i)), x + WIDE * (2 * i + 1) / (2 * crew.size()), py + 62, size, 205 - 8 * (2 * i - crew.size() + 1), x, py, WIDE, 72);
            });
            y += 78;
        }
        if (c == Chapter.UPGRADES) {
            upgrades(c, x, y);
            return;
        }
        int ry = top + TOP;
        for (Entry e : c.entries) {
            addRenderableWidget(new Row(px(1), ry, e));
            ry += 21;
        }
        if (!c.isWork() && c.entries.get(c == Chapter.CREWS ? 2 : 0).scene instanceof Diorama d) picture(d, x, y);
    }

    /** Upgrades on one page, by name only. */
    private static final int ROWS = 10;

    /** What anyone is better with. */
    private static List<Entry> plain(Chapter c) { return c.entries.stream().filter(e -> e.upgrade != null && !e.upgrade.isEquipment()).toList(); }

    /** On the left what some trades can't do without, and the one page about all specialties. On the right begins what is for anyone. */
    private void upgrades(Chapter c, int x, int y) {
        y = heading(Component.translatable(Handbook.KEY + "chapter.upgrades.equipment"), 0, y) - 1;
        for (boolean special : new boolean[] {true, false}) for (Entry e : c.entries) if (special ? e.upgrade == null : e.upgrade != null && e.upgrade.isEquipment()) {
            addRenderableWidget(new Row(x, y, e, 17));
            y += 17;
        }
        plain(c, 0);
    }

    /** One spread of what is for anyone: the first has only its right page for that. */
    private void plain(Chapter c, int part) {
        List<Entry> all = plain(c);
        for (int page = part == 0 ? 1 : 0; page < 2; page++) {
            int from = (2 * part - 1 + page) * ROWS;
            if (from >= all.size()) return;
            int y = heading(Component.translatable(Handbook.KEY + "chapter.upgrades.any"), page, top + TOP) - 1;
            for (Entry e : all.subList(from, Math.min(all.size(), from + ROWS))) {
                addRenderableWidget(new Row(px(page), y, e, 17));
                y += 17;
            }
        }
    }

    private void picture(Diorama d, int x, int y) {
        pictures.add((g, mx, my, pt) -> {
            panel(g, x, y, WIDE, 76);
            d.render(g, x + 1, y + 1, WIDE - 2, 74, pt);
        });
    }

    private void entry(Entry e) {
        int x = px(0), y = heading(e.title(), 0, top + TOP), r = px(1), ry = top + TOP;
        if (e.scene != null) {
            picture(e.scene, x, y);
            y += 81;
        }
        y = write(e.text("text"), x, y, WIDE);
        int by = top + BOTTOM - 14;
        boolean watch = e.ponder != null, more = !e.all("more").isEmpty();
        if (y > (watch || more ? by : by + 16)) Coglings.LOG.debug("Handbook: the left page of {} is {} pixels too long", e.id, y - by);
        if (e.trade != null && !net.coglings.Specialty.of(e.trade).isEmpty()) { // what it can become
            addRenderableWidget(new Link(x, by - 12, Handbook.find("specialties")));
            if (y > by - 12) Coglings.LOG.debug("Handbook: the left page of {} is {} pixels too long", e.id, y - by + 12);
        }
        int half = watch && more ? (WIDE - 4) / 2 : WIDE;
        if (watch) addRenderableWidget(new Plank(x, by, half, Component.translatable(Handbook.KEY + "watch"), () -> Watch.open(this, e)));
        if (more) addRenderableWidget(new Plank(x + WIDE - half, by, half, Component.translatable(Handbook.KEY + "more"), () -> go(new Spread(e.chapter, e, 1))));
        if (e.recipe != null) ry = recipe(e, r, ry);
        else if (!e.needs.isEmpty()) {
            ry = heading(Component.translatable(Handbook.KEY + "needs"), 1, ry);
            int ny = ry - 1;
            for (int i = 0; i < e.needs.size(); i++) slot(e.needs.get(i), r + i * 20, ny);
            ry += 23;
        }
        List<String> steps = new ArrayList<>(e.all("step"));
        if (e.upgrade != null) for (int i = steps.isEmpty() ? 1 : 2; i < 4; i++) steps.add(say("upgrade.step" + i));
        if (e.choice() != null) steps.addFirst(say("choose"));
        for (int i = 0; i < steps.size(); i++) {
            int sy = ry;
            String n = String.valueOf(i + 1);
            pictures.add((g, mx, my, pt) -> {
                g.fill(r, sy - 1, r + 11, sy + 9, 0xFF9A6A2B);
                g.fill(r, sy - 1, r + 10, sy + 8, 0xFFD9A441);
                g.drawString(font, n, r + 3, sy, 0x3A2412, false);
            });
            ry = write(steps.get(i), r + 15, ry, WIDE - 15);
            if (i == 0 && e.choice() != null) ry = choice(e.choice(), r + 15, ry + 1);
            ry += 4;
        }
        if (e.has("tip")) {
            List<FormattedCharSequence> lines = font.split(Words.of(e.text("tip")), WIDE - 10);
            int ty = ry + 1;
            ry += lines.size() * LINE + 9;
            pictures.add((g, mx, my, pt) -> {
                g.fill(r, ty, r + WIDE, ty + lines.size() * LINE + 5, SHADE);
                g.fill(r, ty, r + 2, ty + lines.size() * LINE + 5, 0xFFD9A441);
            });
            write(lines, r + 6, ty + 3);
        }
        List<Entry> see = e.see.stream().map(Handbook::find).filter(java.util.Objects::nonNull).toList();
        if (!see.isEmpty()) {
            int sy = Math.max(ry + 2, top + BOTTOM - 10 * see.size() - 10);
            write(List.of(Component.translatable(Handbook.KEY + "see").withColor(FAINT).getVisualOrderText()), r, sy);
            for (Entry o : see) addRenderableWidget(new Link(r, sy += 10, o));
            ry = sy + 10;
        }
        if (ry > top + BOTTOM + 4) Coglings.LOG.debug("Handbook: the right page of {} is {} pixels too long", e.id, ry - top - BOTTOM);
    }

    /** The crafting grid, always as the world's own recipe has it. */
    private int recipe(Entry e, int x, int y) {
        var found = minecraft.level.getRecipeManager().byKey(Coglings.id(e.recipe));
        if (found.isEmpty() || !(found.get().value() instanceof CraftingRecipe c)) return y;
        int wide = c instanceof ShapedRecipe s ? s.getWidth() : 3;
        List<Ingredient> in = c.getIngredients();
        pictures.add((g, mx, my, pt) -> {
            for (int i = 0; i < 9; i++) well(g, x + i % 3 * 18, y + i / 3 * 18);
            g.blit(BOOK, x + 62, y + 20, 92, 220, 22, 15, SHEET, SHEET_H);
            well(g, x + 92, y + 18);
        });
        for (int i = 0; i < in.size(); i++) {
            ItemStack[] any = in.get(i).getItems();
            if (any.length > 0) item(() -> any[(int) (net.minecraft.Util.getMillis() / 1200 % any.length)], x + i % wide * 18, y + i / wide * 18);
        }
        ItemStack out = c.getResultItem(minecraft.level.registryAccess());
        item(() -> out, x + 92, y + 18);
        return y + 62;
    }

    private int extra(Entry e) { return font == null ? 0 : (columns(e).size() + 1) / 2; }

    /** The long texts, whole paragraphs only. Where they fit on two pages, both get about the same. */
    private List<List<FormattedCharSequence>> columns(Entry e) {
        int room = (BOTTOM - TOP - 15) / LINE, all = 0;
        List<List<FormattedCharSequence>> texts = e.all("more").stream().map(s -> font.split(Words.of(s), WIDE)).toList(), pages = new ArrayList<>();
        for (var t : texts) all += t.size() + 1;
        int enough = all > 2 * room ? room : all / 2;
        List<FormattedCharSequence> now = new ArrayList<>();
        for (var t : texts) {
            if (!now.isEmpty() && (now.size() + 1 + t.size() > room || pages.isEmpty() && now.size() + t.size() / 2 >= enough)) {
                pages.add(now);
                now = new ArrayList<>();
            }
            if (!now.isEmpty()) now.add(FormattedCharSequence.EMPTY);
            now.addAll(t);
        }
        if (!now.isEmpty()) pages.add(now);
        return pages;
    }

    private void more(Entry e, int part) {
        List<List<FormattedCharSequence>> all = columns(e);
        int y = heading(e.title(), 0, top + TOP);
        for (int p = 0; p < 2; p++) {
            int n = (part - 1) * 2 + p;
            if (n < all.size()) write(all.get(n), px(p), y);
            else if (e.scene != null) picture(e.scene, px(p), y);
            if (n < all.size() && y + all.get(n).size() * LINE > top + BOTTOM + 4) Coglings.LOG.debug("Handbook: more about {} is too long", e.id);
        }
    }

    // ------------------------------------------------------------------------------------------------ drawing

    private static void panel(GuiGraphics g, int x, int y, int w, int h) {
        g.fill(x, y, x + w, y + h, 0xFF6B5433);
        g.fillGradient(x + 1, y + 1, x + w - 1, y + h - 1, 0xFF4B5A5E, 0xFF2F383C);
    }

    <T extends net.minecraft.client.gui.components.events.GuiEventListener & net.minecraft.client.gui.components.Renderable & net.minecraft.client.gui.narration.NarratableEntry> T put(T widget) { return addRenderableWidget(widget); }

    private static void well(GuiGraphics g, int x, int y) {
        g.fill(x, y, x + 18, y + 18, 0xFFB99A5E);
        g.fill(x + 1, y + 1, x + 18, y + 18, 0xFFFFF8E4);
        g.fill(x + 1, y + 1, x + 17, y + 17, 0xFFE3CF9F);
    }

    private void slot(ItemStack s, int x, int y) {
        pictures.add((g, mx, my, pt) -> well(g, x, y));
        item(() -> s, x, y);
    }

    private void item(java.util.function.Supplier<ItemStack> s, int x, int y) {
        pictures.add((g, mx, my, pt) -> {
            g.renderItem(s.get(), x + 1, y + 1);
            if (mx >= x && mx < x + 18 && my >= y && my < y + 18) {
                g.fill(x + 1, y + 1, x + 17, y + 17, 0x40FFFFFF);
                setTooltipForNextRenderPass(getTooltipFromItem(minecraft, s.get()).stream().map(Component::getVisualOrderText).toList());
            }
        });
    }

    /** A Cogling that stands at this spot, cut off at the edges of a frame. */
    private static void stand(GuiGraphics g, Cogling c, int x, int floor, int size, float yaw, int fx, int fy, int fw, int fh) {
        c.faceYaw(yaw);
        c.yRotO = c.yBodyRotO = c.yHeadRotO = yaw;
        g.enableScissor(fx + 1, fy + 1, fx + fw - 1, fy + fh - 1);
        Quaternionf up = new Quaternionf().rotateZ(Mth.PI), tilt = new Quaternionf().rotateX(-0.2F);
        InventoryScreen.renderEntityInInventory(g, x, floor, size, new Vector3f(), up.mul(tilt), tilt.conjugate(new Quaternionf()), c);
        g.disableScissor();
    }

    private Cogling model(Trade t) {
        return models.computeIfAbsent(t, k -> {
            Cogling c = new Cogling(ModRegistry.COGLING.get(), minecraft.level);
            c.showWound(0.8F);
            c.showTrade(k);
            c.tickInScreen(false);
            return c;
        });
    }

    @Override
    public void renderBackground(GuiGraphics g, int mx, int my, float pt) {
        super.renderBackground(g, mx, my, pt);
        for (var w : children()) if (w instanceof Tab t && !t.isOpen()) t.draw(g);
        g.blit(BOOK, left, top, 0, 0, W, H, SHEET, SHEET_H);
        for (Picture p : pictures) p.draw(g, mx, my, pt);
        if (at == CREW) crew.draw(g, font, mx, my);
    }

    /** What all buttons of the book have in common. */
    abstract class Key extends AbstractButton {
        private final Runnable act;

        Key(int x, int y, int w, int h, Component name, Runnable act) {
            super(x, y, w, h, name);
            this.act = act;
        }

        @Override public void onPress() { act.run(); }
        @Override public void playDownSound(net.minecraft.client.sounds.SoundManager m) {} // the page makes one
        @Override protected void updateWidgetNarration(NarrationElementOutput out) { defaultButtonNarrationText(out); }
    }

    /** A brass label with a word on it. */
    class Plank extends Key {
        Plank(int x, int y, int w, Component name, Runnable act) { super(x, y, w, 15, name, act); }

        @Override
        protected void renderWidget(GuiGraphics g, int mx, int my, float pt) {
            g.fill(getX(), getY(), getX() + width, getY() + height, 0xFF5B3A1E);
            g.fill(getX() + 1, getY() + 1, getX() + width - 1, getY() + height - 1, 0xFF9A6A2B);
            g.fill(getX() + 1, getY() + 1, getX() + width - 2, getY() + height - 2, isHoveredOrFocused() ? GOLD : 0xFFD9A441);
            g.drawString(font, getMessage(), getX() + (width - font.width(getMessage())) / 2, getY() + 4, 0x3A2412, false);
        }
    }

    private class Arrow extends Key {
        private final int by;

        Arrow(int x, int y, int by) {
            super(x, y, 18, 10, Component.translatable(Handbook.KEY + (by < 0 ? "previous" : "next")), () -> leaf(by));
            this.by = by;
        }

        @Override protected void renderWidget(GuiGraphics g, int mx, int my, float pt) { g.blit(BOOK, getX(), getY(), by < 0 ? 52 : 72, isHoveredOrFocused() ? 231 : 220, 18, 10, SHEET, SHEET_H); }
    }

    /** A ribbon at the top edge. The one of the open chapter lies on the page. */
    private class Tab extends Key {
        private final ItemStack icon;
        private final Spread to;

        Tab(int x, int y, ItemStack icon, Spread to) {
            super(x, y, 24, TAB + 3, to.chapter != null ? to.chapter.title() : Component.translatable(Handbook.KEY + (to == CREW ? "crew" : "home")), () -> go(to));
            this.icon = icon;
            this.to = to;
            setTooltip(Tooltip.create(getMessage()));
        }

        boolean isOpen() { return to.chapter == null ? at == to : at.chapter == to.chapter; }

        void draw(GuiGraphics g) { g.blit(BOOK, getX(), getY(), isOpen() ? 26 : 0, 220, 24, 20, SHEET, SHEET_H); }

        @Override
        protected void renderWidget(GuiGraphics g, int mx, int my, float pt) {
            if (isOpen()) draw(g);
            g.pose().pushPose();
            g.pose().translate(getX() + 5.5F, getY() + 2F, 0);
            g.pose().scale(0.8F, 0.8F, 1);
            g.renderItem(icon, 0, 0);
            g.pose().popPose();
            if (isHoveredOrFocused() && !isOpen()) g.fill(getX() + 1, getY() + 1, getX() + 23, getY() + TAB, 0x30FFFFFF);
        }
    }

    /** One of the eight kinds of work, with somebody who does it. */
    private class Group extends Key {
        private final Chapter chapter;

        Group(int x, int y, Chapter c) {
            super(x, y, 66, 33, c.title(), () -> go(new Spread(c, null, 0)));
            chapter = c;
            setTooltip(Tooltip.create(Component.literal(Words.plain(about(c)))));
        }

        @Override
        protected void renderWidget(GuiGraphics g, int mx, int my, float pt) {
            g.fill(getX(), getY(), getX() + width, getY() + height, isHoveredOrFocused() ? 0x60FBCC68 : SHADE);
            stand(g, model(chapter.entries.getFirst().trade), getX() + width / 2, getY() + 22, 17, 205, getX() + 1, getY(), width - 2, 25);
            g.drawString(font, getMessage(), getX() + (width - font.width(getMessage())) / 2, getY() + 24, INK, false);
        }
    }

    /** A line of a list: what it is called and what it is for. */
    private class Row extends Key {
        private final Entry entry;

        Row(int x, int y, Entry e) { this(x, y, e, 20); }

        Row(int x, int y, Entry e, int high) {
            super(x, y, WIDE, high, e.title(), () -> go(page(e)));
            entry = e;
        }

        @Override
        protected void renderWidget(GuiGraphics g, int mx, int my, float pt) {
            if (isHoveredOrFocused()) g.fill(getX(), getY(), getX() + width, getY() + height, 0x60FBCC68);
            if (entry.trade != null && entry.trade.hasHat()) stand(g, model(entry.trade), getX() + 9, getY() + 18, 12, 205, getX() - 1, getY() - 1, 21, height + 2);
            else g.renderItem(entry.icon, getX() + 1, getY() + (height - 16) / 2);
            if (height < 20) { // no room for more than the name
                g.drawString(font, getMessage(), getX() + 21, getY() + 5, INK, false);
                if (isHovered()) setTooltipForNextRenderPass(entry.line());
                return;
            }
            g.drawString(font, getMessage(), getX() + 21, getY() + 1, INK, false);
            g.drawString(font, entry.line(), getX() + 21, getY() + 10, FAINT, false);
        }
    }

    /** Below a page: the chapter it is from, and the way back to it. */
    private class Foot extends Key {
        Foot(Chapter c) { super(px(0) + (WIDE - font.width(c.title())) / 2, top + H - 22, font.width(c.title()), 10, c.title(), () -> go(new Spread(c, null, 0))); }

        @Override protected void renderWidget(GuiGraphics g, int mx, int my, float pt) { g.drawString(font, getMessage(), getX(), getY() + 1, isHoveredOrFocused() ? 0xC98212 : FAINT, false); }
    }

    /** The name of another page that helps. */
    private class Link extends Key {
        Link(int x, int y, Entry e) { super(x, y, font.width(e.title()) + 10, 10, e.title(), () -> go(page(e))); }

        @Override
        protected void renderWidget(GuiGraphics g, int mx, int my, float pt) {
            int ink = isHoveredOrFocused() ? 0xFFC98212 : 0xFF9A4B1C;
            g.drawString(font, "\u2192", getX(), getY(), ink, false);
            g.drawString(font, getMessage(), getX() + 10, getY(), ink, false);
            g.fill(getX() + 10, getY() + 9, getX() + width, getY() + 10, ink);
        }
    }
}
