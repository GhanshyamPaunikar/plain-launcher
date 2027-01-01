package local.plain;

import android.app.AlarmManager;
import android.content.*;
import android.provider.Settings;
import java.time.LocalDate;
import java.util.*;
import local.plain.rules.*;
import org.json.*;

/** Everything Plain remembers. */
final class Store {
    static SharedPreferences prefs(Context c) { return c.getSharedPreferences("plain", 0); }
    static String get(Context c, String key, String or) { return prefs(c).getString(key, or); }
    static int get(Context c, String key, int or) { return prefs(c).getInt(key, or); }
    static boolean get(Context c, String key, boolean or) { return prefs(c).getBoolean(key, or); }
    static void put(Context c, String key, String v) { prefs(c).edit().putString(key, v).apply(); changed(); }
    static void put(Context c, String key, int v) { prefs(c).edit().putInt(key, v).apply(); changed(); }
    static void put(Context c, String key, boolean v) { prefs(c).edit().putBoolean(key, v).apply(); changed(); }
    /** A choice was made, so anything worked out from the old one is stale. */
    static void changed() { Look.forget(); if (GuardService.running != null) GuardService.running.settingsChanged(); }

    /** One line on the home page: what it does, and the name you gave it, or "". */
    static final class Item {
        final String spec, label;
        Item(String spec, String label) { this.spec = spec; this.label = label == null ? "" : label; }
    }
    /** "homeItems" or "dockItems". */
    static List<Item> items(Context c, String list) {
        List<Item> l = new ArrayList<>();
        try {
            JSONArray a = new JSONArray(get(c, list, "[]"));
            for (int i = 0; i < a.length(); i++) l.add(new Item(a.getJSONArray(i).getString(0), a.getJSONArray(i).optString(1)));
        } catch (JSONException e) { android.util.Log.w("Plain", list, e); }
        return l;
    }
    static void items(Context c, String list, List<Item> l) {
        JSONArray a = new JSONArray();
        for (Item i : l) a.put(new JSONArray().put(i.spec).put(i.label));
        put(c, list, a.toString());
    }
    static int indexOf(List<Item> l, String spec) {
        for (int i = 0; i < l.size(); i++) if (l.get(i).spec.equals(spec)) return i;
        return -1;
    }
    /** Adds it to the end, or takes it away. */
    static void toggleItem(Context c, String list, String spec) {
        List<Item> l = items(c, list);
        int at = indexOf(l, spec);
        if (at >= 0) l.remove(at); else l.add(new Item(spec, ""));
        items(c, list, l);
    }

    /** "colourApps" (packages) or "hidden" (app keys). */
    static Set<String> set(Context c, String key) { return new LinkedHashSet<>(prefs(c).getStringSet(key, Set.of())); }
    static void toggleIn(Context c, String key, String value) {
        Set<String> s = set(c, key);
        if (!s.remove(value)) s.add(value);
        prefs(c).edit().putStringSet(key, s).apply(); changed();
    }

    private static JSONObject object(Context c, String key) {
        try { return new JSONObject(get(c, key, "{}")); } catch (JSONException e) { return new JSONObject(); }
    }
    private static JSONObject with(JSONObject o, String key, Object v) {
        try { return o.put(key, v); } catch (JSONException e) { throw new IllegalStateException(e); }
    }

    /** The names you gave apps, by app key. */
    static String name(Context c, String app) { return object(c, "names").optString(app); }
    static void name(Context c, String app, String name) {
        JSONObject o = object(c, "names");
        if (name.isEmpty()) o.remove(app); else with(o, app, name);
        put(c, "names", o.toString());
    }

    /** Minutes a day by package, in the order they were added. */
    static Map<String, Integer> limits(Context c) {
        Map<String, Integer> m = new LinkedHashMap<>();
        JSONObject o = object(c, "limits");
        for (Iterator<String> i = o.keys(); i.hasNext(); ) { String k = i.next(); m.put(k, o.optInt(k)); }
        return m;
    }
    /** 0 takes the limit away. */
    static void limit(Context c, String pkg, int minutes) {
        JSONObject o = object(c, "limits");
        if (minutes <= 0) o.remove(pkg); else with(o, pkg, minutes);
        put(c, "limits", o.toString());
    }

