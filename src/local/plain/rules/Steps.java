package local.plain.rules;

/** Today's steps, worked out from the phone's counter, which only ever counts up since the last restart. */
public final class Steps {
    public long day, last;
    public int count;

    public Steps(long day, int count, long last) { this.day = day; this.count = count; this.last = last; }

    public int on(long today) { return today == day ? count : 0; }
    public boolean earned(long today, int goal) { return on(today) >= goal; }

    /** last < 0 means never read before. Steps that straddle midnight are dropped rather than credited to the new day. */
    public void read(long today, long raw) {
        long walked = last < 0 ? 0 : raw >= last ? raw - last : raw;
        last = raw;
        if (today != day) { day = today; count = 0; return; }
        count += (int) walked;
    }
}
