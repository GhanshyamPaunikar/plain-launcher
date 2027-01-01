package local.plain.rules;

import java.util.*;

/** Today's seconds in each limited app, and what is left of an allowance. */
public final class Limit {
    public long day;
    public final Map<String, Integer> used = new TreeMap<>();

    public Limit(long day) { this.day = day; }

    private void roll(long today) { if (today != day) { day = today; used.clear(); } }

    public void add(long today, String app, int seconds) {
        roll(today);
        if (seconds > 0) used.merge(app, seconds, Integer::sum);
    }

    /** Seconds left today out of this many minutes. */
    public int left(long today, String app, int minutes) {
        roll(today);
        return Math.max(0, minutes * 60 - used.getOrDefault(app, 0));
    }

    /** Rounded up, so "1 min left" stays true until the very end. */
    public static int minutes(int seconds) { return (seconds + 59) / 60; }
}
