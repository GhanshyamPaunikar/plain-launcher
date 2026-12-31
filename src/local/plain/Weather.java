package local.plain;

import android.content.Context;
import android.database.Cursor;
import android.net.Uri;
import java.time.*;
import java.time.format.DateTimeFormatter;

/** The weather OnePlus's own Weather app last fetched. Plain itself has no internet or location access. */
final class Weather {
    static String now(Context c) {
        try (Cursor q = c.getContentResolver().query(Uri.parse("content://com.oneplus.weather.ContentProvider/data"), null, null, null, null)) {
            if (q == null || !q.moveToFirst()) return "";
            // An old reading is worse than none.
            LocalDateTime at = LocalDateTime.parse(get(q, "time"), DateTimeFormatter.ofPattern("yyyyMMddHHmm"));
            if (Duration.between(at, LocalDateTime.now()).abs().toHours() >= 6) return "";
            double t = Double.parseDouble(get(q, "temp"));
            if (get(q, "temp_unit").contains("F")) t = (t - 32) / 1.8;
            return Math.round(t) + "\u00b0  " + get(q, "info");
        } catch (RuntimeException e) { android.util.Log.w("Plain", "weather", e); return ""; }
    }
    private static String get(Cursor q, String column) { return String.valueOf(q.getString(q.getColumnIndexOrThrow(column))); }
}
