package local.plain;

import android.accessibilityservice.AccessibilityService;
import android.app.NotificationManager;
import android.content.*;
import android.content.pm.*;
import android.media.AudioManager;
import android.net.Uri;
import android.os.*;
import android.provider.*;
import android.view.KeyEvent;
import android.widget.Toast;
import java.util.*;

/**
 * Everything Plain can do, each written as a short text such as "torch" or "app:com.whatsapp/.Main".
 * Home page lines, swipes and buttons all use the same list, so anything can go anywhere.
 */
final class Actions {
    static final class Def {
        final String id, name, group;
        /** Only possible with Plain switched on in Accessibility. */
        final boolean service;
        Def(String id, String name, String group, boolean service) { this.id = id; this.name = name; this.group = group; this.service = service; }
    }
    private static final List<Def> ALL = List.of(
        new Def("apps", "All apps", "Plain", false), new Def("search", "Search apps", "Plain", false),
        new Def("timer", "Timer", "Plain", false), new Def("calm", "Breathing exercise", "Plain", false),
        new Def("colour", "Colour for now", "Plain", true), new Def("settings", "Plain settings", "Plain", false),
        new Def("lock", "Lock the phone", "Phone", true), new Def("torch", "Torch", "Phone", false),
        new Def("camera", "Camera", "Phone", false), new Def("dial", "Dial a number", "Phone", false),
        new Def("alarms", "Alarms", "Phone", false), new Def("voice", "Voice assistant", "Phone", false),
        new Def("play", "Play or pause", "Sound", false), new Def("next", "Next track", "Sound", false), new Def("previous", "Previous track", "Sound", false),
        new Def("dnd", "Do Not Disturb", "Sound", false), new Def("volume", "Show the volume", "Sound", false),
        new Def("notifications", "Notifications", "System", true), new Def("quick", "Quick settings", "System", true),
        new Def("recents", "Recent apps", "System", true), new Def("power", "Power menu", "System", true),
        new Def("screenshot", "Screenshot", "System", true), new Def("split", "Split screen", "System", true),
        new Def("zen", "OnePlus Zen Mode", "System", true));

    /** What this phone can do. */
    static List<Def> all(Context c) {
        List<Def> l = new ArrayList<>(ALL);
        l.removeIf(d -> d.id.equals("zen") && !Apps.installed(c, OnePlus.ZEN) || d.id.equals("colour") && !Grey.on(c)
            || d.id.equals("torch") && !c.getPackageManager().hasSystemFeature(PackageManager.FEATURE_CAMERA_FLASH));
        return l;
    }
    private static Def def(String spec) { for (Def d : ALL) if (d.id.equals(spec)) return d; return null; }
    static boolean needsService(String spec) { Def d = def(spec); return d != null && d.service; }

    static String shortcut(ShortcutInfo s, String label, long user) { return "shortcut:" + String.join("|", s.getPackage(), "" + user, Uri.encode(s.getId()), label.replace("|", " ")); }
    static String call(String number, String name) { return "call:" + number.replace("|", "") + "|" + name.replace("|", " "); }
    private static String[] args(String spec) { return spec.substring(spec.indexOf(':') + 1).split("\\|", -1); }

    /** What to call it, or null when it's an app that isn't installed any more. */
    static String name(Context c, String spec) {
        if (spec.isEmpty() || spec.equals("none")) return "Nothing";
        if (spec.startsWith("app:")) { Apps.App a = Apps.find(c, spec.substring(4)); return a == null ? null : a.label; }
        if (spec.startsWith("shortcut:")) { String[] a = args(spec); return a.length < 4 || Apps.find(c, a[0]) == null ? null : a[3]; }
        if (spec.startsWith("call:")) { String[] a = args(spec); return a.length < 2 ? null : a[1]; }
        Def d = def(spec);
        return d == null ? null : d.name;
    }

    /** These work on top of a locked phone. Anything else waits until it is unlocked. */
    static boolean worksLocked(String spec) {
        return Set.of("torch", "camera", "play", "next", "previous", "dnd", "volume", "lock", "none", "timer", "power", "colour").contains(spec);
    }

    static void run(Context c, String spec) {
        if (spec.isEmpty() || spec.equals("none")) return;
        if (spec.startsWith("app:")) { open(c, Apps.find(c, spec.substring(4))); return; }
        if (spec.startsWith("shortcut:")) { startShortcut(c, args(spec)); return; }
        if (spec.startsWith("call:")) { start(c, new Intent(Intent.ACTION_DIAL, Uri.fromParts("tel", args(spec)[0], null))); return; }
        if (needsService(spec) && GuardService.running == null) { say(c, "Turn on Plain in Accessibility to use this"); return; }
        AudioManager sound = c.getSystemService(AudioManager.class);
        switch (spec) {
            case "apps": case "search": HomeActivity.show(c, spec); break;
            case "timer": TimerActivity.toggle(c); break;
            case "calm": c.startActivity(new Intent(c, CalmActivity.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)); break;
            case "settings": SettingsActivity.open(c, "main"); break;
            case "colour": GuardService.running.colourForNow(); break;
            case "torch": Torch.toggle(c); break;
            case "camera": camera(c); break;
            case "dial": start(c, new Intent(Intent.ACTION_DIAL)); break;
            case "alarms": start(c, new Intent(AlarmClock.ACTION_SHOW_ALARMS)); break;
            case "voice": start(c, new Intent(Intent.ACTION_VOICE_COMMAND)); break;
            case "play": media(sound, KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE); break;
            case "next": media(sound, KeyEvent.KEYCODE_MEDIA_NEXT); break;
            case "previous": media(sound, KeyEvent.KEYCODE_MEDIA_PREVIOUS); break;
            case "volume": sound.adjustSuggestedStreamVolume(AudioManager.ADJUST_SAME, AudioManager.USE_DEFAULT_STREAM_TYPE, AudioManager.FLAG_SHOW_UI); break;
            case "dnd": quiet(c); break;
            case "zen": GuardService.running.oneplus.zen(); break;
            case "lock": GuardService.running.performGlobalAction(AccessibilityService.GLOBAL_ACTION_LOCK_SCREEN); break;
            case "notifications": GuardService.running.performGlobalAction(AccessibilityService.GLOBAL_ACTION_NOTIFICATIONS); break;
            case "quick": GuardService.running.performGlobalAction(AccessibilityService.GLOBAL_ACTION_QUICK_SETTINGS); break;
            case "recents": GuardService.running.performGlobalAction(AccessibilityService.GLOBAL_ACTION_RECENTS); break;
            case "power": GuardService.running.performGlobalAction(AccessibilityService.GLOBAL_ACTION_POWER_DIALOG); break;
            case "screenshot": GuardService.running.performGlobalAction(AccessibilityService.GLOBAL_ACTION_TAKE_SCREENSHOT); break;
            case "split": GuardService.running.performGlobalAction(AccessibilityService.GLOBAL_ACTION_TOGGLE_SPLIT_SCREEN); break;
            default: android.util.Log.w("Plain", "unknown action " + spec);
        }
    }

