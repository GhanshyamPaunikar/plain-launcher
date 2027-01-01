package local.plain;

import android.content.*;
import android.content.pm.PackageManager;
import android.provider.Settings;

/** Turns the whole phone black and white, and back. Needs a permission that only a computer can give. */
final class Grey {
    static final String PERMISSION = "android.permission.WRITE_SECURE_SETTINGS";
    private static final String MODE = "accessibility_display_daltonizer", ON = "accessibility_display_daltonizer_enabled", INVERSION = "accessibility_display_inversion_enabled";

    /** Colour everywhere until the screen goes off. */
    static boolean forNow;

    static boolean allowed(Context c) { return c.checkSelfPermission(PERMISSION) == PackageManager.PERMISSION_GRANTED; }
    static boolean on(Context c) { return Store.get(c, "grey", false) && allowed(c); }

    static void set(Context c, boolean on) {
        if (!allowed(c)) return;
        if (on) {
            // Somebody who uses colour correction for their eyes gets it back in every app that opens in colour.
            int mode = read(c, ON, 0) == 1 ? read(c, MODE, 0) : 0;
            Store.prefs(c).edit().putInt("ownCorrection", mode).putBoolean("grey", true).apply();
        } else {
            colour(c, true);
            put(c, INVERSION, Store.get(c, "inversion", 0));
            Store.prefs(c).edit().putBoolean("grey", false).putBoolean("inColour", false).apply();
        }
        Store.changed();
    }

    /** True colour: no greyscale and no inversion. Leaving it puts inversion back the way you had it. */
    static void colour(Context c, boolean on) {
        if (!on(c)) return;
        on |= forNow;
        SharedPreferences p = Store.prefs(c);
        boolean was = p.getBoolean("inColour", false);
        if (on && !was) p.edit().putBoolean("inColour", true).putInt("inversion", read(c, INVERSION, 0)).apply();
        if (on) put(c, INVERSION, 0);
        else if (was) {
            put(c, INVERSION, p.getInt("inversion", 0));
            p.edit().putBoolean("inColour", false).apply();
        }
        int own = p.getInt("ownCorrection", 0);
        put(c, MODE, on ? own : 0);
        put(c, ON, on && own == 0 ? 0 : 1);
    }

    /** Plain's own pages keep their colour when the theme has any. */
    static void home(Context c) { colour(c, Look.now(c).colourful); }
    static void opening(Context c, String pkg) { colour(c, wants(c, pkg)); }
    static boolean wants(Context c, String pkg) { return Store.set(c, "colourApps").contains(pkg); }

    private static int read(Context c, String key, int or) { return Settings.Secure.getInt(c.getContentResolver(), key, or); }
    private static void put(Context c, String key, int v) { if (read(c, key, -1) != v) Settings.Secure.putInt(c.getContentResolver(), key, v); }
}
