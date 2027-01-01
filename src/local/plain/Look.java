package local.plain;

import android.content.Context;
import android.content.res.Configuration;
import android.graphics.Typeface;
import android.os.Build;
import java.util.*;
import local.plain.rules.*;

/** The colours, font and layout you chose, worked out once and shared by every page. */
final class Look {
    final int back, text, dim, accent, card;
    final boolean light, colourful;
    final String font, wall;
    final Typeface face;

    private static Look now;
    static Look now(Context c) { return now == null ? now = new Look(c) : now; }
    static void forget() { now = null; }

    /** font id, name, system family. Every Android phone has these; only Pixel comes with Plain. */
    static final String[][] FONTS = {{"light", "Light", "sans-serif-light"}, {"regular", "Regular", "sans-serif"}, {"condensed", "Narrow", "sans-serif-condensed"},
        {"serif", "Serif", "serif"}, {"mono", "Mono", "monospace"}, {"typewriter", "Typewriter", "serif-monospace"}, {"pixel", "Pixel", ""}, {"hand", "Handwritten", "casual"}};
    private static Typeface pixel;

    private Look(Context c) {
        String theme = Store.get(c, "theme", "plain");
        Theme t = Theme.of(theme);
        int b = t.back, x = t.text, a = t.accent;
        if (theme.equals("custom")) { b = Store.get(c, "customBack", b); x = Store.get(c, "customText", x); a = Store.get(c, "customAccent", x); }
        else if (theme.equals("phone") && Build.VERSION.SDK_INT >= 31) {
            boolean night = (c.getResources().getConfiguration().uiMode & Configuration.UI_MODE_NIGHT_MASK) == Configuration.UI_MODE_NIGHT_YES;
            b = c.getColor(night ? android.R.color.system_neutral1_900 : android.R.color.system_neutral1_50);
            x = c.getColor(night ? android.R.color.system_neutral1_50 : android.R.color.system_neutral1_900);
            a = c.getColor(night ? android.R.color.system_accent1_200 : android.R.color.system_accent1_600);
        }
        back = 0xFF000000 | b; text = 0xFF000000 | x; accent = 0xFF000000 | a;
        card = Tint.mix(back, text, 0.09);
        light = Tint.light(back);
        font = Store.get(c, "font", t.font);
        wall = Store.get(c, "wall", t.wall);
        // Wallpapers are brighter than the background in places, and small text has to stay readable there too.
        dim = Tint.dim(text, wall.equals("none") || wall.equals("photo") ? back : Tint.mix(back, accent, 0.2));
        face = face(c, font);
        colourful = Tint.colourful(back) || Tint.colourful(text) || Tint.colourful(accent) || wall.equals("photo");
    }

    static Typeface face(Context c, String font) {
        if (font.equals("pixel")) return pixel == null ? pixel = Typeface.createFromAsset(c.getAssets(), "pixel.ttf") : pixel;
        for (String[] f : FONTS) if (f[0].equals(font)) return Typeface.create(f[2], Typeface.NORMAL);
        return Typeface.create("sans-serif-light", Typeface.NORMAL);
    }
    /** The pixel font draws smaller than the others at the same size. */
    static float scale(String font) { return font.equals("pixel") ? 1.22f : font.equals("mono") || font.equals("typewriter") ? 0.92f : 1; }

    /** A theme brings its own font and wallpaper; both can be changed afterwards. */
    static void choose(Context c, String theme) {
        Theme t = Theme.of(theme);
        Store.prefs(c).edit().putString("theme", theme).putString("font", t.font).putString("wall", t.wall).apply();
        Store.changed();
    }
    /** Starts your own colours from the ones on screen. key: customBack, customText or customAccent. */
    static void custom(Context c, String key, int colour) {
        Look l = now(c);
        Store.prefs(c).edit().putInt("customBack", l.back).putInt("customText", l.text).putInt("customAccent", l.accent)
            .putString("font", l.font).putString("wall", l.wall).putString("theme", "custom").putInt(key, colour).apply();
        Store.changed();
    }

    static String describe(Context c) {
        String t = Store.get(c, "theme", "plain"), name = t.equals("custom") ? "Your colours" : t.equals("phone") ? "Match my phone" : Theme.of(t).name;
        for (String[] f : FONTS) if (f[0].equals(now(c).font)) name += ", " + f[1].toLowerCase(Locale.ROOT) + " font";
        return name;
    }
}