    static void open(Context c, Apps.App a) {
        if (a == null) { say(c, "That app isn't installed any more"); return; }
        if (Store.over(c, a.pkg())) { say(c, Store.done(c, a.pkg())); return; }
        Grey.opening(c, a.pkg());
        try { c.getSystemService(LauncherApps.class).startMainActivity(a.name, a.user, null, null); }
        catch (ActivityNotFoundException | SecurityException | IllegalStateException e) { Grey.home(c); say(c, "Can't open " + a.label); }
    }

    /** An app's own shortcut, such as a chat or a playlist. Android lets only the phone's home app start these. */
    private static void startShortcut(Context c, String[] a) {
        if (a.length < 4) return;
        if (Store.over(c, a[0])) { say(c, Store.done(c, a[0])); return; }
        UserHandle user = c.getSystemService(UserManager.class).getUserForSerialNumber(Long.parseLong(a[1]));
        Grey.opening(c, a[0]);
        try { c.getSystemService(LauncherApps.class).startShortcut(a[0], Uri.decode(a[2]), null, null, user == null ? android.os.Process.myUserHandle() : user); }
        catch (ActivityNotFoundException | IllegalStateException | SecurityException e) {
            android.util.Log.w("Plain", "shortcut", e);
            say(c, "Couldn't start " + a[3]);
            Apps.App app = Apps.find(c, a[0]);
            if (app != null) open(c, app);
        }
    }

    /** The shortcuts an app offers, best first. Empty until Plain is the home app. */
    static List<ShortcutInfo> shortcuts(Context c, Apps.App a) {
        LauncherApps l = c.getSystemService(LauncherApps.class);
        try {
            if (!l.hasShortcutHostPermission()) return List.of();
            List<ShortcutInfo> s = l.getShortcuts(new LauncherApps.ShortcutQuery().setPackage(a.pkg()).setQueryFlags(LauncherApps.ShortcutQuery.FLAG_MATCH_DYNAMIC | LauncherApps.ShortcutQuery.FLAG_MATCH_MANIFEST | LauncherApps.ShortcutQuery.FLAG_MATCH_PINNED), a.user);
            if (s == null) return List.of();
            s = new ArrayList<>(s);
            s.removeIf(i -> !i.isEnabled() || i.getShortLabel() == null);
            s.sort(Comparator.comparing(ShortcutInfo::isDynamic).thenComparing(ShortcutInfo::getRank));
            return s;
        } catch (IllegalStateException | SecurityException e) { return List.of(); }
    }

    private static void camera(Context c) {
        boolean locked = c.getSystemService(android.app.KeyguardManager.class).isKeyguardLocked();
        Grey.colour(c, true);
        start(c, new Intent(locked ? MediaStore.INTENT_ACTION_STILL_IMAGE_CAMERA_SECURE : MediaStore.INTENT_ACTION_STILL_IMAGE_CAMERA));
    }
    private static void media(AudioManager m, int key) {
        m.dispatchMediaKeyEvent(new KeyEvent(KeyEvent.ACTION_DOWN, key));
        m.dispatchMediaKeyEvent(new KeyEvent(KeyEvent.ACTION_UP, key));
    }
    private static void quiet(Context c) {
        NotificationManager n = c.getSystemService(NotificationManager.class);
        if (!n.isNotificationPolicyAccessGranted()) {
            say(c, "Allow Plain here first");
            start(c, new Intent(Settings.ACTION_NOTIFICATION_POLICY_ACCESS_SETTINGS));
            return;
        }
        boolean on = n.getCurrentInterruptionFilter() == NotificationManager.INTERRUPTION_FILTER_ALL;
        n.setInterruptionFilter(on ? NotificationManager.INTERRUPTION_FILTER_PRIORITY : NotificationManager.INTERRUPTION_FILTER_ALL);
        say(c, on ? "Do Not Disturb is on" : "Do Not Disturb is off");
    }

    static boolean start(Context c, Intent i) {
        try { c.startActivity(i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)); return true; }
        catch (ActivityNotFoundException | SecurityException e) { say(c, "Nothing on this phone can open that"); return false; }
    }
    static void say(Context c, String s) { Toast.makeText(c, s, s.length() > 30 ? Toast.LENGTH_LONG : Toast.LENGTH_SHORT).show(); }
}
