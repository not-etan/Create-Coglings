package net.coglings.client;

import java.time.LocalDate;
import java.time.Month;

/** What time of year it is, by the calendar of whoever looks. A few days have something to show for themselves. */
public enum Season {
    NONE, WINTER, PUMPKIN;

    private static Season now = NONE;
    private static long asked;

    /** Looked up once a minute at most. */
    public static Season now() {
        long t = System.currentTimeMillis();
        if (t - asked > 60_000 || t < asked) {
            asked = t;
            now = on(LocalDate.now());
        }
        return now;
    }

    static Season on(LocalDate day) {
        int d = day.getDayOfMonth();
        if (day.getMonth() == Month.DECEMBER && d >= 24 && d <= 26) return WINTER;
        if (day.getMonth() == Month.OCTOBER && d >= 29) return PUMPKIN;
        return NONE;
    }
}
