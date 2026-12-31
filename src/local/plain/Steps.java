package local.plain;

/** Today's steps, worked out from the phone's counter, which only ever counts up since the last restart. */
final class Steps {
    static final int GOAL = 2000;
    long day; int count; long last;

    Steps(long day, int count, long last) { this.day = day; this.count = count; this.last = last; }

    int on(long today) { return today == day ? count : 0; }
    boolean earned(long today) { return on(today) >= GOAL; }

    /** last < 0 means never read before. Steps that straddle midnight are dropped rather than credited to the new day. */
    void read(long today, long raw) {
        long walked = last < 0 ? 0 : raw >= last ? raw - last : raw;
        last = raw;
        if (today != day) { day = today; count = 0; return; }
        count += (int) walked;
    }
}
