package local.plain.rules;

import java.util.List;

/** A whole look in one tap: two colours, an accent, and the font and wallpaper that suit them. */
public final class Theme {
    public final String id, name, font, wall;
    public final int back, text, accent;

    private Theme(String id, String name, int back, int text, int accent, String font, String wall) {
        this.id = id; this.name = name; this.back = 0xFF000000 | back; this.text = 0xFF000000 | text; this.accent = 0xFF000000 | accent;
        this.font = font; this.wall = wall;
    }

    public static final List<Theme> ALL = List.of(
        new Theme("plain", "Plain", 0x000000, 0xFFFFFF, 0xFFFFFF, "light", "none"),
        new Theme("paper", "Paper", 0xF2EFE8, 0x1C1B19, 0x1C1B19, "serif", "none"),
        new Theme("handset", "Handset", 0xA7B88A, 0x1A2212, 0x1A2212, "pixel", "none"),
        new Theme("terminal", "Terminal", 0x0C0A05, 0xFFB43A, 0xFFB43A, "mono", "none"),
        new Theme("ink", "Ink", 0x0E1626, 0xDCE5F5, 0x8CB0F0, "light", "stars"),
        new Theme("moss", "Moss", 0x18211A, 0xDFE8D8, 0xA3C585, "regular", "ridges"),
        new Theme("clay", "Clay", 0x8A4330, 0xFFF1E6, 0xFFD2A8, "regular", "dunes"),
        new Theme("dusk", "Dusk", 0x221A33, 0xF3E7F1, 0xF0A58F, "light", "dawn"),
        new Theme("fog", "Fog", 0xD5DADD, 0x1D252A, 0x2F5D73, "condensed", "ridges"),
        new Theme("blossom", "Blossom", 0xF6DDE0, 0x431A27, 0xA8324F, "serif", "moon"));

    public static Theme of(String id) {
        for (Theme t : ALL) if (t.id.equals(id)) return t;
        return ALL.get(0);
    }
}
