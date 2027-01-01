package local.plain;

import android.app.KeyguardManager;
import android.content.*;
import java.util.*;
import org.json.*;

/** Carries an older Plain's choices over, so an update changes nothing you had set. */
final class Migrate {
    private static final int VERSION = 5;
    private static final String INSTAGRAM = "com.instagram.android", KEEP = "com.google.android.keep", PHOTOS = "com.google.android.apps.photos", CALLS = "com.android.contacts", GMAIL = "com.google.android.gm";
    private static final String HOME = CALLS + ",com.android.mms,com.whatsapp," + GMAIL + ",com.google.android.apps.nbu.paisa.user,com.spotify.music,com.brave.browser," + INSTAGRAM;
    private static final String COLOUR = "com.oneplus.camera,com.linkedin.android,com.google.android.apps.photos," + KEEP;

    static void run(Context c) {
        SharedPreferences p = Store.prefs(c);
        int was = p.getInt("version", 0);
        if (was >= VERSION) return;
        // Nothing saved at all means a new phone, which starts with the welcome pages.
        if (!p.getAll().isEmpty()) from(c, p, was);
        p.edit().putInt("version", VERSION).apply();
        Look.forget();
    }

    private static List<String> list(SharedPreferences p, String key, String or) {
        String s = p.getString(key, or);
        List<String> l = new ArrayList<>(s.isEmpty() ? List.of() : Arrays.asList(s.split(",")));
        l.replaceAll(x -> x.equals("com.oneplus.note") ? KEEP : x); // Before version 2.
        return new ArrayList<>(new LinkedHashSet<>(l));
    }

    private static void from(Context c, SharedPreferences p, int was) {
        List<String> home = list(p, "home", HOME), colour = list(p, "colour", COLOUR);
        if (was < 3 && !home.contains(GMAIL)) home.add(home.indexOf("com.whatsapp") + 1, GMAIL);
        JSONObject limits = new JSONObject(), used = new JSONObject();
        try { limits.put(INSTAGRAM, 15); used.put(INSTAGRAM, p.getInt("used", 0)); } catch (JSONException e) { throw new IllegalStateException(e); }
        SharedPreferences.Editor e = p.edit()
            .putString("homeItems", items(home)).putString("dockItems", items(colour)).putStringSet("colourApps", new LinkedHashSet<>(colour))
            .putString("limits", limits.toString()).putLong("usedDay", p.getLong("day", 0))
            .putBoolean("walk", true).putInt("goal", 2000).putInt("bonus", 15)
            .putBoolean("grey", true).putString("drawerCase", "first").putBoolean("welcomed", true)
            .putBoolean("wakeHome", !c.getSystemService(KeyguardManager.class).isDeviceSecure())
            .putString("do.left", "apps").putString("do.right", "none").putString("do.power2", "shortcut:com.anthropic.claude|0|quick_action_voice|Claude voice")
            .putString("do.silent", "zen").putString("do.ring", "calm");
        // Before version 3 the strict switch didn't exist and it was always on.
        if (was == 3) e.putBoolean("strict", true);
        // The old "used" was a number; the new one is a list, so the number has to go first.
        e.remove("used").apply();
        p.edit().putString("used", used.toString()).apply();
        for (Apps.App a : Apps.all(c)) {
            String name = Apps.dialler(a) ? "Calls" : a.pkg().equals(PHOTOS) ? "Google Photos" : a.pkg().equals(KEEP) ? "Keep" : "";
            if (!name.isEmpty()) Store.name(c, a.key, name);
        }
        Apps.forget();
    }
    /** The short names version 3 used on the home page. */
    private static String items(List<String> l) {
        JSONArray a = new JSONArray();
        for (String s : l) a.put(new JSONArray().put("app:" + s).put(s.equals(PHOTOS) ? "Photos" : s.equals(KEEP) ? "Notes" : ""));
        return a.toString();
    }
}
