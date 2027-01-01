package local.plain;

import android.app.Activity;
import android.app.admin.DevicePolicyManager;
import android.app.role.RoleManager;
import android.content.*;
import android.content.pm.*;
import android.database.Cursor;
import android.net.Uri;
import android.os.*;
import android.provider.*;
import android.view.*;
import android.widget.*;
import java.util.*;
import java.util.function.*;
import local.plain.rules.*;

/** Every settings page. Which one is decided by the "page" it was opened with. */
public class SettingsActivity extends Activity {
    private static final int HOME = 1, ADMIN = 2, PHOTO = 3, SAVE = 4, LOAD = 5, CHOSE = 6, CONTACT = 7, STEPS = 8;
    private String page;
    private LinearLayout body;
    private ScrollView scroll;
    private HomeView.Preview preview;
    private Drawer drawer;

    static void open(Context c, String page) { c.startActivity(new Intent(c, SettingsActivity.class).putExtra("page", page).addFlags(c instanceof Activity ? 0 : Intent.FLAG_ACTIVITY_NEW_TASK)); }

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        Migrate.run(this);
        page = getIntent().getStringExtra("page");
        if (page == null) page = "main"; // Opened from its icon.
        if (page.equals("main") && !Store.get(this, "welcomed", false)) { startActivity(new Intent(this, WelcomeActivity.class)); finish(); }
    }
    @Override protected void onResume() { super.onResume(); Grey.home(this); build(); }

    private void build() {
        int y = scroll == null ? 0 : scroll.getScrollY();
        body = Ui.column(this);
        body.setClipChildren(false);
        drawer = null; preview = null;
        LinearLayout root = Ui.column(this);
        switch (page.split(":")[0]) {
            case "look": title("Look"); look(); break;
            case "home": title("Home page"); home(); break;
            case "drawer": title("All apps"); drawerPage(); break;
            case "buttons": title("Buttons and swipes"); buttons(); break;
            case "do": title(what().startsWith("+") ? "Add to the home page" : Triggers.title(what())); choose(); break;
            case "app": title("Which app?"); drawer = new Drawer(this, true, null, this::choseApp, null); break;
            case "pick": title(pickTitle()); drawer = new Drawer(this, true, this::picked, this::pick, null); break;
            case "grey": title("Black and white"); grey(); break;
            case "limits": title("Daily limits"); limits(); break;
            case "strict": title("Strict mode"); strict(); break;
            case "lock": title("Lock screen"); lock(); break;
            case "calm": title("Timer and breathing"); calm(); break;
            case "backup": title("Backup"); backup(); break;
            case "setup": title("Permissions"); setup(); break;
            case "about": title("About Plain"); about(); break;
            default: title("Plain"); main();
        }
        int side = Ui.side(this);
        if (drawer != null) {
            root.addView(body, Ui.wide());
            root.addView(drawer, new LinearLayout.LayoutParams(-1, 0, 1));
            drawer.open(false);
            Ui.page(this, root, new android.graphics.drawable.ColorDrawable(Ui.look(this).back), (top, bottom) -> { root.setPadding(side, top, 0, 0); drawer.bottom(bottom); });
            return;
        }
        scroll = new ScrollView(this);
        scroll.setVerticalScrollBarEnabled(false); scroll.setClipToPadding(false); scroll.setClipChildren(false);
        scroll.addView(body);
        root.addView(scroll, new LinearLayout.LayoutParams(-1, -1));
        Ui.page(this, root, new android.graphics.drawable.ColorDrawable(Ui.look(this).back), (top, bottom) -> scroll.setPadding(side, top, side, bottom + Ui.dp(this, 40)));
        int keep = y;
        scroll.post(() -> scroll.scrollTo(0, keep));
    }
    private String what() { return page.substring(page.indexOf(':') + 1); }

    // Pieces

    private void title(String s) {
        TextView back = Ui.button(this, "Back", 16, Ui.look(this).dim, this::finish);
        body.addView(back, new LinearLayout.LayoutParams(-2, -2));
        TextView t = Ui.text(this, s, 38, Ui.look(this).text);
        t.setPadding(0, Ui.dp(this, 8), 0, Ui.dp(this, 20));
        t.setAccessibilityHeading(true);
        body.addView(t, Ui.wide());
    }
    private void head(String s) {
        TextView t = Ui.text(this, s, 15, Ui.look(this).accent);
        t.setPadding(0, Ui.dp(this, 34), 0, Ui.dp(this, 8));
        t.setAccessibilityHeading(true);
        body.addView(t, Ui.wide());
    }
    private void note(String s) { TextView t = Ui.note(this, s); t.setPadding(0, Ui.dp(this, 4), 0, Ui.dp(this, 10)); body.addView(t, Ui.wide()); }

    private LinearLayout words(String name, String more) {
        LinearLayout l = Ui.column(this);
        l.addView(Ui.text(this, name, 19, Ui.look(this).text));
        if (more != null && !more.isEmpty()) { TextView m = Ui.text(this, more, 15, Ui.look(this).dim); m.setPadding(0, Ui.dp(this, 6), 0, 0); m.setLineSpacing(Ui.dp(this, 3), 1); l.addView(m); }
        return l;
    }
    private LinearLayout row(String name, String more, Runnable r) {
        LinearLayout l = Ui.line(this);
        l.setMinimumHeight(Ui.dp(this, 56));
        l.setPadding(0, Ui.dp(this, 10), 0, Ui.dp(this, 10));
        l.addView(words(name, more), Ui.rest());
        if (r != null) { l.setOnClickListener(v -> r.run()); Ui.ripple(l); }
        body.addView(l, Ui.wide());
        return l;
    }
    /** change returns false to refuse. */
    private void toggle(String name, String more, boolean on, Predicate<Boolean> change) {
        Ui.Toggle t = new Ui.Toggle(this, null, true);
        t.set(on);
        LinearLayout l = row(name, more, () -> { if (change.test(!t.on)) { t.set(!t.on); again(); } });
        l.addView(t, new LinearLayout.LayoutParams(Ui.dp(this, 54), Ui.dp(this, 36)));
        Ui.asSwitch(l, name + (more == null ? "" : ". " + more), () -> t.on);
    }
    private void toggle(String name, String more, String key, boolean or) { toggle(name, more, Store.get(this, key, or), on -> { Store.put(this, key, on); return true; }); }

    /** A few words in a row; the chosen one is outlined. */
    private void chips(String name, String[][] options, String now, Consumer<String> chose) {
        if (name != null) { TextView t = Ui.text(this, name, 19, Ui.look(this).text); t.setPadding(0, Ui.dp(this, 14), 0, Ui.dp(this, 2)); body.addView(t); }
        LinearLayout l = new LinearLayout(this);
        for (String[] o : options) {
            boolean on = o[0].equals(now);
            TextView t = Ui.button(this, o[1], 16, on ? Ui.look(this).text : Ui.look(this).dim, () -> { chose.accept(o[0]); build(); });
            if (o.length > 2) t.setTypeface(Look.face(this, o[0]));
            t.setMinHeight(Ui.dp(this, 40));
            t.setPadding(Ui.dp(this, 16), 0, Ui.dp(this, 16), 0);
            t.setSelected(on);
            if (on) t.setBackground(Ui.box(this, 0, Ui.look(this).text, 20));
            LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(-2, Ui.dp(this, 40)); p.topMargin = p.bottomMargin = Ui.dp(this, 6);
            l.addView(t, p);
        }
        sideways(l, 16);
    }
    /** Lets a row run off the edges of the page. */
    private void sideways(LinearLayout l, int inset) {
        HorizontalScrollView s = new HorizontalScrollView(this);
        s.setHorizontalScrollBarEnabled(false); s.setClipToPadding(false);
        int side = Ui.side(this);
        s.setPadding(side - Ui.dp(this, inset), 0, side, 0);
        s.addView(l);
        LinearLayout.LayoutParams p = Ui.wide(); p.leftMargin = p.rightMargin = -side;
        body.addView(s, p);
        for (int i = 0; i < l.getChildCount(); i++) if (l.getChildAt(i).isSelected()) { View on = l.getChildAt(i); s.post(() -> s.scrollTo(Math.max(0, on.getRight() + side - s.getWidth() + Ui.dp(this, 40)), 0)); }
    }

    private void slide(String name, int least, int most, int step, int now, IntFunction<String> say, IntConsumer moved, IntConsumer done) {
        LinearLayout l = Ui.line(this);
        l.setPadding(0, Ui.dp(this, 14), 0, 0);
        TextView v = Ui.text(this, say.apply(now), 15, Ui.look(this).dim);
        l.addView(Ui.text(this, name, 19, Ui.look(this).text), Ui.rest()); l.addView(v);
        body.addView(l, Ui.wide());
        body.addView(new Ui.Slide(this, name, least, most, step, now, say, n -> { v.setText(say.apply(n)); moved.accept(n); }, done), Ui.wide());
    }
    private void slide(String name, int least, int most, int step, String key, int or, IntFunction<String> say) {
        slide(name, least, most, step, Store.get(this, key, or), say, n -> { Store.put(this, key, n); again(); }, n -> { });
    }
    private void again() { if (preview != null) preview.refresh(); }
    private void preview() {
        preview = new HomeView.Preview(this);
        LinearLayout l = Ui.column(this);
        l.setGravity(Gravity.CENTER_HORIZONTAL); l.setPadding(0, 0, 0, Ui.dp(this, 8));
        l.addView(preview);
        body.addView(l, Ui.wide());
    }
    private boolean strictSays(String what) {
        if (!Store.locked(this)) return false;
        Actions.say(this, "Strict mode is on, so " + what);
        return true;
    }

    // Pages

    private static String count(int n, String one) { return n == 0 ? "None" : n + " " + one + (n == 1 ? "" : "s"); }

    private void main() {
        int undone = (HomeActivity.isHome(this) ? 0 : 1) + (Store.guarding(this) ? 0 : 1);
        if (undone > 0) row("Finish setting up", HomeActivity.isHome(this) ? "Buttons, limits and colour need Accessibility" : "Plain isn't your home app yet", () -> open(this, "setup"));
        row("Look", Look.describe(this), () -> open(this, "look"));
        row("Home page", count(Store.items(this, "homeItems").size(), "line"), () -> open(this, "home"));
        row("All apps", Store.set(this, "hidden").isEmpty() ? "List, search, hidden apps" : Store.set(this, "hidden").size() + " hidden", () -> open(this, "drawer"));
        row("Buttons and swipes", "Volume, power, sound switch, gestures", () -> open(this, "buttons"));
        row("Daily limits", limitNames(), () -> open(this, "limits"));
        row("Black and white", Grey.on(this) ? "On" : "Off", () -> open(this, "grey"));
        row("Strict mode", strictNow(), () -> open(this, "strict"));
        row("Lock screen", Store.get(this, "lock", false) ? "Plain's" : "Your phone's", () -> open(this, "lock"));
        row("Timer and breathing", TimerActivity.minutes(this) + " min timer, " + Store.get(this, "calmMinutes", 5) + " min breathing", () -> open(this, "calm"));
        row("Backup", "Save your setup, or move it to another phone", () -> open(this, "backup"));
        row("Permissions", undone == 0 ? "All set" : undone + " to do", () -> open(this, "setup"));
        row("About Plain", null, () -> open(this, "about"));
    }
    private String limitNames() {
        Map<String, Integer> l = Store.limits(this);
        if (l.isEmpty()) return "No app has one";
        if (l.size() > 2) return l.size() + " apps";
        List<String> s = new ArrayList<>();
        for (Map.Entry<String, Integer> e : l.entrySet()) s.add(Apps.label(this, e.getKey()) + " " + e.getValue() + " min");
        return String.join(", ", s);
    }

    private View card(View inside, String name, boolean on, Runnable r) {
        LinearLayout l = Ui.column(this);
        l.setGravity(Gravity.CENTER_HORIZONTAL);
        FrameLayout f = new FrameLayout(this);
        int ring = Ui.dp(this, 5);
        f.setPadding(ring, ring, ring, ring);
        if (on) f.setBackground(Ui.box(this, 0, Ui.look(this).text, 19));
        inside.setClipToOutline(true);
        inside.setOutlineProvider(new ViewOutlineProvider() { @Override public void getOutline(View v, android.graphics.Outline o) { o.setRoundRect(0, 0, v.getWidth(), v.getHeight(), Ui.dp(SettingsActivity.this, 14)); } });
        inside.setForeground(Ui.box(this, 0, Tint.mix(Ui.look(this).back, Ui.look(this).text, 0.18), 14));
        f.addView(inside, new FrameLayout.LayoutParams(Ui.dp(this, 76), Ui.dp(this, 108)));
        l.addView(f);
        TextView t = Ui.text(this, name, 14, on ? Ui.look(this).text : Ui.look(this).dim);
        t.setGravity(Gravity.CENTER); t.setPadding(0, Ui.dp(this, 6), 0, Ui.dp(this, 6));
        l.addView(t);
        l.setSelected(on);
        l.setContentDescription(name + (on ? ", chosen" : ""));
        l.setOnClickListener(v -> r.run());
        l.setPadding(0, 0, Ui.dp(this, 6), 0);
        return l;
    }
    private View swatch(int back, int text, String font) {
        TextView t = new TextView(this);
        t.setText("Aa"); t.setTextSize(30 * Look.scale(font)); t.setTypeface(Look.face(this, font)); t.setTextColor(text); t.setGravity(Gravity.CENTER); t.setBackgroundColor(back);
        return t;
    }

    private void look() {
        preview();
        String now = Store.get(this, "theme", "plain");
        head("Themes");
        LinearLayout l = new LinearLayout(this);
        for (Theme t : Theme.ALL) l.addView(card(swatch(t.back, t.text, t.font), t.name, t.id.equals(now), () -> { Look.choose(this, t.id); restyle(); }));
        if (Build.VERSION.SDK_INT >= 31) l.addView(card(swatch(getColor(android.R.color.system_neutral1_900), getColor(android.R.color.system_accent1_200), "regular"), "My phone", now.equals("phone"), () -> { Look.choose(this, "phone"); restyle(); }));
        sideways(l, 5);

        head("Your own colours");
        colour("Background", "customBack", Ui.look(this).back);
        colour("Words", "customText", Ui.look(this).text);
        colour("Accent", "customAccent", Ui.look(this).accent);

        head("Font");
        String[][] fonts = new String[Look.FONTS.length][];
        for (int i = 0; i < fonts.length; i++) fonts[i] = Look.FONTS[i];
        chips(null, fonts, Ui.look(this).font, f -> { Store.put(this, "font", f); restyle(); });

        head("Wallpaper");
        LinearLayout w = new LinearLayout(this);
        String wall = Ui.look(this).wall;
        for (String[] a : Wall.ALL) { View v = new View(this); v.setBackground(new Wall(this, a[0], Ui.look(this))); w.addView(card(v, a[1], a[0].equals(wall), () -> { Store.put(this, "wall", a[0]); build(); })); }
        View own;
        if (Wall.hasPhoto(this)) { own = new View(this); own.setBackground(new Wall(this, "photo", Ui.look(this))); } else own = swatch(Ui.look(this).card, Ui.look(this).text, "regular");
        if (own instanceof TextView) ((TextView) own).setText("+");
        w.addView(card(own, "Your photo", wall.equals("photo"), () -> {
            if (wall.equals("photo") || !Wall.hasPhoto(this)) startActivityForResult(new Intent(Intent.ACTION_GET_CONTENT).setType("image/*").addCategory(Intent.CATEGORY_OPENABLE), PHOTO);
            else { Store.put(this, "wall", "photo"); build(); }
        }));
        sideways(w, 5);
        if (wall.equals("photo")) { slide("Fade the photo", 0, 90, 5, "wallDim", 45, n -> n + "%"); note("Tap the photo again to choose a different one."); }
        row("Use as the phone's wallpaper too", "So your lock screen matches", () -> Actions.say(this, Wall.setAsPhones(this) ? "Wallpaper set" : "Couldn't set the wallpaper"));
        if (Grey.on(this) && Ui.look(this).colourful) note("Black and white is on. Plain's own pages stay in colour so you can see your theme.");
    }
    private void restyle() { Grey.home(this); build(); }

    private void colour(String name, String key, int now) {
        LinearLayout l = row(name, Tint.hex(now), () -> askColour(name, key, now));
        View dot = new View(this);
        dot.setBackground(Ui.box(this, now, Tint.mix(Ui.look(this).back, Ui.look(this).text, 0.4), 15));
        l.addView(dot, new LinearLayout.LayoutParams(Ui.dp(this, 30), Ui.dp(this, 30)));
    }
    private void askColour(String name, String key, int now) {
        float[] hsv = new float[3];
        android.graphics.Color.colorToHSV(now, hsv);
        Look l = Ui.look(this);
        TextView sample = Ui.text(this, "", 24, l.text);
        sample.setGravity(Gravity.CENTER); sample.setMinHeight(Ui.dp(this, 84));
        IntSupplier chosen = () -> android.graphics.Color.HSVToColor(hsv);
        Runnable show = () -> {
            int c = chosen.getAsInt(), b = key.equals("customBack") ? c : l.back, t = key.equals("customBack") ? l.text : c;
            sample.setText(Tint.contrast(b, t) < 4.5 ? "Hard to read" : Tint.hex(c));
            sample.setTextColor(t); sample.setBackground(Ui.box(this, b, Tint.mix(l.back, l.text, 0.3), 16));
        };
        show.run();
        Sheet s = new Sheet(this, name).add(sample);
        String[] names = {"Colour", "Strength", "Brightness"};
        for (int i = 0; i < 3; i++) {
            int n = i, most = i == 0 ? 359 : 100;
            TextView t = Ui.text(this, names[i], 15, l.dim); t.setPadding(0, Ui.dp(this, 14), 0, 0);
            s.add(t).add(new Ui.Slide(this, names[i], 0, most, 1, Math.round(i == 0 ? hsv[0] : hsv[i] * 100), v -> "" + v, v -> { hsv[n] = n == 0 ? v : v / 100f; show.run(); }, v -> { }));
        }
        s.option("Type a code instead", () -> Sheet.ask(this, name, "#1A2B3C", Tint.hex(chosen.getAsInt()), v -> {
            Integer c = Tint.parse(v);
            if (c == null) Actions.say(this, "That isn't a colour code"); else { Look.custom(this, key, c); restyle(); }
        }));
        s.buttons("Cancel", null, "Use it", () -> { Look.custom(this, key, chosen.getAsInt()); restyle(); }).show();
    }

    private void home() {
        preview();
        list("On the page", "homeItems");
        list("Bottom row", "dockItems");
        head("Layout");
        chips("Side", new String[][]{{"left", "Left"}, {"center", "Centre"}, {"right", "Right"}}, Store.get(this, "align", "left"), v -> Store.put(this, "align", v));
        chips("Height", new String[][]{{"top", "Top"}, {"middle", "Middle"}, {"bottom", "Bottom"}}, Store.get(this, "place", "middle"), v -> Store.put(this, "place", v));
        slide("Size of words", 16, 40, 1, "size", 26, n -> "" + n);
        chips("Spacing", new String[][]{{"0", "Close"}, {"1", "Normal"}, {"2", "Airy"}}, "" + Store.get(this, "gap", 1), v -> Store.put(this, "gap", Integer.parseInt(v)));
        chips("Letters", CASES, Store.get(this, "homeCase", ""), v -> Store.put(this, "homeCase", v));
        head("Clock");
        chips("Style", new String[][]{{"numbers", "10:24"}, {"stacked", "Stacked"}, {"words", "In words"}}, Store.get(this, "clockStyle", "numbers"), v -> Store.put(this, "clockStyle", v));
        chips("Size", new String[][]{{"0", "Small"}, {"1", "Medium"}, {"2", "Large"}}, "" + Store.get(this, "clockSize", 1), v -> Store.put(this, "clockSize", Integer.parseInt(v)));
        head("Show");
        toggle("Clock", null, "showClock", true);
        toggle("Date", null, "showDate", true);
        toggle("Battery", null, "showBattery", true);
        toggle("Steps today", "Counted by the phone itself", Store.get(this, "showSteps", false), on -> { Store.put(this, "showSteps", on); if (on) askSteps(); return true; });
        if (Weather.available(this)) toggle("Weather", "From the OnePlus Weather app", "showWeather", true);
        toggle("Next alarm", null, "showAlarm", true);
        toggle("Timer", null, "showTimer", true);
        toggle("Status bar", "The phone's own clock and icons at the very top", "statusBar", true);
        toggle("Always wake to the home page", "Needs Plain on in Accessibility", "wakeHome", false);
    }
    private static final String[][] CASES = {{"", "As written"}, {"first", "Capital first"}, {"lower", "all small"}, {"upper", "ALL CAPITALS"}};

    private void list(String name, String key) {
        head(name);
        List<Store.Item> l = Store.items(this, key);
        if (l.isEmpty()) note(key.equals("homeItems") ? "Nothing yet." : "Empty. A good place for a few things you need now and then.");
        body.addView(new Order(this, l, i -> itemMenu(i, key), n -> { Store.items(this, key, n); again(); }), Ui.wide());
        row("Choose apps", null, () -> open(this, "pick:" + key));
        row("Add something else", "Torch, someone to call, a chat, a playlist", () -> open(this, "do:+" + key));
    }
    private void itemMenu(Store.Item i, String key) {
        String name = Actions.name(this, i.spec), shown = name == null ? "Not installed" : i.label.isEmpty() ? name : i.label;
        List<Store.Item> l = Store.items(this, key);
        int at = Store.indexOf(l, i.spec);
        Sheet s = new Sheet(this, shown);
        if (name != null) s.option("Rename", () -> Sheet.ask(this, "Rename", name, shown, v -> { l.set(at, new Store.Item(i.spec, v.equals(name) ? "" : v)); Store.items(this, key, l); build(); }));
        s.option("Remove", () -> { l.remove(at); Store.items(this, key, l); build(); }).show();
    }

    private void drawerPage() {
        chips("Letters", CASES, Store.get(this, "drawerCase", ""), v -> Store.put(this, "drawerCase", v));
        toggle("A to Z strip", "Slide down it to jump to a letter", "drawerLetters", true);
        toggle("Keyboard straight away", "Start typing as soon as the list opens", "drawerKeys", false);
        toggle("Open the only match", "No need to tap once one app is left", "drawerJump", false);
        row("Hidden apps", Store.set(this, "hidden").isEmpty() ? "None. They stay findable by searching." : Store.set(this, "hidden").size() + " hidden. Search to find them.", () -> open(this, "pick:hidden"));
    }

    // Buttons

    private void triggers(List<Triggers.Def> l) { for (Triggers.Def d : l) row(d.name, Triggers.describe(this, d.id), () -> open(this, "do:" + d.id)); }

    private void buttons() {
        if (!Store.guarding(this)) row("Turn on Plain in Accessibility", "Volume, power and the sound switch need it. Swipes don't.", () -> askGuard(this));
        head("Volume buttons");
        note("While the screen is on. Calls, alarms and the camera keep the normal buttons.");
        triggers(Triggers.VOLUME);
        if (Triggers.mapped(this, "volUp2") || Triggers.mapped(this, "volDown2")) note("With a double press set, a single press waits a moment to see if another is coming.");
        head("Power button");
        note("Android doesn't let any app change a single press.");
        triggers(Triggers.POWER);
        if (Triggers.mapped(this, "power2")) note("If your phone opens the camera on a double press, switch that off in its own settings first.");
        if (Triggers.mapped(this, "powerHold") && !getSystemService(RoleManager.class).isRoleHeld(RoleManager.ROLE_ASSISTANT))
            row("Make Plain the assistant app", "Holding the power button opens the assistant, so this hands it to Plain", () -> Actions.start(this, new Intent(Settings.ACTION_VOICE_INPUT_SETTINGS)));
        head(Build.MANUFACTURER.equalsIgnoreCase("OnePlus") ? "Alert slider" : "Sound switch");
        note("Runs when the phone changes to ring, vibrate or silent, from a slider or from the volume panel." + (Build.MANUFACTURER.equalsIgnoreCase("OnePlus") ? " On the slider, silent is at the top and ring at the bottom." : ""));
        triggers(Triggers.SOUND);
        head("On the home page");
        triggers(Triggers.SWIPES);
        note("Holding an empty part of the home page always opens these settings.");
        head("On Plain's lock screen");
        triggers(Triggers.CORNERS);
    }

    /** What a button does, or something new for the home page ("+homeItems"). */
    private void choose() {
        String id = what();
        boolean add = id.startsWith("+");
        String now = add ? "" : Triggers.get(this, id);
        if (!add) {
            boolean phones = Triggers.VOLUME.stream().anyMatch(d -> d.id.equals(id));
            if (phones) option("Change the volume", null, "", now);
            option(phones ? "Nothing at all" : "Nothing", null, phones || Triggers.SWIPES.stream().anyMatch(d -> d.id.equals(id)) || Triggers.CORNERS.stream().anyMatch(d -> d.id.equals(id)) ? "none" : "", now);
        }
        head("Open");
        boolean app = now.startsWith("app:") || now.startsWith("shortcut:");
        mark(row("An app", app ? Triggers.describe(this, id) : "Or a shortcut inside one", () -> startActivityForResult(new Intent(this, SettingsActivity.class).putExtra("page", "app:" + id), CHOSE)), app);
        mark(row("Someone to call", now.startsWith("call:") ? Triggers.describe(this, id) : "Opens the dialler with their number ready", () -> {
            try { startActivityForResult(new Intent(Intent.ACTION_PICK, ContactsContract.CommonDataKinds.Phone.CONTENT_URI), CONTACT); }
            catch (ActivityNotFoundException e) { Actions.say(this, "No contacts app on this phone"); }
        }), now.startsWith("call:"));
        String group = "";
        for (Actions.Def d : Actions.all(this)) {
            if (!d.group.equals(group)) head(group = d.group);
            option(d.name, d.id.equals("colour") ? "Until the screen goes off" : d.id.equals("torch") ? "Press again to switch it off" : null, d.id, now);
        }
    }
    private void option(String name, String more, String spec, String now) { mark(row(name, more, () -> chose(spec)), spec.equals(now) && !what().startsWith("+")); }
    private void mark(LinearLayout row, boolean on) {
        row.setSelected(on);
        if (!on) return;
        TextView t = Ui.text(this, "\u2713", 20, Ui.look(this).accent);
        row.addView(t);
    }
    private void chose(String spec) {
        String id = what();
        if (id.startsWith("+")) {
            List<Store.Item> l = Store.items(this, id.substring(1));
            if (Store.indexOf(l, spec) < 0) { l.add(new Store.Item(spec, "")); Store.items(this, id.substring(1), l); }
        } else Triggers.set(this, id, spec);
        if (Actions.needsService(spec) && !Store.guarding(this)) Actions.say(this, "This needs Plain on in Accessibility");
        if (spec.equals("dnd") && !getSystemService(android.app.NotificationManager.class).isNotificationPolicyAccessGranted()) Actions.start(this, new Intent(Settings.ACTION_NOTIFICATION_POLICY_ACCESS_SETTINGS));
        setResult(RESULT_OK);
        finish();
    }
    private void choseApp(Apps.App a) {
        List<ShortcutInfo> shortcuts = Actions.shortcuts(this, a);
        if (shortcuts.isEmpty()) { chose(a.spec()); return; }
        long user = getSystemService(UserManager.class).getSerialNumberForUser(a.user);
        Sheet s = new Sheet(this, a.label).option("Open it", () -> chose(a.spec()));
        for (ShortcutInfo i : shortcuts) { String label = String.valueOf(i.getShortLabel()); s.option("\u2192  " + label, () -> chose(Actions.shortcut(i, label, user))); }
        s.show();
    }

    // Choosing several apps

    private String pickTitle() {
        switch (what()) { case "homeItems": return "Home page apps"; case "dockItems": return "Bottom row apps"; case "colourApps": return "Apps in colour"; case "hidden": return "Hidden apps"; default: return "Limit which app?"; }
    }
    private boolean picked(Apps.App a) {
        switch (what()) {
            case "homeItems": case "dockItems": return itemOf(a) != null;
            case "colourApps": return Grey.wants(this, a.pkg());
            case "hidden": return Store.set(this, "hidden").contains(a.key);
            default: return Store.limits(this).containsKey(a.pkg());
        }
    }
    /** The line for this app, including ones saved by package name in older versions. */
    private Store.Item itemOf(Apps.App a) {
        for (Store.Item i : Store.items(this, what())) if (i.spec.equals(a.spec()) || i.spec.startsWith("app:") && !i.spec.contains("/") && Apps.find(this, i.spec.substring(4)) == a) return i;
        return null;
    }
    private void pick(Apps.App a) {
        switch (what()) {
            case "homeItems": case "dockItems": Store.Item i = itemOf(a); Store.toggleItem(this, what(), i == null ? a.spec() : i.spec); break;
            case "colourApps": if (!Grey.wants(this, a.pkg()) && strictSays("no more colour apps")) return; Store.toggleIn(this, "colourApps", a.pkg()); break;
            case "hidden": Store.toggleIn(this, "hidden", a.key); break;
            default: askLimit(this, a.pkg(), this::finish); return;
        }
        drawer.refresh();
    }

    // Limits and Strict mode

    static void askLimit(Activity c, String pkg, Runnable then) {
        Integer now = Store.limits(c).get(pkg);
        int[] chosen = {now == null ? 15 : now};
        TextView t = Ui.text(c, chosen[0] + " minutes a day", 22, Ui.look(c).text);
        String site = Sites.of(pkg);
        Sheet s = new Sheet(c, Apps.label(c, pkg)).say(site.isEmpty() ? "When the time is up, the app closes until tomorrow." : "When the time is up, the app closes until tomorrow. " + site + " in a browser counts too.")
            .add(t).add(new Ui.Slide(c, "Minutes a day", 5, 180, 5, chosen[0], v -> v + " minutes", v -> { chosen[0] = v; t.setText(v + " minutes a day"); }, v -> { }));
        s.buttons(now == null ? "Cancel" : "No limit", now == null ? null : () -> {
            if (Store.locked(c)) { Actions.say(c, "Strict mode is on, so limits can only get shorter"); return; }
            Store.limit(c, pkg, 0); then.run();
        }, "Set", () -> {
            if (now != null && chosen[0] > now && Store.locked(c)) { Actions.say(c, "Strict mode is on, so limits can only get shorter"); return; }
            Store.limit(c, pkg, chosen[0]); then.run();
            if (!Store.guarding(c)) askGuard(c);
        }).show();
    }

    private void limits() {
        note("Pick how long an app gets each day. When the time is up it closes, and it stays closed until tomorrow.");
        for (Map.Entry<String, Integer> e : Store.limits(this).entrySet()) {
            int left = Limit.minutes(Store.left(this, e.getKey()));
            row(Apps.label(this, e.getKey()), e.getValue() + " min a day, " + (left == 0 ? "done for today" : left + " left today"), () -> askLimit(this, e.getKey(), this::build));
        }
        row("Limit an app", null, () -> open(this, "pick:limits"));
        head("Earn more by walking");
        boolean on = Store.walking(this);
        toggle("Walk for extra time", "Reach your steps and every limit gets longer for the day", on, v -> {
            if (v && strictSays("rewards can't be added")) return false;
            Store.put(this, "walk", v); if (v) askSteps(); body.post(this::build); return true;
        });
        if (!on) return;
        int goal = Store.goal(this), bonus = Store.bonus(this);
        slide("Steps", 500, 20000, 500, goal, n -> String.format(Locale.getDefault(), "%,d", n), n -> { }, n -> { if (n >= goal || !strictSays("the goal can only go up")) Store.put(this, "goal", n); build(); });
        slide("Extra time", 5, 60, 5, bonus, n -> n + " min", n -> { }, n -> { if (n <= bonus || !strictSays("the reward can only go down")) Store.put(this, "bonus", n); build(); });
        note(String.format(Locale.getDefault(), "%,d steps so far today.", Store.steps(this).on(Store.today())));
    }
    private void askSteps() { if (checkSelfPermission("android.permission.ACTIVITY_RECOGNITION") != PackageManager.PERMISSION_GRANTED) requestPermissions(new String[]{"android.permission.ACTIVITY_RECOGNITION"}, STEPS); }
    @Override public void onRequestPermissionsResult(int code, String[] p, int[] r) {
        if (r.length > 0 && r[0] != PackageManager.PERMISSION_GRANTED) Actions.say(this, "Without that permission Plain can't count steps");
        Store.changed(); // The step counter can start now.
    }

    private String when(long at) { return android.text.format.DateFormat.format(android.text.format.DateFormat.is24HourFormat(this) ? "EEE HH:mm" : "EEE h:mm a", at).toString(); }
    private long asked() { return Store.prefs(this).getLong("strictAsked", 0); }
    private String strictNow() {
        switch (Store.strict(this)) {
            case ON: return "On";
            case WAITING: return "On until " + when(asked() + Strict.WAIT);
            default: return Strict.ENABLED && Store.get(this, "strict", false) ? "Off until " + when(asked() + Strict.WAIT + Strict.WINDOW) : "Off";
        }
    }
    private void strict() {
        note("For when you know you'll talk yourself out of it. While it's on, limits can only get shorter, and Plain can't be switched off or uninstalled.");
        note("The way out is slow on purpose: you ask, wait 24 hours, and then have 30 minutes to change things before it comes back.");
        row("Now", strictNow(), null);
        body.addView(Ui.gap(this, 12));
        boolean chosen = Store.get(this, "strict", false);
        if (!Strict.ENABLED) { note("This version of Plain was built without it."); return; }
        switch (Store.strict(this)) {
            case ON: body.addView(Ui.solid(this, "Start the 24 hours", () -> { Store.askStrictOff(this, true); build(); }), Ui.wide()); break;
            case WAITING: body.addView(Ui.solid(this, "Keep it on instead", () -> { Store.askStrictOff(this, false); build(); }), Ui.wide()); break;
            default:
                if (chosen) {
                    body.addView(Ui.solid(this, "Turn it back on now", () -> { Store.strictOn(this); Store.changed(); build(); }), Ui.wide());
                    row("Turn it off for good", "And let Plain be uninstalled", () -> { Store.put(this, "strict", false); Admin.letGo(this); build(); });
                    return;
                }
                if (!Store.guarding(this)) { note("Turn on Plain in Accessibility first."); body.addView(Ui.gap(this, 8)); body.addView(Ui.solid(this, "Turn on Accessibility", () -> askGuard(this)), Ui.wide()); return; }
                body.addView(Ui.solid(this, "Turn on Strict mode", () -> new Sheet(this, "Turn on Strict mode?")
                    .say("From now on it takes 24 hours to get out. Android will ask you to make Plain a device admin app, which is what stops it being uninstalled. Plain uses no other admin powers.")
                    .buttons("Not now", null, "Turn it on", () -> startActivityForResult(new Intent(DevicePolicyManager.ACTION_ADD_DEVICE_ADMIN).putExtra(DevicePolicyManager.EXTRA_DEVICE_ADMIN, new ComponentName(this, Admin.class)), ADMIN)).show()), Ui.wide());
                body.addView(Ui.gap(this, 12));
                note("It was made on a OnePlus 7T with Android 12. On other phones the settings pages can look different, so a determined you may still find a gap.");
        }
    }

    // The rest

    private void grey() {
        note("Apps lose their colour, so they lose some of their pull. You choose which ones keep it.");
        if (!Grey.allowed(this)) {
            note("Android only lets an app do this with a permission that has to be given once from a computer:");
            note("1. On the phone, turn on Developer options and USB debugging.\n2. Connect it to a computer that has adb.\n3. Run the command below.");
            String command = "adb shell pm grant " + getPackageName() + " " + Grey.PERMISSION;
            TextView t = Ui.text(this, command, 14, Ui.look(this).text);
            t.setTypeface(android.graphics.Typeface.MONOSPACE); t.setBackground(Ui.box(this, Ui.look(this).card, 0, 14)); t.setLineSpacing(Ui.dp(this, 4), 1); t.setTextIsSelectable(true);
            int p = Ui.dp(this, 16); t.setPadding(p, p, p, p);
            body.addView(t, Ui.wide());
            body.addView(Ui.gap(this, 16));
            body.addView(Ui.solid(this, "Send the command to my computer", () -> startActivity(Intent.createChooser(new Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, command), null))), Ui.wide());
            body.addView(Ui.gap(this, 12));
            note("No computer? Your phone has its own version under Accessibility, Colour correction, Greyscale. It can't switch itself off for certain apps.");
            return;
        }
        toggle("Black and white", null, Grey.on(this), on -> { if (!on && strictSays("it stays black and white")) return false; Grey.set(this, on); Grey.home(this); body.post(this::build); return true; });
        if (!Grey.on(this)) return;
        List<String> names = new ArrayList<>();
        for (String s : Store.set(this, "colourApps")) if (Apps.installed(this, s)) names.add(Apps.label(this, s));
        row("Apps in colour", names.isEmpty() ? "None" : String.join(", ", names), () -> open(this, "pick:colourApps"));
        toggle("Colour while the camera is on", "For video calls and scanning to pay, in any app", Store.get(this, "greyCamera", true), on -> { if (on && strictSays("no extra colour")) return false; Store.put(this, "greyCamera", on); return true; });
        if (!Store.guarding(this)) row("Turn on Plain in Accessibility", "So colour follows the app you're in", () -> askGuard(this));
    }

    private void lock() {
        note("Plain's own page in front of the phone's lock, in your theme. Your PIN or fingerprint still does the locking.");
        boolean secure = getSystemService(android.app.KeyguardManager.class).isDeviceSecure();
        toggle("Plain's lock screen", secure ? null : "Needs a PIN, pattern or fingerprint on the phone", Store.get(this, "lock", false), on -> { Store.put(this, "lock", on); if (on && !Store.guarding(this)) askGuard(this); return true; });
        triggers(Triggers.CORNERS);
    }

    private void calm() {
        head("Timer");
        slide("Length", 5, 120, 5, "timerMinutes", 30, n -> n + " min");
        head("Breathing");
        chips("Rhythm", CalmActivity.RHYTHMS_SHORT, Store.get(this, "rhythm", "calm"), v -> Store.put(this, "rhythm", v));
        for (String[] r : CalmActivity.RHYTHMS) if (r[0].equals(Store.get(this, "rhythm", "calm")))
            note("In for " + r[2] + (r[3].equals("0") ? "" : ", hold for " + r[3]) + ", out for " + r[4] + (r[5].equals("0") ? "" : ", hold for " + r[5]) + ".");
        slide("Length", 1, 20, 1, "calmMinutes", 5, n -> n + " min");
        toggle("Vibration", "Feel each breath with your eyes closed", "calmVibrate", true);
        toggle("Bell", "At the start and the end", "calmBell", true);
        row("Try it", null, () -> Actions.run(this, "calm"));
    }

    private void backup() {
        note("Saves your look, home page, buttons and limits in one small file. Your photo, the time you've used and Strict mode aren't in it.");
        row("Save to a file", null, () -> {
            try { startActivityForResult(new Intent(Intent.ACTION_CREATE_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE).setType("application/json").putExtra(Intent.EXTRA_TITLE, "Plain backup.json"), SAVE); }
            catch (ActivityNotFoundException e) { Actions.say(this, "This phone has no file picker"); }
        });
        row("Restore from a file", "Replaces what you have now", () -> {
            if (strictSays("a backup can't be restored")) return;
            try { startActivityForResult(new Intent(Intent.ACTION_OPEN_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE).setType("*/*"), LOAD); }
            catch (ActivityNotFoundException e) { Actions.say(this, "This phone has no file picker"); }
        });
        row("Start again", "Back to how Plain was on the first day", () -> {
            if (strictSays("Plain can't be reset")) return;
            new Sheet(this, "Start again?").say("Your look, home page, buttons and limits are cleared. Your apps and files aren't touched.").buttons("Cancel", null, "Clear it", () -> {
                Grey.set(this, false);
                Store.prefs(this).edit().clear().commit();
                Apps.forget(); Store.changed(); Migrate.run(this);
                startActivity(new Intent(this, WelcomeActivity.class).addFlags(Intent.FLAG_ACTIVITY_CLEAR_TASK | Intent.FLAG_ACTIVITY_NEW_TASK));
            }).show();
        });
    }

    private void setup() {
        note("Plain works with only the first one. The rest switch on extras.");
        check("Home app", "Shows Plain when you press Home", HomeActivity.isHome(this), () -> askHome(this));
        check("Accessibility", "Buttons, limits, colour and the lock screen", Store.guarding(this), () -> { if (Store.guarding(this)) Actions.start(this, new Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)); else askGuard(this); });
        check("Steps", "To earn time by walking", checkSelfPermission("android.permission.ACTIVITY_RECOGNITION") == PackageManager.PERMISSION_GRANTED, this::askSteps);
        check("Do Not Disturb", "If you give it a button", getSystemService(android.app.NotificationManager.class).isNotificationPolicyAccessGranted(), () -> Actions.start(this, new Intent(Settings.ACTION_NOTIFICATION_POLICY_ACCESS_SETTINGS)));
        check("Assistant app", "For holding the power button", getSystemService(RoleManager.class).isRoleHeld(RoleManager.ROLE_ASSISTANT), () -> Actions.start(this, new Intent(Settings.ACTION_VOICE_INPUT_SETTINGS)));
        check("Black and white", "Needs a computer once", Grey.allowed(this), () -> open(this, "grey"));
    }
    private void check(String name, String more, boolean on, Runnable r) {
        LinearLayout l = row(name, more, r);
        l.addView(Ui.text(this, on ? "On" : "Off", 16, on ? Ui.look(this).text : Ui.look(this).dim));
    }

    private void about() {
        String version = "";
        try { version = getPackageManager().getPackageInfo(getPackageName(), 0).versionName; } catch (PackageManager.NameNotFoundException e) { android.util.Log.w("Plain", e); }
        note("A home page that makes your phone boring again. Version " + version + ".");
        note("Plain has no internet permission. Nothing you do leaves this phone, because it can't.");
        row("Source code", "github.com/GhanshyamPaunikar/plain-launcher", () -> Actions.start(this, new Intent(Intent.ACTION_VIEW, Uri.parse("https://github.com/GhanshyamPaunikar/plain-launcher"))));
        row("Pixel font", "VT323 by Peter Hull, SIL Open Font Licence", null);
    }

    // Asking Android for things

    private static long homeAsked;
    static void askHome(Activity a) {
        homeAsked = SystemClock.elapsedRealtime();
        RoleManager r = a.getSystemService(RoleManager.class);
        if (r.isRoleHeld(RoleManager.ROLE_HOME) || !r.isRoleAvailable(RoleManager.ROLE_HOME)) { Actions.start(a, new Intent(Settings.ACTION_HOME_SETTINGS)); return; }
        a.startActivityForResult(r.createRequestRoleIntent(RoleManager.ROLE_HOME), HOME);
    }
    /** After two refusals Android stops asking and says no at once; its settings page still works. */
    static void homeAnswer(Activity a, int request, int result) {
        if (request == HOME && result != RESULT_OK && SystemClock.elapsedRealtime() - homeAsked < 500) Actions.start(a, new Intent(Settings.ACTION_HOME_SETTINGS));
    }

    /** Says what Accessibility access is for before asking for it. */
    static void askGuard(Activity a) {
        Sheet s = new Sheet(a, "Turn on Plain in Accessibility")
            .say("Plain uses Android's accessibility service to:\n\u2022 notice the volume and power buttons and the sound switch\n\u2022 see which app is open, and the website address in a browser, to keep your limits and colours\n\u2022 show its lock screen, lock the phone and open the system panels you map")
            .say("It doesn't read what you type or what's in your messages. Plain has no internet permission, so nothing can leave the phone.");
        if (Build.VERSION.SDK_INT >= 33) s.say("If the switch is greyed out, open Plain's App info, tap the three dots and choose Allow restricted settings.").option("Open App info", () -> Actions.start(a, new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", a.getPackageName(), null))));
        s.buttons("Not now", null, "Go to settings", () -> Actions.start(a, new Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))).show();
    }

    @Override protected void onActivityResult(int request, int result, Intent data) {
        homeAnswer(this, request, result);
        if (result != RESULT_OK) return;
        Uri uri = data == null ? null : data.getData();
        switch (request) {
            case ADMIN: Store.strictOn(this); Store.changed(); break;
            case CHOSE: setResult(RESULT_OK); finish(); break;
            case PHOTO:
                if (uri != null && Wall.keep(this, uri)) Store.put(this, "wall", "photo"); else Actions.say(this, "Couldn't open that picture");
                break;
            case SAVE: Actions.say(this, uri != null && Backup.write(this, uri) ? "Saved" : "Couldn't save the file"); break;
            case LOAD: Actions.say(this, uri != null && Backup.read(this, uri) ? "Restored" : "That isn't a Plain backup"); break;
            case CONTACT:
                if (uri == null) break;
                try (Cursor q = getContentResolver().query(uri, new String[]{ContactsContract.CommonDataKinds.Phone.NUMBER, ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME}, null, null, null)) {
                    if (q != null && q.moveToFirst() && q.getString(0) != null) chose(Actions.call(q.getString(0), q.getString(1) == null ? q.getString(0) : q.getString(1)));
                } catch (RuntimeException e) { android.util.Log.w("Plain", "contact", e); Actions.say(this, "Couldn't read that contact"); }
                break;
            default:
        }
    }
}
