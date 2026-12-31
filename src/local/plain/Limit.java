package local.plain;

/** Daily allowance. Pure Java so it can be checked on the Mac. */
final class Limit {
    static final int SECONDS = 15 * 60, BONUS = 15 * 60;
    long day; int used;
    private final boolean earned;

    /** earned: today's walk is done, which adds the bonus. */
    Limit(long day, int used, boolean earned) { this.day = day; this.used = used; this.earned = earned; }

    private int allowed() { return earned ? SECONDS + BONUS : SECONDS; }

    void roll(long today) { if (today != day) { day = today; used = 0; } }
    void add(long today, int seconds) { roll(today); used += Math.max(0, seconds); }
    boolean over(long today) { roll(today); return used >= allowed(); }
    int minutesLeft(long today) { roll(today); return Math.max(0, (allowed() - used + 59) / 60); }

    /** True only for instagram.com itself, not for a search that mentions it. */
    static boolean isInstagramUrl(String bar) {
        if (bar == null) return false;
        String s = bar.trim().toLowerCase(java.util.Locale.ROOT);
        if (s.contains(" ")) return false;
        s = s.replaceFirst("^https?://", "");
        String host = s.split("[/?#:]", 2)[0];
        return host.equals("instagram.com") || host.endsWith(".instagram.com");
    }
}
