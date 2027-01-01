package local.plain.rules;

import java.util.Locale;

/** Colour sums, on plain 0xAARRGGBB numbers. */
public final class Tint {
    /** t of the way from a to b. Always solid. */
    public static int mix(int a, int b, double t) {
        int out = 0xFF;
        for (int s = 16; s >= 0; s -= 8) out = out << 8 | (int) Math.round((a >> s & 255) * (1 - t) + (b >> s & 255) * t);
        return out;
    }
    public static int alpha(int c, double a) { return (int) Math.round(a * 255) << 24 | c & 0xFFFFFF; }

    private static double channel(int v) { double s = v / 255.0; return s <= 0.03928 ? s / 12.92 : Math.pow((s + 0.055) / 1.055, 2.4); }
    private static double brightness(int c) { return 0.2126 * channel(c >> 16 & 255) + 0.7152 * channel(c >> 8 & 255) + 0.0722 * channel(c & 255); }
    /** From 1 (the same) to 21 (black on white). 4.5 is the least that is comfortable to read. */
    public static double contrast(int a, int b) {
        double x = brightness(a), y = brightness(b);
        return (Math.max(x, y) + 0.05) / (Math.min(x, y) + 0.05);
    }
    public static boolean light(int back) { return brightness(back) > 0.18; }

    /** The quieter text colour: as faded as it can be while staying easy to read. */
    public static int dim(int text, int back) {
        double t = 0.42;
        while (t > 0 && contrast(mix(text, back, t), back) < 4.5) t -= 0.04;
        return mix(text, back, Math.max(0, t));
    }

    public static boolean colourful(int c) {
        int r = c >> 16 & 255, g = c >> 8 & 255, b = c & 255;
        return Math.max(r, Math.max(g, b)) - Math.min(r, Math.min(g, b)) > 16;
    }

    public static String hex(int c) { return String.format(Locale.ROOT, "#%06X", c & 0xFFFFFF); }
    /** Reads #1A2B3C, 1a2b3c or #abc. Null when it isn't a colour. */
    public static Integer parse(String s) {
        s = s == null ? "" : s.trim().replaceFirst("^#", "");
        if (s.matches("[0-9a-fA-F]{3}")) s = s.replaceAll("(.)", "$1$1");
        return s.matches("[0-9a-fA-F]{6}") ? (Integer) (0xFF000000 | Integer.parseInt(s, 16)) : null;
    }
}
