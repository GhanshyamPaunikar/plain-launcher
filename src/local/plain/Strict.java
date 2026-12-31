package local.plain;

/** Strict mode's rules. Pure Java so they can be checked on the Mac. */
final class Strict {
    /** The emergency exit: build with false and install from the Mac, and Plain lets go of everything. */
    static final boolean ENABLED = true;
    static final long WAIT = 24 * 3600_000L, WINDOW = 30 * 60_000L;
    enum State { ON, WAITING, OFF }

    /** askedAt: when you asked to switch it off, or 0. It is off for WINDOW after WAIT, then on again by itself. */
    static State state(boolean enabled, long askedAt, long now) {
        if (!enabled) return State.OFF;
        if (askedAt <= 0) return State.ON;
        long gone = now - askedAt;
        // A clock set back can only make you wait longer.
        return gone < WAIT ? State.WAITING : gone < WAIT + WINDOW ? State.OFF : State.ON;
    }
}