    static long today() { return LocalDate.now().toEpochDay(); }
    static Limit used(Context c) {
        Limit l = new Limit(prefs(c).getLong("usedDay", 0));
        JSONObject o = object(c, "used");
        for (Iterator<String> i = o.keys(); i.hasNext(); ) { String k = i.next(); l.used.put(k, o.optInt(k)); }
        return l;
    }
    static void save(Context c, Limit l) {
        prefs(c).edit().putLong("usedDay", l.day).putString("used", new JSONObject(l.used).toString()).apply();
    }
    /** Seconds left today, with the walking reward if it has been earned. Integer.MAX_VALUE without a limit. */
    static int left(Context c, String pkg) {
        Integer minutes = limits(c).get(pkg);
        if (minutes == null) return Integer.MAX_VALUE;
        return used(c).left(today(), pkg, minutes + (walked(c) ? bonus(c) : 0));
    }
    static boolean over(Context c, String pkg) { return left(c, pkg) == 0; }

    static boolean walking(Context c) { return get(c, "walk", false); }
    static int goal(Context c) { return get(c, "goal", 2000); }
    static int bonus(Context c) { return get(c, "bonus", 15); }
    static boolean walked(Context c) { return walking(c) && steps(c).earned(today(), goal(c)); }
    static Steps steps(Context c) { return new Steps(prefs(c).getLong("stepDay", 0), prefs(c).getInt("steps", 0), prefs(c).getLong("stepRaw", -1)); }
    static void save(Context c, Steps s) { prefs(c).edit().putLong("stepDay", s.day).putInt("steps", s.count).putLong("stepRaw", s.last).apply(); }
    /** What to say once an app's time is used up. */
    static String done(Context c, String pkg) {
        if (!walking(c) || walked(c)) return Apps.label(c, pkg) + " is done for today";
        return "Walk " + (goal(c) - steps(c).on(today())) + " more steps for " + bonus(c) + " more minutes";
    }

    /** When your next alarm rings, or 0. While Plain's own timer is the phone's next alarm, the last real one seen. */
    static long nextAlarm(Context c) {
        AlarmManager.AlarmClockInfo a = c.getSystemService(AlarmManager.class).getNextAlarmClock();
        boolean timer = a != null && a.getShowIntent() != null && c.getPackageName().equals(a.getShowIntent().getCreatorPackage());
        long at = timer ? prefs(c).getLong("realAlarm", 0) : a == null ? 0 : a.getTriggerTime();
        if (!timer) prefs(c).edit().putLong("realAlarm", at).apply();
        return at > System.currentTimeMillis() ? at : 0;
    }

    static Strict.State strict(Context c) { return Strict.state(Strict.ENABLED && get(c, "strict", false), prefs(c).getLong("strictAsked", 0), System.currentTimeMillis()); }
    /** True while the rules may not be loosened. */
    static boolean locked(Context c) { return strict(c) != Strict.State.OFF; }
    static void strictOn(Context c) { prefs(c).edit().putBoolean("strict", true).putLong("strictAsked", 0).apply(); repair(c); }
    static void askStrictOff(Context c, boolean ask) { prefs(c).edit().putLong("strictAsked", ask ? System.currentTimeMillis() : 0).apply(); }

    /** Puts back what Plain depends on if it was switched off: its own service, and automatic time, so a changed date can't buy a new day. */
    static void repair(Context c) {
        if (!Strict.ENABLED) { Admin.letGo(c); return; }
        if (!locked(c) || !Grey.allowed(c)) return;
        ContentResolver r = c.getContentResolver();
        for (String key : new String[]{Settings.Global.AUTO_TIME, Settings.Global.AUTO_TIME_ZONE})
            if (Settings.Global.getInt(r, key, 0) != 1) Settings.Global.putInt(r, key, 1);
        if (guarding(c)) return;
        String me = new ComponentName(c, GuardService.class).flattenToString(), on = Settings.Secure.getString(r, Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES);
        Settings.Secure.putString(r, Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES, on == null || on.isEmpty() ? me : on + ":" + me);
        Settings.Secure.putInt(r, Settings.Secure.ACCESSIBILITY_ENABLED, 1);
    }
    /** Whether Plain is on in Accessibility. Asks the phone, because our own service takes a moment to start after an update. */
    static boolean guarding(Context c) {
        String on = Settings.Secure.getString(c.getContentResolver(), Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES);
        ComponentName me = new ComponentName(c, GuardService.class);
        if (on != null) for (String s : on.split(":")) if (me.equals(ComponentName.unflattenFromString(s))) return true;
        return false;
    }
}
