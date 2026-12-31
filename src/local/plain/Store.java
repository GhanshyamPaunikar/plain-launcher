package local.plain;

import android.content.*;
import android.provider.Settings;
import java.time.LocalDate;
import java.util.*;

/** Everything Plain remembers, plus the greyscale switch. */
final class Store {
    static final String INSTAGRAM = "com.instagram.android";
    static final String KEEP = "com.google.android.keep";
    static final String PHOTOS = "com.google.android.apps.photos";
    static final String CALLS = "com.android.contacts";
    static final String GMAIL = "com.google.android.gm";
    private static final String HOME = CALLS + ",com.android.mms,com.whatsapp," + GMAIL + ",com.google.android.apps.nbu.paisa.user,com.spotify.music,com.brave.browser," + INSTAGRAM;
    private static final String COLOUR = "com.oneplus.camera,com.linkedin.android,com.google.android.apps.photos," + KEEP;

    static SharedPreferences prefs(Context c) { return c.getSharedPreferences("plain", 0); }
    static List<String> list(Context c, String key) {
        String s = prefs(c).getString(key, key.equals("home") ? HOME : COLOUR);
        return new ArrayList<>(s.isEmpty() ? List.of() : Arrays.asList(s.split(",")));
    }
    static void toggle(Context c, String key, String pkg) {
        List<String> l = list(c, key);
        if (!l.remove(pkg)) l.add(pkg);
        save(c, key, l);
    }
    static void save(Context c, String key, List<String> l) { prefs(c).edit().putString(key, String.join(",", l)).apply(); }

    /** When your next alarm rings, or 0. While Plain's own timer is the phone's next alarm, the last real one seen. */
    static long nextAlarm(Context c) {
        android.app.AlarmManager.AlarmClockInfo a = c.getSystemService(android.app.AlarmManager.class).getNextAlarmClock();
        boolean timer = a != null && a.getShowIntent() != null && c.getPackageName().equals(a.getShowIntent().getCreatorPackage());
        long at = timer ? prefs(c).getLong("realAlarm", 0) : a == null ? 0 : a.getTriggerTime();
        if (!timer) prefs(c).edit().putLong("realAlarm", at).apply();
        return at > System.currentTimeMillis() ? at : 0;
    }

    static Strict.State strict(Context c) { return Strict.state(Strict.ENABLED && prefs(c).getBoolean("strict", false), prefs(c).getLong("strictAsked", 0), System.currentTimeMillis()); }
    /** Whether the rules may be loosened right now. */
    static boolean locked(Context c) { return strict(c) != Strict.State.OFF; }
    static void strictOn(Context c) { prefs(c).edit().putBoolean("strict", true).putLong("strictAsked", 0).apply(); repair(c); }
    static void askStrictOff(Context c, boolean ask) { prefs(c).edit().putLong("strictAsked", ask ? System.currentTimeMillis() : 0).apply(); }

    /** Puts back what Plain depends on if it was switched off: its own service, and automatic time, so a changed date can't buy a new day. */
    static void repair(Context c) {
        if (!Strict.ENABLED) { Admin.letGo(c); return; }
        if (!locked(c) || !canSwitchColour(c)) return;
        ContentResolver r = c.getContentResolver();
        for (String key : new String[]{Settings.Global.AUTO_TIME, Settings.Global.AUTO_TIME_ZONE})
            if (Settings.Global.getInt(r, key, 0) != 1) Settings.Global.putInt(r, key, 1);
        String me = new ComponentName(c, GuardService.class).flattenToString(), on = Settings.Secure.getString(r, Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES);
        if (on != null && Arrays.asList(on.split(":")).contains(me)) return;
        Settings.Secure.putString(r, Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES, on == null || on.isEmpty() ? me : on + ":" + me);
        Settings.Secure.putInt(r, Settings.Secure.ACCESSIBILITY_ENABLED, 1);
    }

