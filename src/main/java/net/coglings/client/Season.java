package net.coglings.client;

import java.time.LocalDate;
import java.time.Month;

/** What time of year it is, by the calendar of whoever looks. A few days have something to show for themselves. */
public enum Season {
    NONE, WINTER, PUMPKIN,
    /** Not a time of year: the build day of one Cogling. */
    PARTY;

    private static Season now = NONE;
    private static long asked;
    private static int today;
    private static boolean leap;

    /** Looked up once a minute at most. */
    public static Season now() {
        long t = System.currentTimeMillis();
        if (t - asked > 60_000 || t < asked) {
            asked = t;
            LocalDate day = LocalDate.now();
            now = on(day);
            today = day.getMonthValue() * 100 + day.getDayOfMonth();
            leap = day.isLeapYear();
        }
        return now;
    }

    /** Whether today is this day of the year, given as month * 100 + day. Without a 29 February the 28th stands in for it. */
    public static boolean isToday(int day) {
        now();
        return day != 0 && (day == today || day == 229 && today == 228 && !leap);
    }

    static Season on(LocalDate day) {
        int d = day.getDayOfMonth();
        if (day.getMonth() == Month.DECEMBER && d >= 24 && d <= 26) return WINTER;
        if (day.getMonth() == Month.OCTOBER && d >= 29) return PUMPKIN;
        return NONE;
    }
}
