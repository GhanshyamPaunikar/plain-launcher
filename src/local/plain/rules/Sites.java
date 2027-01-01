package local.plain.rules;

import java.util.*;

/** Websites that count as the app they belong to, so a limit can't be dodged in a browser. */
public final class Sites {
    private static final Map<String, List<String>> OF = new HashMap<>();
    static {
        OF.put("com.instagram.android", List.of("instagram.com"));
        OF.put("com.instagram.barcelona", List.of("threads.com", "threads.net"));
        OF.put("com.google.android.youtube", List.of("youtube.com"));
        OF.put("com.facebook.katana", List.of("facebook.com"));
        OF.put("com.twitter.android", List.of("x.com", "twitter.com"));
        OF.put("com.zhiliaoapp.musically", List.of("tiktok.com"));
        OF.put("com.ss.android.ugc.trill", List.of("tiktok.com"));
        OF.put("com.reddit.frontpage", List.of("reddit.com"));
        OF.put("com.snapchat.android", List.of("snapchat.com"));
        OF.put("com.pinterest", List.of("pinterest.com"));
        OF.put("com.linkedin.android", List.of("linkedin.com"));
        OF.put("com.netflix.mediaclient", List.of("netflix.com"));
        OF.put("com.discord", List.of("discord.com"));
        OF.put("tv.twitch.android.app", List.of("twitch.tv"));
        OF.put("com.quora.android", List.of("quora.com"));
        OF.put("com.tumblr", List.of("tumblr.com"));
    }

    /** The website a limit on this app also covers, or "". */
    public static String of(String app) { return OF.containsKey(app) ? OF.get(app).get(0) : ""; }

    /** True only when the address bar is on the app's own site, not for a search that mentions it. */
    public static boolean match(String app, String bar) {
        if (bar == null || !OF.containsKey(app)) return false;
        String s = bar.trim().toLowerCase(Locale.ROOT);
        if (s.contains(" ")) return false;
        String host = s.replaceFirst("^https?://", "").split("[/?#:]", 2)[0];
        if (host.equals("music.youtube.com")) return false; // Listening isn't scrolling.
        for (String site : OF.get(app)) if (host.equals(site) || host.endsWith("." + site)) return true;
        return false;
    }
}