    static long today() { return LocalDate.now().toEpochDay(); }
    static Limit limit(Context c) { return new Limit(prefs(c).getLong("day", 0), prefs(c).getInt("used", 0), steps(c).earned(today())); }
    static Steps steps(Context c) { return new Steps(prefs(c).getLong("stepDay", 0), prefs(c).getInt("steps", 0), prefs(c).getLong("stepRaw", -1)); }
    static void save(Context c, Steps s) { prefs(c).edit().putLong("stepDay", s.day).putInt("steps", s.count).putLong("stepRaw", s.last).apply(); }
    /** What to say once Instagram's time is used up. */
    static String instagramDone(Context c) {
        Steps s = steps(c);
        return s.earned(today()) ? "Instagram is done for today" : "Walk " + (Steps.GOAL - s.on(today())) + " more steps for 15 more minutes";
    }
    static void save(Context c, Limit l) { prefs(c).edit().putLong("day", l.day).putInt("used", l.used).apply(); }

    /** The side slider, read through the sound mode it sets: silent = Zen, vibrate = normal, ring = meditation. */
    private static int ringer(Context c) { return c.getSystemService(android.media.AudioManager.class).getRingerMode(); }
    static boolean zen(Context c) { return ringer(c) == android.media.AudioManager.RINGER_MODE_SILENT; }
    static boolean calm(Context c) { return ringer(c) == android.media.AudioManager.RINGER_MODE_NORMAL; }
    static boolean wantsColour(Context c, String pkg) { return list(c, "colour").contains(pkg); }

    static boolean canSwitchColour(Context c) {
        return c.checkSelfPermission("android.permission.WRITE_SECURE_SETTINGS") == android.content.pm.PackageManager.PERMISSION_GRANTED;
    }
    /** True colour: no greyscale and no inversion. Leaving it puts inversion back the way you had it. */
    static void colour(Context c, boolean on) {
        if (!canSwitchColour(c)) return;
        SharedPreferences p = prefs(c);
        boolean was = p.getBoolean("inColour", false);
        if (on && !was) p.edit().putBoolean("inColour", true).putInt("inversion", Settings.Secure.getInt(c.getContentResolver(), INVERSION, 0)).apply();
        if (on) put(c, INVERSION, 0);
        else if (was) {
            put(c, INVERSION, p.getInt("inversion", 0));
            p.edit().putBoolean("inColour", false).apply();
        }
        put(c, "accessibility_display_daltonizer", 0);
        put(c, "accessibility_display_daltonizer_enabled", on ? 0 : 1);
    }
    private static final String INVERSION = "accessibility_display_inversion_enabled";
    private static void put(Context c, String key, int v) {
        ContentResolver r = c.getContentResolver();
        if (Settings.Secure.getInt(r, key, -1) != v) Settings.Secure.putInt(r, key, v);
    }

    /** Version 3 puts Gmail on the home screen, after WhatsApp. */
    private static void addGmail(Context c) {
        List<String> l = list(c, "home");
        if (!l.contains(GMAIL)) l.add(l.indexOf("com.whatsapp") + 1, GMAIL);
        save(c, "home", l);
    }

    /** Brings an older Plain's choices up to date. Version 2 swapped OnePlus Notes for Google Keep. */
    static void migrate(Context c) {
        // Before version 4 Strict mode was always on; now a new install starts without it.
        int version = prefs(c).getInt("version", 0);
        if (version >= 4) return;
        if (version == 3) prefs(c).edit().putBoolean("strict", true).apply();
        else migrateLists(c, version);
        prefs(c).edit().putInt("version", 4).apply();
    }
    private static void migrateLists(Context c, int version) {
        if (version == 2) { addGmail(c); return; }
        for (String key : new String[]{"home", "colour"}) {
            List<String> l = list(c, key);
            l.replaceAll(s -> s.equals("com.oneplus.note") ? KEEP : s);
            save(c, key, new ArrayList<>(new LinkedHashSet<>(l)));
        }
        addGmail(c);
    }
}
