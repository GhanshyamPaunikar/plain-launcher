package local.plain.rules;

import java.util.*;

public class Check {
    static void t(boolean ok, String what) { if (!ok) throw new AssertionError(what); }

    static void limits() {
        String ig = "com.instagram.android", yt = "com.google.android.youtube";
        Limit l = new Limit(1);
        t(l.left(1, ig, 15) == 900, "full"); l.add(1, ig, 899);
        t(l.left(1, ig, 15) == 1 && Limit.minutes(1) == 1, "one second left still says 1 min"); l.add(1, ig, 1);
        t(l.left(1, ig, 15) == 0, "over"); t(l.left(1, yt, 15) == 900, "apps don't share a limit");
        t(l.left(1, ig, 30) == 900, "walking adds minutes"); l.add(1, ig, -50); t(l.left(1, ig, 15) == 0, "clock going backwards gives nothing back");
        t(l.left(2, ig, 15) == 900, "new day resets"); t(Limit.minutes(0) == 0 && Limit.minutes(61) == 2, "rounding");
    }

    static void steps() {
        Steps s = new Steps(0, 0, -1);
        s.read(5, 90000); t(s.on(5) == 0, "old steps don't count");
        s.read(5, 91999); t(s.on(5) == 1999 && !s.earned(5, 2000), "one step short");
        s.read(5, 92000); t(s.earned(5, 2000) && !s.earned(6, 2000) && !s.earned(5, 2001), "earned today only, against your own goal");
        s.read(6, 92040); t(s.on(6) == 0, "new day starts at zero"); s.read(6, 92050); t(s.on(6) == 10, "then counts");
        s.read(6, 7); t(s.on(6) == 17, "phone restart keeps today's steps");
    }

    static void sites() {
        String ig = "com.instagram.android";
        for (String s : new String[]{"instagram.com", "www.instagram.com/reels", "https://m.instagram.com/?x=1", "Instagram.com:443/"}) t(Sites.match(ig, s), s);
        for (String s : new String[]{null, "", "how to quit instagram.com", "notinstagram.com", "google.com/search?q=instagram.com", "instagram.com.evil.org"}) t(!Sites.match(ig, s), "" + s);
        t(Sites.match("com.google.android.youtube", "m.youtube.com/shorts") && !Sites.match("com.google.android.youtube", "music.youtube.com"), "music is not scrolling");
        t(Sites.match("com.twitter.android", "x.com/home") && !Sites.match("com.twitter.android", "netflix.com"), "x.com is not every site ending in x");
        t(!Sites.match("com.example.other", "instagram.com") && Sites.of("com.example.other").isEmpty(), "unknown app has no site");
    }

    static void strict() {
        long day = 24 * 3600_000L, min = 60_000L, at = 100 * day;
        t(Strict.state(true, 0, at) == Strict.State.ON, "strict by default");
        t(Strict.state(true, at, at + day - 1) == Strict.State.WAITING, "still waiting after 23:59:59");
        t(Strict.state(true, at, at + day) == Strict.State.OFF && Strict.state(true, at, at + day + 30 * min - 1) == Strict.State.OFF, "off for half an hour");
        t(Strict.state(true, at, at + day + 30 * min) == Strict.State.ON, "comes back by itself");
        t(Strict.state(true, at, at - day) == Strict.State.WAITING, "clock set back doesn't help");
        t(Strict.state(false, 0, at) == Strict.State.OFF, "emergency exit");
    }

    /** Plays "d100 u180" (down at 100 ms, up at 180 ms) and returns what came out, as P, T, H and S. */
    static String play(boolean press, boolean twice, boolean hold, String script) {
        StringBuilder out = new StringBuilder();
        Keys k = new Keys(i -> out.append("PTHS".charAt(i)));
        k.map(press, twice, hold);
        for (String s : (script + " e9000").split(" ")) {
            long at = Long.parseLong(s.substring(1));
            while (k.next() >= 0 && k.next() <= at) k.tick(k.next());
            if (s.charAt(0) == 'd') k.down(at); else if (s.charAt(0) == 'u') k.up(at);
        }
        return out.toString();
    }

    static void keys() {
        t(play(false, false, true, "d0 u100").equals("S"), "a short press is still volume when only holding has a job");
        t(play(false, false, true, "d0 u900").equals("H"), "hold runs once, at the threshold, and changes no volume");
        t(play(false, true, false, "d0 u80 d200 u280").equals("T"), "double press changes no volume");
        t(play(false, true, false, "d0 u80").equals("S"), "a single press becomes volume after the wait");
        t(play(false, true, false, "d0 u80 d500 u580").equals("SS"), "two slow presses are two steps");
        t(play(true, false, false, "d0 u80 d200 u280").equals("PP"), "press jobs run each time");
        t(play(true, false, false, "d0 u2000").equals("P"), "a long press without a hold job is one press");
        t(play(true, true, true, "d0 u80 d200 u280 d1000 u1100 d2000 u2900").equals("TPH"), "all three together");
        t(play(false, true, false, "d0 u800").matches("S{3,5}"), "holding with no job ramps the volume");
        t(play(false, true, true, "d0 u80 d200 u2000").equals("T"), "holding the second press is still a double press");
    }

    static void looks() {
        for (Theme a : Theme.ALL) {
            t(Tint.contrast(a.text, a.back) >= 6, a.name + " text is hard to read: " + Tint.contrast(a.text, a.back));
            t(Tint.contrast(Tint.dim(a.text, a.back), a.back) >= 4.4, a.name + " small text is hard to read");
            t(Tint.contrast(a.accent, a.back) >= 4.4, a.name + " accent is hard to read: " + Tint.contrast(a.accent, a.back));
        }
        t(Theme.of("plain").back == 0xFF000000 && Theme.of("nonsense").id.equals("plain"), "unknown theme falls back");
        t(!Tint.colourful(0xFF000000) && !Tint.colourful(0xFFF2EFE8) && Tint.colourful(0xFF0E1626), "colourful");
        t(Tint.parse("#1a2B3c") == 0xFF1A2B3C && Tint.parse("fff") == 0xFFFFFFFF && Tint.parse("nope") == null && Tint.parse("") == null, "hex");
        t(Tint.hex(0xFF0A0B0C).equals("#0A0B0C") && Tint.mix(0xFF000000, 0xFFFFFFFF, 0.5) == 0xFF808080, "mix");
    }

    static void words() {
        t(Words.time(10, 24).equals("Ten\ntwenty-four") && Words.time(0, 0).equals("Twelve\no\u2019clock") && Words.time(13, 5).equals("One\noh five") && Words.time(23, 30).equals("Eleven\nthirty"), "clock in words");
        t(Words.letters("BookMyShow", "first").equals("Bookmyshow") && Words.letters("BookMyShow", "").equals("BookMyShow") && Words.letters("", "first").isEmpty(), "letters");
    }

    public static void main(String[] a) {
        limits(); steps(); sites(); strict(); keys(); looks(); words();
        System.out.println("Checks passed");
    }
}
