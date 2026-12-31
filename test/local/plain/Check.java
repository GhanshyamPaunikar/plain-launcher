package local.plain;

public class Check {
    static void t(boolean ok, String what) { if (!ok) throw new AssertionError(what); }
    public static void main(String[] a) {
        Limit l = new Limit(1, 0, false);
        t(l.minutesLeft(1) == 15, "full"); l.add(1, Limit.SECONDS - 1);
        t(!l.over(1) && l.minutesLeft(1) == 1, "one second left"); l.add(1, 1);
        t(l.over(1) && l.minutesLeft(1) == 0, "over"); t(!l.over(2) && l.used == 0, "new day resets");
        l.add(2, -50); t(l.used == 0, "clock going backwards adds nothing");
        Limit w = new Limit(1, Limit.SECONDS, true);
        t(!w.over(1) && w.minutesLeft(1) == 15, "walk gives 15 more"); w.add(1, Limit.BONUS); t(w.over(1), "bonus runs out");
        Steps s1 = new Steps(0, 0, -1);
        s1.read(5, 90000); t(s1.on(5) == 0, "old steps don't count");
        s1.read(5, 91999); t(s1.on(5) == 1999 && !s1.earned(5), "one step short");
        s1.read(5, 92000); t(s1.earned(5) && !s1.earned(6), "earned today only");
        s1.read(6, 92040); t(s1.on(6) == 0, "new day starts at zero"); s1.read(6, 92050); t(s1.on(6) == 10, "then counts");
        s1.read(6, 7); t(s1.on(6) == 17, "phone restart keeps today's steps");
        for (String s : new String[]{"instagram.com", "www.instagram.com/reels", "https://m.instagram.com/?x=1", "Instagram.com:443/"}) t(Limit.isInstagramUrl(s), s);
        for (String s : new String[]{null, "", "how to quit instagram.com", "notinstagram.com", "google.com/search?q=instagram.com", "instagram.com.evil.org"}) t(!Limit.isInstagramUrl(s), "" + s);
        long day = 24 * 3600_000L, min = 60_000L, at = 100 * day;
        t(Strict.state(true, 0, at) == Strict.State.ON, "strict by default");
        t(Strict.state(true, at, at + day - 1) == Strict.State.WAITING, "still waiting after 23:59:59");
        t(Strict.state(true, at, at + day) == Strict.State.OFF && Strict.state(true, at, at + day + 30 * min - 1) == Strict.State.OFF, "off for half an hour");
        t(Strict.state(true, at, at + day + 30 * min) == Strict.State.ON, "comes back by itself");
        t(Strict.state(true, at, at - day) == Strict.State.WAITING, "clock set back doesn't help");
        t(Strict.state(false, 0, at) == Strict.State.OFF, "emergency exit");
        System.out.println("Checks passed");
    }
}
