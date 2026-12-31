package local.plain;

import android.accessibilityservice.AccessibilityService;
import android.app.*;
import android.content.*;
import android.content.pm.*;
import android.net.Uri;
import android.os.Bundle;
import android.provider.Settings;
import android.text.*;
import android.view.*;
import android.view.inputmethod.*;
import android.widget.*;
import java.text.Collator;
import java.util.*;

public class HomeActivity extends Activity {
    private static final class App {
        final String label; final ComponentName name;
        App(String label, ComponentName name) { this.label = label; this.name = name; }
    }

    private FrameLayout root;
    private LinearLayout home, drawer;
    private EditText search;
    private Letters letters;
    private ListView list;
    private ArrayAdapter<App> shown;
    private List<App> apps = List.of();
    private GestureDetector gestures;

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        Store.migrate(this);
        gestures = Ui.gestures(this, () -> { }, () -> { if (drawerOpen()) closeDrawer(); else openDrawer(); }, () -> {
            if (!drawerOpen() && GuardService.running != null) GuardService.running.performGlobalAction(AccessibilityService.GLOBAL_ACTION_LOCK_SCREEN);
        });
        root = new FrameLayout(this);
        home = Ui.column(this);
        home.setPadding(Ui.dp(this, 32), Ui.dp(this, 44), Ui.dp(this, 32), Ui.dp(this, 24));
        root.addView(home);
        buildDrawer();
        setContentView(root);
    }

    @Override protected void onResume() {
        super.onResume();
        Store.repair(this);
        Store.colour(this, false);
        loadApps();
        buildHome();
    }

    @Override protected void onNewIntent(Intent i) { super.onNewIntent(i); closeDrawer(); }
    @Override protected void onStop() { super.onStop(); closeDrawer(); }
    @Override public void onBackPressed() { closeDrawer(); }
    @Override public boolean dispatchTouchEvent(MotionEvent e) {
        if (gestures.onTouchEvent(e) && e.getAction() == MotionEvent.ACTION_UP) {
            e.setAction(MotionEvent.ACTION_CANCEL);
        }
        return super.dispatchTouchEvent(e);
    }
    @Override public boolean onTouchEvent(MotionEvent e) { return true; }

    private void loadApps() {
        PackageManager pm = getPackageManager();
        List<App> l = new ArrayList<>();
        for (ResolveInfo r : pm.queryIntentActivities(new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER), 0)) {
            ComponentName n = new ComponentName(r.activityInfo.packageName, r.activityInfo.name);
            // OnePlus puts the dialler and the address book in one package.
            boolean dialler = n.getClassName().contains("Dialtacts");
            String pkg = n.getPackageName();
            String label = dialler ? "Calls" : pkg.equals(Store.PHOTOS) ? "Google Photos" : pkg.equals(Store.KEEP) ? "Keep" : r.loadLabel(pm).toString().trim();
            l.add(new App(label, n));
        }
        Collator order = Collator.getInstance();
        l.sort((x, y) -> order.compare(x.label, y.label));
        apps = l;
    }

    private App find(String pkg) {
        App hit = null;
        for (App a : apps) if (a.name.getPackageName().equals(pkg) && (hit == null || a.label.equals("Calls"))) hit = a;
        return hit;
    }

    private void buildHome() {
        home.removeAllViews();
        home.addView(new Ui.Clock(this));
        String missing = missingSetup();
        if (missing != null) {
            TextView t = Ui.button(this, missing, 15, Ui.WHITE, () -> startActivity(new Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)));
            t.setPadding(0, Ui.dp(this, 12), 0, 0);
            home.addView(t);
        }
        home.addView(Ui.space(this));
        for (String pkg : Store.list(this, "home")) {
            App a = find(pkg);
            if (a != null) home.addView(item(a, 26, pkg.equals(Store.INSTAGRAM)));
        }
        home.addView(Ui.space(this));
        // The apps that open in colour, on one line that scrolls if it gets long.
        LinearLayout row = new LinearLayout(this);
        for (String pkg : Store.list(this, "colour")) {
            App a = find(pkg);
            if (a == null) continue;
            TextView t = item(a, 16, false);
            t.setPadding(0, 0, Ui.dp(this, 12), 0);
            row.addView(t);
        }
        HorizontalScrollView s = new HorizontalScrollView(this);
        s.setHorizontalScrollBarEnabled(false);
        s.addView(row);
        home.addView(s);
    }

    private String missingSetup() {
        // Ask the phone rather than our own service, which takes a moment to restart after an update.
        String on = Settings.Secure.getString(getContentResolver(), Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES);
        if (on == null || !on.contains(getPackageName() + "/")) return "Tap to turn on Plain in Accessibility";
        if (!Store.canSwitchColour(this)) return "Colour switching needs a one-time grant from the Mac";
        return null;
    }

    private TextView item(App a, float sp, boolean timed) {
        // Short names here only: the drawer also lists OnePlus's own Photos and Notes.
        String pkg = a.name.getPackageName(), s = pkg.equals(Store.PHOTOS) ? "Photos" : pkg.equals(Store.KEEP) ? "Notes" : a.label;
        SpannableString text = new SpannableString(s);
        if (timed) {
            int left = Store.limit(this).minutesLeft(Store.today());
            Steps walk = Store.steps(this);
            String note = "   " + (left == 0 ? "done" : left + " min left") + (walk.earned(Store.today()) ? "" : ",  " + walk.on(Store.today()) + "/" + Steps.GOAL + " steps");
            text = new SpannableString(s + note);
            text.setSpan(new android.text.style.RelativeSizeSpan(0.55f), s.length(), text.length(), 0);
            text.setSpan(new android.text.style.ForegroundColorSpan(Ui.DIM), s.length(), text.length(), 0);
        }
        TextView t = Ui.button(this, "", sp, Ui.WHITE, () -> open(a));
        t.setText(text);
        t.setOnLongClickListener(v -> { menu(a); return true; });
        return t;
    }

    private void open(App a) {
        String pkg = a.name.getPackageName();
        if (pkg.equals(Store.INSTAGRAM) && Store.limit(this).over(Store.today())) {
            Toast.makeText(this, Store.instagramDone(this), Toast.LENGTH_SHORT).show();
            return;
        }
        Store.colour(this, Store.wantsColour(this, pkg));
        try {
            startActivity(new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER).setComponent(a.name)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED));
        } catch (ActivityNotFoundException | SecurityException e) {
            Store.colour(this, false);
            Toast.makeText(this, "Can't open " + a.label, Toast.LENGTH_SHORT).show();
        }
    }

    private void menu(App a) {
        String pkg = a.name.getPackageName();
        List<String> on = Store.list(this, "home");
        boolean lock = Store.prefs(this).getBoolean("lock", false);
        String[] items = {
            on.contains(pkg) ? "Remove from home" : "Add to home",
            Store.list(this, "colour").contains(pkg) ? "Open in black and white" : "Open in colour",
            "Move to top", "App info", strictItem(), lock ? "Turn off Plain lock screen" : "Turn on Plain lock screen" };
        new AlertDialog.Builder(this).setTitle(drawerOpen() ? tidy(a.label) : a.label).setItems(items, (d, i) -> {
            if (i == 0) Store.toggle(this, "home", pkg);
            else if (i == 1) {
                if (Store.locked(this) && !Store.list(this, "colour").contains(pkg)) Toast.makeText(this, "Strict mode is on, so no more colour apps", Toast.LENGTH_LONG).show();
                else Store.toggle(this, "colour", pkg);
            }
            else if (i == 2) { on.remove(pkg); on.add(0, pkg); Store.save(this, "home", on); }
            else if (i == 3) startActivity(new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", pkg, null)));
            else if (i == 4) strictMenu();
            else Store.prefs(this).edit().putBoolean("lock", !lock).apply();
            buildHome();
        }).show();
    }

    private String when(long at) { return android.text.format.DateFormat.format("EEE HH:mm", at).toString(); }
    private long asked() { return Store.prefs(this).getLong("strictAsked", 0); }
    private String strictItem() {
        switch (Store.strict(this)) {
            case ON: return "Strict mode: on";
            case WAITING: return "Strict mode: off at " + when(asked() + Strict.WAIT);
            default: return asked() == 0 ? "Strict mode: off" : "Strict mode: off for now";
        }
    }

    private static final int ADMIN = 1;
    @Override protected void onActivityResult(int request, int result, Intent data) {
        if (request == ADMIN && result == RESULT_OK) Store.strictOn(this);
    }

    /** The one way out: ask, wait a day, then half an hour to change things before it comes back by itself. */
    private void strictMenu() {
        if (Strict.ENABLED && !Store.prefs(this).getBoolean("strict", false)) {
            new AlertDialog.Builder(this).setTitle("Turn on Strict mode?")
                .setMessage("Plain can't be uninstalled or switched off, and Instagram's limit can't be changed. To get out, you ask and then wait 24 hours. Android will ask you to make Plain a device admin app; it uses no admin powers.")
                .setPositiveButton("Turn on", (d, i) -> startActivityForResult(new Intent(android.app.admin.DevicePolicyManager.ACTION_ADD_DEVICE_ADMIN)
                    .putExtra(android.app.admin.DevicePolicyManager.EXTRA_DEVICE_ADMIN, new ComponentName(this, Admin.class)), ADMIN))
                .setNegativeButton("Not now", null).show();
            return;
        }
        AlertDialog.Builder b = new AlertDialog.Builder(this);
        switch (Store.strict(this)) {
            case ON:
                b.setTitle("Strict mode is on").setMessage("If you ask to switch it off, you wait 24 hours. Then it's off for 30 minutes and comes back by itself.")
                    .setPositiveButton("Keep it on", null).setNegativeButton("Start the 24 hours", (d, i) -> Store.askStrictOff(this, true));
                break;
            case WAITING:
                b.setTitle("Strict mode is still on").setMessage("It switches off " + when(asked() + Strict.WAIT) + " for 30 minutes.")
                    .setPositiveButton("Keep it on instead", (d, i) -> Store.askStrictOff(this, false)).setNegativeButton("Close", null);
                break;
            default:
                b.setTitle("Strict mode is off").setMessage(Strict.ENABLED ? "It comes back at " + when(asked() + Strict.WAIT + Strict.WINDOW) + "." : "This version of Plain has it switched off.")
                    .setPositiveButton("Turn it on now", (d, i) -> Store.strictOn(this))
                    .setNegativeButton("Allow uninstalling", (d, i) -> { Admin.letGo(this); Toast.makeText(this, "Plain can be uninstalled now", Toast.LENGTH_LONG).show(); });
        }
        b.show();
    }

    private boolean drawerOpen() { return drawer.getVisibility() == View.VISIBLE; }

    /** Drawer names have a capital first letter only: "BookMyShow" reads "Bookmyshow". */
    private static String tidy(String s) {
        if (s.isEmpty()) return s;
        int first = s.offsetByCodePoints(0, 1);
        return s.substring(0, first).toUpperCase(Locale.ROOT) + s.substring(first).toLowerCase(Locale.ROOT);
    }

    private void buildDrawer() {
        drawer = Ui.column(this);
        drawer.setBackgroundColor(0xFF000000);
        drawer.setPadding(Ui.dp(this, 32), Ui.dp(this, 48), 0, 0);
        drawer.setFocusableInTouchMode(true);
        drawer.setVisibility(View.GONE);
        search = new EditText(this);
        search.setHint("Search apps"); search.setHintTextColor(Ui.DIM); search.setTextColor(Ui.WHITE); search.setTextSize(26);
        search.setTypeface(Ui.text(this, "", 1, 0).getTypeface());
        search.setBackground(null); search.setPadding(0, 0, 0, Ui.dp(this, 16)); search.setSingleLine();
        search.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS);
        search.setImeOptions(EditorInfo.IME_ACTION_GO);
        search.setOnEditorActionListener((v, id, e) -> { if (shown.getCount() > 0) open(shown.getItem(0)); return true; });
        search.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int a, int b, int c) { }
            @Override public void onTextChanged(CharSequence s, int a, int b, int c) { filter(); }
            @Override public void afterTextChanged(Editable e) { }
        });
        shown = new ArrayAdapter<>(this, 0, new ArrayList<>()) {
            @Override public View getView(int i, View old, ViewGroup p) {
                TextView t = old != null ? (TextView) old : Ui.text(HomeActivity.this, "", 20, Ui.WHITE);
                t.setGravity(Gravity.CENTER_VERTICAL); t.setMinHeight(Ui.dp(HomeActivity.this, 48));
                t.setText(tidy(getItem(i).label));
                return t;
            }
        };
        list = new ListView(this);
        list.setDivider(null); list.setVerticalScrollBarEnabled(false); list.setAdapter(shown);
        list.setOnItemClickListener((p, v, i, id) -> open(shown.getItem(i)));
        list.setOnItemLongClickListener((p, v, i, id) -> { menu(shown.getItem(i)); return true; });
        drawer.addView(search, new LinearLayout.LayoutParams(-1, -2));
        letters = new Letters(this, l -> {
            for (int i = 0; i < shown.getCount(); i++) if (Letters.of(shown.getItem(i).label).equals(l)) { list.setSelection(i); return; }
        });
        LinearLayout row = new LinearLayout(this);
        row.addView(list, new LinearLayout.LayoutParams(0, -1, 1));
        LinearLayout.LayoutParams strip = new LinearLayout.LayoutParams(Ui.dp(this, 76), -1);
        strip.bottomMargin = Ui.dp(this, 12);
        row.addView(letters, strip);
        drawer.addView(row, new LinearLayout.LayoutParams(-1, 0, 1));
        root.addView(drawer);
    }

    private void filter() {
        String q = search.getText().toString().trim().toLowerCase(Locale.getDefault());
        List<App> starts = new ArrayList<>(), contains = new ArrayList<>();
        for (App a : apps) {
            String l = a.label.toLowerCase(Locale.getDefault());
            if (l.startsWith(q)) starts.add(a); else if (l.contains(q)) contains.add(a);
        }
        shown.clear(); shown.addAll(starts); shown.addAll(contains);
        Set<String> used = new LinkedHashSet<>();
        if (q.isEmpty()) for (App a : starts) used.add(Letters.of(a.label));
        letters.set(used);
    }

    private void openDrawer() {
        search.setText(""); filter();
        home.setVisibility(View.GONE); drawer.setVisibility(View.VISIBLE);
        list.setSelection(0);
        drawer.requestFocus(); // Not the search box, so the keyboard waits until you tap it.
    }

    private void closeDrawer() {
        getSystemService(InputMethodManager.class).hideSoftInputFromWindow(root.getWindowToken(), 0);
        drawer.setVisibility(View.GONE); home.setVisibility(View.VISIBLE);
    }
}
