package local.plain;

import android.app.Activity;
import android.app.role.RoleManager;
import android.content.*;
import android.content.pm.ShortcutInfo;
import android.net.Uri;
import android.os.Bundle;
import android.provider.Settings;
import android.view.*;
import android.widget.*;
import java.util.*;
import local.plain.rules.*;

public class HomeActivity extends Activity {
    private FrameLayout root;
    private HomeView home;
    private Drawer drawer;
    private GestureDetector gestures;
    private boolean front, swiped;
    private int top, bottom;
    private final Runnable appsChanged = () -> { if (front) { build(); if (drawerOpen()) drawer.refresh(); } };

    static Intent intent(Context c) {
        return new Intent(c, HomeActivity.class).setAction(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_NO_ANIMATION);
    }
    /** what: "apps", "search", or "" for the home page itself. */
    static void show(Context c, String what) {
        if (c instanceof HomeActivity) ((HomeActivity) c).openDrawer(what.equals("search"));
        else c.startActivity(intent(c).putExtra("show", what));
    }
    static boolean isHome(Context c) { return c.getSystemService(RoleManager.class).isRoleHeld(RoleManager.ROLE_HOME); }

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        Migrate.run(this);
        if (!Store.get(this, "welcomed", false)) { startActivity(new Intent(this, WelcomeActivity.class)); finish(); return; }
        gestures = Ui.gestures(this, this::swipe);
        root = new FrameLayout(this);
        Apps.listen(appsChanged);
        show(getIntent());
    }
    @Override protected void onDestroy() { Apps.unlisten(appsChanged); super.onDestroy(); }

    @Override protected void onResume() {
        super.onResume();
        front = true;
        if (root == null) return;
        Store.repair(this);
        Grey.home(this);
        build();
    }
    @Override protected void onPause() { super.onPause(); front = false; }

    private void show(Intent i) {
        String what = i.getStringExtra("show");
        if (what != null && !what.isEmpty()) root.post(() -> openDrawer(what.equals("search")));
    }
    @Override protected void onNewIntent(Intent i) {
        super.onNewIntent(i);
        if (root == null) return;
        // Pressing Home while already here. Android pauses us for a moment first, so ask the window instead.
        boolean again = hasWindowFocus() && !i.hasExtra("show") && (i.getFlags() & Intent.FLAG_ACTIVITY_BROUGHT_TO_FRONT) == 0;
        if (drawerOpen()) closeDrawer(); else if (again) Actions.run(this, Triggers.get(this, "home"));
        show(i);
    }
    @Override protected void onStop() { super.onStop(); if (root != null) closeDrawer(); }
    @Override public void onBackPressed() { closeDrawer(); }

    private void build() {
        boolean open = drawerOpen();
        root.removeAllViews();
        home = new HomeView(this, missing(), this::fix, (i, list) -> Actions.run(this, i.spec), this::menu);
        View.OnLongClickListener settings = v -> { v.performHapticFeedback(HapticFeedbackConstants.LONG_PRESS); menu(); return true; };
        home.setOnLongClickListener(settings); home.lines.setOnLongClickListener(settings);
        root.addView(home);
        drawer = new Drawer(this, false, null, a -> Actions.open(this, a), this::menu);
        drawer.setVisibility(View.GONE);
        root.addView(drawer);
        if (root.getParent() != null) ((ViewGroup) root.getParent()).removeView(root);
        Ui.page(this, root, Wall.now(this), this::edges);
        if (Store.get(this, "statusBar", true)) getWindow().clearFlags(WindowManager.LayoutParams.FLAG_FULLSCREEN);
        else getWindow().addFlags(WindowManager.LayoutParams.FLAG_FULLSCREEN);
        edges(top, bottom);
        root.requestApplyInsets();
        if (open) openDrawer(false);
    }
    private void edges(int top, int bottom) {
        this.top = top; this.bottom = bottom;
        home.setPadding(Ui.side(this), top + Ui.dp(this, 24), Ui.side(this), bottom + Ui.dp(this, 12));
        drawer.setPadding(Ui.side(this), top + Ui.dp(this, 24), 0, 0);
        drawer.bottom(bottom);
    }

    /** The one thing that still needs doing before what you chose can work, or null. */
    private String missing() {
        if (!isHome(this)) return "Make Plain your home app";
        if (needsGuard() && !Store.guarding(this)) return "Turn on Plain in Accessibility";
        return null;
    }
    private boolean needsGuard() {
        if (Grey.on(this) || !Store.limits(this).isEmpty() || Store.get(this, "lock", false)) return true;
        for (List<Triggers.Def> l : List.of(Triggers.VOLUME, Triggers.SOUND)) if (Triggers.any(this, l)) return true;
        return Triggers.mapped(this, "power2");
    }
    private void fix() { if (!isHome(this)) SettingsActivity.askHome(this); else SettingsActivity.askGuard(this); }

    // Gestures

    @Override public boolean dispatchTouchEvent(MotionEvent e) {
        if (root == null) return super.dispatchTouchEvent(e);
        if (e.getActionMasked() == MotionEvent.ACTION_DOWN) swiped = false;
        gestures.onTouchEvent(e);
        // What was under the finger must not also count as tapped.
        if (swiped && e.getActionMasked() == MotionEvent.ACTION_UP) e.setAction(MotionEvent.ACTION_CANCEL);
        return super.dispatchTouchEvent(e);
    }
    @Override public boolean onTouchEvent(MotionEvent e) { return true; }

    private void swipe(String way) {
        if (drawerOpen()) {
            // Swiping down from the top of the list, or sideways the way it came, closes it.
            if (way.equals("down") && drawer.atTop() || way.equals("right") || way.equals("left") && Triggers.get(this, "left").equals("apps")) { swiped = true; closeDrawer(); }
            return;
        }
        // A home page that is too long to fit scrolls first.
        if (way.equals("up") && home.scroll.canScrollVertically(1) || way.equals("down") && home.scroll.canScrollVertically(-1)) return;
        swiped = true;
        Actions.run(this, Triggers.get(this, way));
    }

    private boolean drawerOpen() { return drawer != null && drawer.getVisibility() == View.VISIBLE; }
    private void openDrawer(boolean keyboard) {
        if (drawer == null) { root.post(() -> openDrawer(keyboard)); return; }
        home.setVisibility(View.GONE); drawer.setVisibility(View.VISIBLE);
        drawer.open(keyboard || Store.get(this, "drawerKeys", false));
        drawer.setAlpha(0); drawer.setTranslationY(Ui.dp(this, 24));
        drawer.animate().alpha(1).translationY(0).setDuration(140).start();
    }
    private void closeDrawer() {
        if (!drawerOpen()) return;
        drawer.hideKeyboard();
        drawer.setVisibility(View.GONE); home.setVisibility(View.VISIBLE);
    }

    // Menus

    /** Holding an empty part of the page. */
    private void menu() {
        new Sheet(this, "Make it yours")
            .option("Look", "Theme, colours, font, wallpaper", () -> SettingsActivity.open(this, "look"))
            .option("Home page", "What's on it and where", () -> SettingsActivity.open(this, "home"))
            .option("Buttons and swipes", "Volume, power, sound switch", () -> SettingsActivity.open(this, "buttons"))
            .option("All settings", () -> SettingsActivity.open(this, "main")).show();
    }

    /** Holding a line on the home page. */
    private void menu(Store.Item i, String list) {
        List<Store.Item> l = Store.items(this, list);
        int at = Store.indexOf(l, i.spec);
        if (at < 0) return;
        String name = Actions.name(this, i.spec);
        Sheet s = new Sheet(this, i.label.isEmpty() ? name : i.label);
        Apps.App a = i.spec.startsWith("app:") ? Apps.find(this, i.spec.substring(4)) : null;
        if (a != null) shortcuts(s, a);
        s.option("Rename", () -> Sheet.ask(this, "Rename", name, i.label.isEmpty() ? name : i.label, v -> { l.set(at, new Store.Item(i.spec, v.equals(name) ? "" : v)); Store.items(this, list, l); build(); }));
        if (at > 0) s.option("Move to the top", () -> { l.remove(at); l.add(0, i); Store.items(this, list, l); build(); });
        s.option(list.equals("homeItems") ? "Take off the home page" : "Take off the bottom row", () -> { l.remove(at); Store.items(this, list, l); build(); });
        if (a != null) s.option("More about this app", () -> menu(a));
        s.show();
    }

    private void shortcuts(Sheet s, Apps.App a) {
        int n = 0;
        for (ShortcutInfo i : Actions.shortcuts(this, a)) {
            if (n++ == 3) break;
            String label = String.valueOf(i.getShortLabel());
            s.option("\u2192  " + label, () -> Actions.run(this, Actions.shortcut(i, label, getSystemService(android.os.UserManager.class).getSerialNumberForUser(a.user))));
        }
    }

    /** Holding an app in the list. */
    private void menu(Apps.App a) {
        String pkg = a.pkg();
        boolean on = Store.indexOf(Store.items(this, "homeItems"), a.spec()) >= 0, colour = Grey.wants(this, pkg), hidden = Store.set(this, "hidden").contains(a.key);
        Integer limit = Store.limits(this).get(pkg);
        Sheet s = new Sheet(this, a.label);
        shortcuts(s, a);
        s.option(on ? "Take off the home page" : "Put on the home page", () -> { Store.toggleItem(this, "homeItems", a.spec()); build(); });
        s.option(limit == null ? "Set a daily limit" : "Daily limit: " + limit + " min", () -> SettingsActivity.askLimit(this, pkg, this::build));
        if (Grey.on(this)) s.option(colour ? "Open in black and white" : "Open in colour", () -> {
            if (Store.locked(this) && !colour) Actions.say(this, "Strict mode is on, so no more colour apps"); else Store.toggleIn(this, "colourApps", pkg);
        });
        s.option("Rename", () -> Sheet.ask(this, "Rename", a.label, a.label, v -> { Store.name(this, a.key, v); Apps.forget(); build(); }));
        s.option(hidden ? "Show in the app list" : "Hide from the app list", hidden ? null : "You can still find it by searching", () -> { Store.toggleIn(this, "hidden", a.key); drawer.refresh(); });
        s.option("App info", () -> getSystemService(android.content.pm.LauncherApps.class).startAppDetailsActivity(a.name, a.user, null, null));
        if (!a.work && !pkg.equals(getPackageName())) s.option("Uninstall", () -> Actions.start(this, new Intent(Intent.ACTION_DELETE, Uri.fromParts("package", pkg, null))));
        s.show();
    }
}
