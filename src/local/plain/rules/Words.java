package local.plain.rules;

/** The time the way you would say it. */
public final class Words {
    private static final String[] ONES = ("twelve one two three four five six seven eight nine ten eleven twelve thirteen fourteen fifteen sixteen seventeen eighteen nineteen").split(" ");
    private static final String[] TENS = {"", "", "twenty", "thirty", "forty", "fifty"};

    private static String number(int n) { return n < 20 ? ONES[n] : TENS[n / 10] + (n % 10 == 0 ? "" : "-" + ONES[n % 10]); }

    /** Two lines: "Ten" and "twenty-four". */
    public static String time(int hour, int minute) {
        String h = ONES[hour % 12];
        String m = minute == 0 ? "o\u2019clock" : minute < 10 ? "oh " + ONES[minute] : number(minute);
        return Character.toUpperCase(h.charAt(0)) + h.substring(1) + "\n" + m;
    }

    /** How a name is written: as it is, capital first, all small or all capitals. */
    public static String letters(String s, String style) {
        switch (style) {
            case "lower": return s.toLowerCase(java.util.Locale.getDefault());
            case "upper": return s.toUpperCase(java.util.Locale.getDefault());
            case "first":
                if (s.isEmpty()) return s;
                int first = s.offsetByCodePoints(0, 1);
                return s.substring(0, first).toUpperCase(java.util.Locale.getDefault()) + s.substring(first).toLowerCase(java.util.Locale.getDefault());
            default: return s;
        }
    }
}
