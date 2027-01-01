package local.plain;

import android.content.Context;
import java.util.*;

/** Everything you can press, swipe or slide, and what it does out of the box. */
final class Triggers {
    static final class Def {
        final String id, name, normally;
        /** normally: what it does before you choose; "" means the phone's own behaviour. */
        Def(String id, String name, String normally) { this.id = id; this.name = name; this.normally = normally; }
    }
    static final List<Def> SWIPES = List.of(new Def("up", "Swipe up", "apps"), new Def("down", "Swipe down", "notifications"),
        new Def("left", "Swipe left", "camera"), new Def("right", "Swipe right", "dial"), new Def("double", "Double tap", "lock"), new Def("home", "Home button, on the home page", "none"));
    static final List<Def> VOLUME = List.of(new Def("volUp", "Volume up", ""), new Def("volUp2", "Volume up, twice", ""), new Def("volUpHold", "Volume up, held", ""),
        new Def("volDown", "Volume down", ""), new Def("volDown2", "Volume down, twice", ""), new Def("volDownHold", "Volume down, held", ""));
    static final List<Def> POWER = List.of(new Def("power2", "Power, twice", ""), new Def("powerHold", "Power, held", ""));
    static final List<Def> SOUND = List.of(new Def("silent", "To silent", ""), new Def("vibrate", "To vibrate", ""), new Def("ring", "To ring", ""));
    static final List<Def> CORNERS = List.of(new Def("lockLeft", "Left corner", "torch"), new Def("lockRight", "Right corner", "camera"));

    private static Def def(String id) {
        for (List<Def> l : List.of(SWIPES, VOLUME, POWER, SOUND, CORNERS)) for (Def d : l) if (d.id.equals(id)) return d;
        throw new IllegalArgumentException(id);
    }
    static String title(String id) { return SOUND.contains(def(id)) ? "Sound " + def(id).name.toLowerCase(Locale.ROOT) : def(id).name; }
    /** What it does now, or "" for the phone's own behaviour. */
    static String get(Context c, String id) { return Store.get(c, "do." + id, def(id).normally); }
    static void set(Context c, String id, String spec) { Store.put(c, "do." + id, spec); }
    static boolean mapped(Context c, String id) { return !get(c, id).isEmpty(); }
    static boolean any(Context c, List<Def> l) { for (Def d : l) if (mapped(c, d.id)) return true; return false; }

    static String describe(Context c, String id) {
        String spec = get(c, id);
        if (spec.isEmpty()) return VOLUME.contains(def(id)) ? "Changes the volume" : "Not set";
        String name = Actions.name(c, spec);
        return name == null ? "An app that's gone" : name;
    }
}
