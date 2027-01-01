package local.plain;

import android.content.*;
import android.net.Uri;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.util.*;
import org.json.*;

/** Your choices as one small file, to keep or to move to another phone. Time used and Strict mode are left out on purpose. */
final class Backup {
    private static final Set<String> TEXTS = Set.of("theme", "font", "wall", "homeItems", "dockItems", "names", "limits", "align", "place", "clockStyle", "homeCase", "drawerCase", "rhythm");
    private static final Set<String> SWITCHES = Set.of("showClock", "showDate", "showBattery", "showSteps", "showWeather", "showAlarm", "showTimer", "statusBar", "wakeHome", "drawerKeys", "drawerLetters", "drawerJump", "walk", "greyCamera", "lock", "calmVibrate", "calmBell");
    private static final Set<String> LISTS = Set.of("colourApps", "hidden");
    /** Least and most, so a file edited by hand can't break the home page. */
    private static final Map<String, int[]> NUMBERS = new HashMap<>();
    static {
        NUMBERS.put("size", new int[]{16, 40}); NUMBERS.put("gap", new int[]{0, 2}); NUMBERS.put("clockSize", new int[]{0, 2}); NUMBERS.put("wallDim", new int[]{0, 90});
        NUMBERS.put("goal", new int[]{500, 20000}); NUMBERS.put("bonus", new int[]{5, 60}); NUMBERS.put("timerMinutes", new int[]{1, 180}); NUMBERS.put("calmMinutes", new int[]{1, 20});
        for (String s : new String[]{"customBack", "customText", "customAccent"}) NUMBERS.put(s, new int[]{Integer.MIN_VALUE, Integer.MAX_VALUE});
    }

    static JSONObject save(Context c) throws JSONException {
        JSONObject o = new JSONObject().put("plain", 1);
        for (Map.Entry<String, ?> e : Store.prefs(c).getAll().entrySet()) {
            String k = e.getKey();
            if (TEXTS.contains(k) || SWITCHES.contains(k) || NUMBERS.containsKey(k) || k.startsWith("do.")) o.put(k, e.getValue());
            else if (LISTS.contains(k)) o.put(k, new JSONArray((Collection<?>) e.getValue()));
        }
        return o;
    }
    static boolean write(Context c, Uri to) {
        try (OutputStream s = c.getContentResolver().openOutputStream(to, "wt")) { s.write(save(c).toString(2).getBytes(StandardCharsets.UTF_8)); return true; }
        catch (IOException | JSONException | RuntimeException e) { android.util.Log.w("Plain", "backup", e); return false; }
    }

    /** Takes only what it knows, and only in the right form. False when the file isn't a Plain backup. */
    static boolean load(Context c, String text) {
        try {
            JSONObject o = new JSONObject(text);
            if (o.optInt("plain") < 1) return false;
            SharedPreferences.Editor e = Store.prefs(c).edit();
            for (Iterator<String> i = o.keys(); i.hasNext(); ) {
                String k = i.next();
                Object v = o.get(k);
                if (v instanceof String && (TEXTS.contains(k) || k.startsWith("do."))) e.putString(k, (String) v);
                else if (v instanceof Boolean && SWITCHES.contains(k)) e.putBoolean(k, (Boolean) v);
                else if (v instanceof Integer && NUMBERS.containsKey(k)) e.putInt(k, Math.max(NUMBERS.get(k)[0], Math.min(NUMBERS.get(k)[1], (Integer) v)));
                else if (v instanceof JSONArray && LISTS.contains(k)) {
                    Set<String> s = new LinkedHashSet<>();
                    for (int n = 0; n < ((JSONArray) v).length(); n++) s.add(((JSONArray) v).getString(n));
                    e.putStringSet(k, s);
                }
            }
            if (!Wall.hasPhoto(c) && "photo".equals(o.optString("wall"))) e.putString("wall", "none"); // The picture itself isn't in the file.
            e.putBoolean("welcomed", true).commit();
            Apps.forget(); Store.changed();
            return true;
        } catch (JSONException e) { return false; }
    }
    static boolean read(Context c, Uri from) {
        try (InputStream s = c.getContentResolver().openInputStream(from)) {
            ByteArrayOutputStream b = new ByteArrayOutputStream();
            byte[] part = new byte[8192];
            for (int n; (n = s.read(part)) > 0 && b.size() < 1_000_000; ) b.write(part, 0, n);
            return load(c, b.toString("UTF-8"));
        } catch (IOException | RuntimeException e) { android.util.Log.w("Plain", "restore", e); return false; }
    }
}
