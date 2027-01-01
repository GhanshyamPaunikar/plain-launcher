package local.plain.rules;

import java.util.function.IntConsumer;

/**
 * Turns one volume button's downs and ups into a press, a double press or a hold.
 * The caller passes the time in and calls tick() at next(), so the timing can be checked without a phone.
 */
public final class Keys {
    public static final int PRESS = 0, TWICE = 1, HOLD = 2, STEP = 3;
    public static final long HOLD_MS = 450, TWICE_MS = 300, REPEAT_MS = 110;
    private enum At { REST, DOWN, GAP, REPEATING, SPENT }

    private final IntConsumer out;
    private boolean press, twice, hold;
    private At at = At.REST;
    private long due = -1;

    /** out receives PRESS, TWICE or HOLD for a button you gave a job, and STEP for an ordinary volume change. */
    public Keys(IntConsumer out) { this.out = out; }

    /** Which of the three have a job. */
    public void map(boolean press, boolean twice, boolean hold) { this.press = press; this.twice = twice; this.hold = hold; }
    public boolean mapped() { return press || twice || hold; }

    /** When tick() is wanted, or -1. */
    public long next() { return due; }

    public void down(long now) {
        if (at == At.GAP && now <= due) { spend(TWICE); return; }
        if (at == At.GAP) single();
        at = At.DOWN;
        due = now + HOLD_MS;
    }

    public void up(long now) {
        if (at == At.DOWN && twice) { at = At.GAP; due = now + TWICE_MS; return; }
        boolean single = at == At.DOWN;
        reset();
        if (single) single();
    }

    public void tick(long now) {
        if (due < 0 || now < due) return;
        switch (at) {
            case GAP: reset(); single(); break;
            case DOWN:
                if (hold) { spend(HOLD); break; }
                // Held with no job for holding: keep changing the volume, as the phone would.
                if (press) { due = -1; break; }
                at = At.REPEATING; // falls through
            case REPEATING: due = now + REPEAT_MS; out.accept(STEP); break;
            default: due = -1;
        }
    }

    public void reset() { at = At.REST; due = -1; }
    private void single() { out.accept(press ? PRESS : STEP); }
    /** Done for this press; the finger still has to come up. */
    private void spend(int what) { at = At.SPENT; due = -1; out.accept(what); }
}
