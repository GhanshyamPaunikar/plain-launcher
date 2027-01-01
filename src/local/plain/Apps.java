package local.plain;

import android.content.*;
import android.content.pm.*;
import android.net.Uri;
import android.os.*;
import android.provider.*;
import android.telecom.TelecomManager;
import java.text.Collator;
import java.util.*;

/** The apps on this phone, including a work profile's. */
final class Apps {
    static final class App {
        final String label, key; final ComponentName name; final UserHandle user; final boolean work;
        App(String label, String key, ComponentName name, UserHandle user, boolean work) { this.label = label; this.key = key; this.name = name; this.user = user; this.work = work; }
        String pkg() { return name.getPackageName(); }
        String spec() { return "app:" + key; }
    }

    private static List<App> known;
    private static LauncherApps.Callback watching;
    private static final List<Runnable> listeners = new ArrayList<>();

    /** Runs when an app is installed, updated or removed. */
    static void listen(Runnable r) { listeners.add(r); }
    static void unlisten(Runnable r) { listeners.remove(r); }
    static void forget() { known = null; for (Runnable r : new ArrayList<>(listeners)) r.run(); }

    private static void watch(Context c) {
        if (watching != null) return;
        watching = new LauncherApps.Callback() {
            @Override public void onPackageRemoved(String p, UserHandle u) { forget(); }
            @Override public void onPackageAdded(String p, UserHandle u) { forget(); }
            @Override public void onPackageChanged(String p, UserHandle u) { forget(); }
            @Override public void onPackagesAvailable(String[] p, UserHandle u, boolean r) { forget(); }
            @Override public void onPackagesUnavailable(String[] p, UserHandle u, boolean r) { forget(); }
        };
        c.getApplicationContext().getSystemService(LauncherApps.class).registerCallback(watching, new Handler(Looper.getMainLooper()));
    }

    /** In alphabetical order, under the names you gave them. */
    static List<App> all(Context c) {
        if (known != null) return known;
        watch(c);
        LauncherApps from = c.getSystemService(LauncherApps.class);
        UserManager users = c.getSystemService(UserManager.class);
        List<App> l = new ArrayList<>();
        for (UserHandle u : from.getProfiles()) {
            boolean mine = u.equals(android.os.Process.myUserHandle());
            for (LauncherActivityInfo i : from.getActivityList(null, u)) {
                ComponentName n = i.getComponentName();
                String key = n.flattenToShortString() + (mine ? "" : "@" + users.getSerialNumberForUser(u)), name = Store.name(c, key);
                l.add(new App(name.isEmpty() ? String.valueOf(i.getLabel()).trim() : name, key, n, u, !mine));
            }
        }
        Collator order = Collator.getInstance();
        l.sort((x, y) -> order.compare(x.label, y.label));
        return known = l;
    }

    /** By key, or by package name alone for choices made in older versions. */
    static App find(Context c, String key) {
        App hit = null;
        for (App a : all(c)) {
            if (a.key.equals(key)) return a;
            // Some phones put the dialler and the address book in one package; the dialler is the one you want.
            if (!a.work && a.pkg().equals(key) && (hit == null || dialler(a))) hit = a;
        }
        return hit;
    }
    static boolean dialler(App a) { return a.name.getClassName().contains("Dialtacts"); }

    static String label(Context c, String pkg) {
        App a = find(c, pkg);
        if (a != null) return a.label;
        try { return c.getPackageManager().getApplicationLabel(c.getPackageManager().getApplicationInfo(pkg, 0)).toString(); }
        catch (PackageManager.NameNotFoundException e) { return pkg; }
    }

    /** What most people want first, from whatever this phone uses for it: calls, messages, camera, browser and a few more. */
    static List<String> starters(Context c) {
        PackageManager pm = c.getPackageManager();
        List<String> want = new ArrayList<>();
        TelecomManager calls = c.getSystemService(TelecomManager.class);
        if (calls != null) want.add(calls.getDefaultDialerPackage());
        want.add(Telephony.Sms.getDefaultSmsPackage(c));
        want.add("com.whatsapp");
        want.add(handler(pm, new Intent(MediaStore.INTENT_ACTION_STILL_IMAGE_CAMERA)));
        want.add(handler(pm, new Intent(Intent.ACTION_VIEW, Uri.parse("https://example.com")).addCategory(Intent.CATEGORY_BROWSABLE)));
        want.add(handler(pm, new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_APP_CALENDAR)));
        want.add("com.google.android.apps.maps");
        List<String> specs = new ArrayList<>();
        for (String pkg : want) {
            App a = pkg == null ? null : find(c, pkg);
            if (a != null && !specs.contains(a.spec()) && specs.size() < 6) specs.add(a.spec());
        }
        return specs;
    }
    /** The app that would open this, unless the phone would ask you to choose. */
    private static String handler(PackageManager pm, Intent i) {
        ResolveInfo r = pm.resolveActivity(i, PackageManager.MATCH_DEFAULT_ONLY);
        if (r == null) return null;
        if (!r.activityInfo.packageName.equals("android")) return r.activityInfo.packageName;
        for (ResolveInfo o : pm.queryIntentActivities(i, PackageManager.MATCH_DEFAULT_ONLY)) if ((o.activityInfo.applicationInfo.flags & ApplicationInfo.FLAG_SYSTEM) != 0) return o.activityInfo.packageName;
        return null;
    }

    /** Other home screens on this phone. */
    static Set<String> launchers(Context c) {
        Set<String> s = new HashSet<>();
        for (ResolveInfo r : c.getPackageManager().queryIntentActivities(new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME), 0)) s.add(r.activityInfo.packageName);
        s.remove(c.getPackageName());
        s.removeIf(p -> p.contains("settings")); // Android's stand-in while the phone starts up.
        return s;
    }
    static boolean installed(Context c, String pkg) {
        try { c.getPackageManager().getPackageInfo(pkg, 0); return true; } catch (PackageManager.NameNotFoundException e) { return false; }
    }
}
