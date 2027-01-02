package net.coglings.client.handbook;

import javax.annotation.Nullable;
import net.coglings.CoglingsConfig;
import net.coglings.Training;
import net.coglings.Upgrade;
import net.coglings.card.PointMode;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.chat.Style;

/** The handbook's writing: _words that matter_ between underscores as in Create's tooltips, and {take}, {deposit}, {work}, {watch} or {post} for a mark's little square in its colour. {n} begins a new line. */
final class Words {
    static final int INK = 0x3F3022, FAINT = 0x715C3C, STRONG = 0x9A4B1C;

    private Words() {}

    /** The colour a mark has in the world, a little darker, for it stands on paper here. */
    static int ink(PointMode m) { return (int) ((m.color >> 16 & 255) * 0.84) << 16 | (int) ((m.color >> 8 & 255) * 0.78) << 8 | (int) ((m.color & 255) * 0.84); }

    /** Numbers and names that depend on the settings of this world. */
    static String fill(String s, @Nullable Handbook.Entry e) {
        if (s.indexOf('{') < 0) return s;
        s = s.replace("{range}", "" + CoglingsConfig.workRange(false)).replace("{dock}", "" + CoglingsConfig.dockRange(false)).replace("{board}", "" + CoglingsConfig.get(CoglingsConfig.BOARD_RANGE)).replace("{slots}", "" + Upgrade.slots()).replace("{party}", "" + CoglingsConfig.get(CoglingsConfig.PARTY_SIZE));
        if (s.contains("{rank")) s = s.replace("{rank_two}", Training.time(Training.until(2)).getString()).replace("{rank_five}", Training.time(Training.until(Training.RANKS)).getString());
        return e != null && e.upgrade != null ? s.replace("{effect}", e.upgrade.effect().getString()) : s;
    }

    static Component of(String s) {
        s = s.replace("{n}", "\n");
        MutableComponent all = Component.empty();
        StringBuilder run = new StringBuilder();
        boolean strong = false;
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            int end = c == '{' ? s.indexOf('}', i) : -1;
            PointMode m = end < 0 ? null : PointMode.CODEC.byName(s.substring(i + 1, end));
            if (c != '_' && m == null) {
                run.append(c);
                continue;
            }
            put(all, run, strong);
            if (c == '_') strong = !strong;
            else {
                all.append(Component.literal("\u25A0").withStyle(Style.EMPTY.withColor(ink(m))));
                i = end;
            }
        }
        put(all, run, strong);
        return all;
    }

    private static void put(MutableComponent all, StringBuilder run, boolean strong) {
        if (!run.isEmpty()) all.append(Component.literal(run.toString()).withStyle(Style.EMPTY.withColor(strong ? STRONG : INK)));
        run.setLength(0);
    }

    /** Without any signs, for the search. */
    static String plain(String s) { return s.replace("_", "").replace("{n}", " ").replaceAll("\\{\\w+} ?", ""); }
}
