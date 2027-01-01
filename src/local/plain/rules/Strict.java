package local.plain.rules;

/** Strict mode's rules. */
public final class Strict {
    /** The emergency exit: build with false and install over the old one, and Plain lets go of everything. */
    public static final boolean ENABLED = true;
    public static final long WAIT = 24 * 3600_000L, WINDOW = 30 * 60_000L;
    public enum State { ON, WAITING, OFF }

    /** askedAt: when you asked to switch it off, or 0. It is off for WINDOW after WAIT, then on again by itself. */
    public static State state(boolean enabled, long askedAt, long now) {
        if (!enabled) return State.OFF;
        if (askedAt <= 0) return State.ON;
        long gone = now - askedAt;
        // A clock set back can only make you wait longer.
        return gone < WAIT ? State.WAITING : gone < WAIT + WINDOW ? State.OFF : State.ON;
    }
}
