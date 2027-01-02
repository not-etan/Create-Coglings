package net.coglings.entity;

import java.util.Arrays;
import net.coglings.card.Job;
import net.minecraft.nbt.CompoundTag;

/** What a Cogling has done in its life, counted for each job, and the pins it has earned with it. They change nothing about its work. */
public final class Service {
    /** From how much on there is a pin of iron, of gold and of diamond. */
    private static int[] steps(Job j) {
        return switch (j) {
            case HAUL -> new int[] {1_000, 10_000, 100_000};   // items brought
            case CRANK -> new int[] {1_000, 10_000, 50_000};   // turns of the crank
            case HARVEST -> new int[] {250, 2_500, 25_000};    // plants
            case GATHER -> new int[] {500, 5_000, 50_000};     // items picked up
            case OPERATE -> new int[] {50, 500, 5_000};        // machines set
            case MAINTAIN -> new int[] {25, 250, 2_500};       // mates helped, blocks mended
            case GUARD -> new int[] {10, 100, 1_000};          // monsters
            case HERD -> new int[] {25, 250, 2_500};           // animals fed, shorn and milked
            case ROUTE -> new int[] {10, 100, 1_000};          // stops
            case FISH -> new int[] {25, 250, 2_500};           // catches
        };
    }

    public static final int GRADES = 3;

    /** Its name: "Gold Pin for Hauling". */
    public static net.minecraft.network.chat.MutableComponent pin(Job j, int grade) {
        return net.minecraft.network.chat.Component.translatable("create_coglings.service.pin." + Math.clamp(grade, 1, GRADES), net.minecraft.network.chat.Component.translatable("create_coglings.service.for." + j.getSerializedName())).withStyle(COLORS[Math.clamp(grade, 1, GRADES) - 1]);
    }

    /** One line of the record: "4,210 items brought (next pin at 10,000)", in the colour of its pin. */
    public static net.minecraft.network.chat.MutableComponent line(Job j, long n) {
        int g = grade(j, n), next = next(j, n);
        var t = net.minecraft.network.chat.Component.translatable("create_coglings.service.done." + j.getSerializedName(), String.format("%,d", n)).withStyle(g == 0 ? net.minecraft.ChatFormatting.GRAY : COLORS[g - 1]);
        return next == 0 ? t : t.append(net.minecraft.network.chat.Component.literal(" (").append(net.minecraft.network.chat.Component.translatable("create_coglings.service.next", String.format("%,d", next))).append(")").withStyle(net.minecraft.ChatFormatting.DARK_GRAY));
    }

    private static final net.minecraft.ChatFormatting[] COLORS = {net.minecraft.ChatFormatting.WHITE, net.minecraft.ChatFormatting.GOLD, net.minecraft.ChatFormatting.AQUA};

    /** 0 for no pin yet, up to 3 for the best. */
    public static int grade(Job j, long n) {
        int g = 0;
        for (int s : steps(j)) if (n >= s) g++;
        return g;
    }

    /** What the next pin takes, or 0 when there is none left. */
    public static int next(Job j, long n) {
        for (int s : steps(j)) if (n < s) return s;
        return 0;
    }

    private final Cogling c;
    private final long[] done = new long[Job.values().length];
    /** What is not a whole one yet: a crank turns a bit at a time. */
    private double turn;
    private boolean changed;

    Service(Cogling c) { this.c = c; }

    public long of(Job j) { return done[j.ordinal()]; }

    public void add(Job j, int n) {
        if (n <= 0 || c.level().isClientSide) return;
        int i = j.ordinal(), before = grade(j, done[i]);
        done[i] += n;
        c.mastery().learn(j);
        c.friends().delivered(j);
        c.award("first_job");
        c.award("job/" + j.getSerializedName()); // not shown to anyone; for quests, its own and those of packs
        if (c.trade() == net.coglings.card.Trade.STOKER) c.award("job/stoker");
        changed = true;
        int now = grade(j, done[i]);
        if (now > before) {
            tell();
            c.earned(j, now);
        }
    }

    /** One tick at a crank with this many RPM. */
    public void cranked(int rpm) {
        turn += rpm / 1200.0;
        if (turn < 1) return;
        add(Job.CRANK, (int) turn);
        turn -= (int) turn;
    }

    /** Now and then: nobody has to know about every single item at once. */
    void tick() { if (changed) tell(); }

    private void tell() {
        changed = false;
        c.showDeeds(done.clone());
    }

    void save(CompoundTag t) {
        CompoundTag s = new CompoundTag();
        for (Job j : Job.values()) if (of(j) > 0) s.putLong(j.getSerializedName(), of(j));
        if (!s.isEmpty()) t.put("Service", s);
    }

    void load(CompoundTag t) {
        CompoundTag s = t.getCompound("Service");
        Arrays.fill(done, 0);
        for (Job j : Job.values()) done[j.ordinal()] = Math.max(0, s.getLong(j.getSerializedName()));
        tell();
    }
}
