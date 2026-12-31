package local.plain;

import android.accessibilityservice.AccessibilityService;
import android.app.KeyguardManager;
import android.content.*;
import android.content.pm.LauncherApps;
import android.hardware.*;
import android.hardware.camera2.CameraManager;
import android.hardware.display.DisplayManager;
import android.view.Display;
import android.media.AudioManager;
import android.os.*;
import android.view.accessibility.*;
import android.widget.Toast;
import java.util.*;

/** Follows the app in front: switches colour, counts Instagram time, shows the lock screen. */
public class GuardService extends AccessibilityService {
    static GuardService running;
    private static final String BRAVE = "com.brave.browser";
    private final Handler handler = new Handler(Looper.getMainLooper());
    private String front = "";
    private boolean whatsappPhoto;
    private final java.util.Set<String> camerasInUse = new java.util.HashSet<>();
    private final CameraManager.AvailabilityCallback cameras = new CameraManager.AvailabilityCallback() {
        @Override public void onCameraUnavailable(String id) { camerasInUse.add(id); colour(); }
        @Override public void onCameraAvailable(String id) { camerasInUse.remove(id); colour(); }
    };
    private boolean instagram, wasZen, wasCalm;
    private long since;

    private final BroadcastReceiver screen = new BroadcastReceiver() {
        @Override public void onReceive(Context c, Intent i) {
            if (Intent.ACTION_SCREEN_OFF.equals(i.getAction())) {
                setInstagram(false);
                // This can arrive after Claude is already on its way up; don't push it aside.
                if (SystemClock.elapsedRealtime() < ignoreUntil) return;
                voiceWanted = false;
                showLock();
                goHome();
            } else if (Intent.ACTION_USER_PRESENT.equals(i.getAction())) {
                if (voiceWanted) { voiceWanted = false; startVoice(); }
                check();
            } else if (AudioManager.RINGER_MODE_CHANGED_ACTION.equals(i.getAction()) && !isInitialStickyBroadcast()) {
                // Sliding from ring to silent passes through vibrate; wait for it to settle.
                handler.removeCallbacks(slider);
                handler.postDelayed(slider, 400);
            }
        }
    };
    /**
     * Apps can't see the power button, only the display, which follows it steadily: off shows about 0.13 s after the press,
     * on up to 0.35 s after. So these limits mean two presses within roughly 0.3 s. Half a second apart is somebody
     * changing their mind, not a double press. (The SCREEN_OFF broadcast can't be used: it can be 1 s late.)
     */
    private static final long ON_OFF_MS = 400, OFF_ON_MS = 400;
    private long switchedAt, ignoreUntil;
    private boolean voiceWanted, lit = true;
    private final DisplayManager.DisplayListener display = new DisplayManager.DisplayListener() {
        @Override public void onDisplayAdded(int id) { }
        @Override public void onDisplayRemoved(int id) { }
        @Override public void onDisplayChanged(int id) {
            if (id != Display.DEFAULT_DISPLAY) return;
            boolean on = getSystemService(DisplayManager.class).getDisplay(id).getState() == Display.STATE_ON;
            if (on == lit) return;
            lit = on;
            if (on) handler.postDelayed(GuardService.this::takeBackHome, 500); // Plain may have restarted while the screen was off.
            switched(on);
        }
    };

    private void switched(boolean on) {
        long now = SystemClock.elapsedRealtime(), gap = now - switchedAt;
        boolean ours = now < ignoreUntil, twice = !ours && switchedAt != 0 && gap <= (on ? OFF_ON_MS : ON_OFF_MS);
        switchedAt = ours || twice ? 0 : now;
        android.util.Log.i("Plain", "display " + (on ? "on" : "off") + " after " + gap + (twice ? " double press" : ""));
        if (!twice || getSystemService(AudioManager.class).getMode() != AudioManager.MODE_NORMAL) return;
        ignoreUntil = now + 2000; // The wake-up below is ours, not a press.
        // Pressed twice from a dark screen, the phone has just gone back to sleep, so wake it.
        getSystemService(PowerManager.class).newWakeLock(PowerManager.SCREEN_BRIGHT_WAKE_LOCK | PowerManager.ACQUIRE_CAUSES_WAKEUP, "plain:voice").acquire(3000);
        handler.postDelayed(() -> {
            if (!getSystemService(KeyguardManager.class).isKeyguardLocked()) { startVoice(); return; }
            voiceWanted = true;
            startActivity(new Intent(this, LockActivity.class).putExtra("unlock", true).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
        }, 400);
    }

    /** Claude's own "Start voice" shortcut. Android lets the default home app launch it. */
    private void startVoice() {
        try {
            getSystemService(LauncherApps.class).startShortcut("com.anthropic.claude", "quick_action_voice", null, null, android.os.Process.myUserHandle());
        } catch (ActivityNotFoundException | IllegalStateException | SecurityException e) {
            android.util.Log.w("Plain", "voice", e);
            Intent claude = getPackageManager().getLaunchIntentForPackage("com.anthropic.claude");
            if (claude != null) startActivity(claude);
            Toast.makeText(this, "Couldn't start Claude voice", Toast.LENGTH_SHORT).show();
        }
    }
    private final SensorEventListener walk = new SensorEventListener() {
        @Override public void onAccuracyChanged(Sensor s, int a) { }
        @Override public void onSensorChanged(SensorEvent e) {
            Steps s = Store.steps(GuardService.this);
            boolean had = s.earned(Store.today());
            s.read(Store.today(), (long) e.values[0]);
            Store.save(GuardService.this, s);
            android.util.Log.i("Plain", "steps today " + s.on(Store.today()));
            if (!had && s.earned(Store.today())) Toast.makeText(GuardService.this, Steps.GOAL + " steps! 15 more Instagram minutes today", Toast.LENGTH_LONG).show();
        }
    };
    private final Runnable slider = this::sliderMoved;
    private static final String ZEN = "com.oneplus.brickmode";
    private static final String ZEN_TIME = "60 minutes";
    private int zenTries;
    private boolean zenPressed;
    /** Presses Zen Mode's own start button, only after a slide to the top, and not if you slid back. */
    /** True from the start of a Zen session, so the screen is switched off once and you can still wake it. */
    private boolean zenSession;
    private final Runnable zenDark = () -> {
        AccessibilityNodeInfo root = getRootInActiveWindow();
        if (zenSession && root != null && ZEN.contentEquals(String.valueOf(root.getPackageName()))
                && getSystemService(AudioManager.class).getMode() == AudioManager.MODE_NORMAL) performGlobalAction(GLOBAL_ACTION_LOCK_SCREEN);
    };
    private void zenScreen(String screen) {
        if (!screen.startsWith(ZEN + ".activity.")) return; // Its pop-ups aren't a change of screen.
        boolean session = screen.contains("InBreathMode");
        if (session == zenSession) return;
        zenSession = session;
        handler.removeCallbacks(zenDark);
        // Zen counts down 7 seconds in which you can still cancel; go dark once it has really locked.
        if (session) handler.postDelayed(zenDark, 8000);
    }
    private final Runnable startZen = new Runnable() {
        @Override public void run() {
            if (!Store.zen(GuardService.this)) return;
            AccessibilityNodeInfo root = getRootInActiveWindow();
            if (root != null && ZEN.contentEquals(String.valueOf(root.getPackageName()))) {
                // One step per pass: open the time menu, pick the time, then start. Never starts on any other time.
                AccessibilityNodeInfo go = null, wanted = null, other = null;
                for (AccessibilityNodeInfo n : root.findAccessibilityNodeInfosByText("s Go")) go = n;
                for (AccessibilityNodeInfo n : root.findAccessibilityNodeInfosByText("minute")) {
                    if (ZEN_TIME.contentEquals(n.getText() == null ? "" : n.getText())) wanted = n; else if (n.getText() != null) other = n;
                }
                if (zenPressed) {
                    // Zen Mode may show its rules page before starting; its OK is the last step.
                    for (AccessibilityNodeInfo n : root.findAccessibilityNodeInfosByText("OK"))
                        if ("OK".contentEquals(n.getText() == null ? "" : n.getText()) && press(n)) return;
                }
                if (go != null && wanted != null) zenPressed = press(go);
                else if (!zenPressed && go != null && other != null) press(other);
                else if (!zenPressed && wanted != null) press(wanted);
            }
            if (++zenTries < 14) handler.postDelayed(this, 600);
            else if (!zenPressed) Toast.makeText(GuardService.this, "Zen Mode didn't start", Toast.LENGTH_LONG).show();
        }
    };
    private final Runnable tick = new Runnable() {
        @Override public void run() { count(); check(); enforce(); if (instagram) handler.postDelayed(this, 5000); }
    };

    @Override protected void onServiceConnected() {
        running = this;
        Store.migrate(this);
        IntentFilter f = new IntentFilter(Intent.ACTION_SCREEN_OFF);
        f.addAction(Intent.ACTION_USER_PRESENT);
        f.addAction(AudioManager.RINGER_MODE_CHANGED_ACTION);
        wasZen = Store.zen(this);
        wasCalm = Store.calm(this);
        registerReceiver(screen, f);
        SensorManager sensors = getSystemService(SensorManager.class);
        Sensor counter = sensors.getDefaultSensor(Sensor.TYPE_STEP_COUNTER);
        if (counter != null) sensors.registerListener(walk, counter, SensorManager.SENSOR_DELAY_NORMAL, 30_000_000);
        lit = getSystemService(DisplayManager.class).getDisplay(Display.DEFAULT_DISPLAY).getState() == Display.STATE_ON;
        getSystemService(DisplayManager.class).registerDisplayListener(display, handler);
        Store.repair(this);
        for (String key : new String[]{android.provider.Settings.Global.AUTO_TIME, android.provider.Settings.Global.AUTO_TIME_ZONE})
            getContentResolver().registerContentObserver(android.provider.Settings.Global.getUriFor(key), false, repair);
        colour();
        handler.postDelayed(this::takeBackHome, 700);
        getSystemService(CameraManager.class).registerAvailabilityCallback(cameras, handler);
    }

    private static final String CLOCK = "com.oneplus.deskclock";
    private Runnable alarmStep;

    /** The Clock app ignores Android's "turn off" request, so open its alarm page, flip that alarm's own switch and come back. */
    void setAlarm(String time, boolean on) {
        if (alarmStep != null || time == null || time.isEmpty()) return;
        try { startActivity(new Intent(android.provider.AlarmClock.ACTION_SHOW_ALARMS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)); }
        catch (ActivityNotFoundException | SecurityException e) { Toast.makeText(this, "Can't open the alarms", Toast.LENGTH_SHORT).show(); return; }
        alarmStep = new Runnable() {
            private int tries;
            private boolean pressed;
            @Override public void run() {
                AccessibilityNodeInfo sw = alarmSwitch(time, pressed ? null : !on);
                if (sw != null && sw.isChecked() == on) {
                    SharedPreferences.Editor e = Store.prefs(GuardService.this).edit();
                    (on ? e.remove("alarmOff") : e.putString("alarmOff", time)).apply();
                    alarmStep = null;
                    showHome();
                    return;
                }
                if (sw != null && !pressed) pressed = sw.performAction(AccessibilityNodeInfo.ACTION_CLICK);
                if (++tries < 20) { handler.postDelayed(this, 250); return; }
                // Left on the alarm page on purpose, so the real state is in front of you.
                alarmStep = null;
                if (on) Store.prefs(GuardService.this).edit().remove("alarmOff").apply(); // It may have been deleted there.
                Toast.makeText(GuardService.this, "Couldn't switch the " + time + " alarm. Please do it here.", Toast.LENGTH_LONG).show();
            }
        };
        handler.postDelayed(alarmStep, 400);
    }

    /** The switch of the alarm at this time; with two at the same time, the one in the given state if there is one. */
    private AccessibilityNodeInfo alarmSwitch(String time, Boolean state) {
        AccessibilityNodeInfo root = getRootInActiveWindow(), hit = null;
        if (root == null || !CLOCK.contentEquals(String.valueOf(root.getPackageName()))) return null;
        for (AccessibilityNodeInfo n : root.findAccessibilityNodeInfosByViewId(CLOCK + ":id/digital_clock")) {
            if (n.getText() == null || !time.equals(n.getText().toString().trim())) continue;
            for (AccessibilityNodeInfo p = n.getParent(); p != null; p = p.getParent()) {
                List<AccessibilityNodeInfo> s = p.findAccessibilityNodeInfosByViewId(CLOCK + ":id/onoff");
                if (s.isEmpty()) continue;
                if (s.size() == 1) { if (state != null && s.get(0).isChecked() == state) return s.get(0); if (hit == null) hit = s.get(0); }
                break;
            }
        }
        return hit;
    }

    /** When Plain restarts, Android shows OnePlus's launcher in its place. Step back in front of it. */
    private void takeBackHome() {
        AccessibilityNodeInfo root = getRootInActiveWindow();
        if (root != null && "com.android.launcher".contentEquals(String.valueOf(root.getPackageName()))) showHome();
    }

    @Override public boolean onUnbind(Intent i) {
        setInstagram(false);
        Context app = getApplicationContext();
        handler.postDelayed(() -> Store.repair(app), 1500); // If it was switched off in Settings.
        if (running == this) { running = null; unregisterReceiver(screen); getContentResolver().unregisterContentObserver(repair); getSystemService(SensorManager.class).unregisterListener(walk); getSystemService(DisplayManager.class).unregisterDisplayListener(display); getSystemService(CameraManager.class).unregisterAvailabilityCallback(cameras); }
        return super.onUnbind(i);
    }

    @Override public void onAccessibilityEvent(AccessibilityEvent e) {
        // WhatsApp closes the camera before showing the photo you just took, so go by its screen there.
        if (e.getEventType() == AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED && "com.whatsapp".contentEquals(String.valueOf(e.getPackageName()))) {
            String screen = String.valueOf(e.getClassName()).toLowerCase(java.util.Locale.ROOT);
            if (screen.startsWith("com.whatsapp")) {
                whatsappPhoto = screen.contains("camera") || screen.contains("composer");
                if (front.equals("com.whatsapp")) colour();
            }
        }
        if (e.getEventType() == AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED && ZEN.contentEquals(String.valueOf(e.getPackageName())))
            zenScreen(String.valueOf(e.getClassName()));
        if (e.getEventType() == AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED && SETTINGS.contentEquals(String.valueOf(e.getPackageName()))) {
            String screen = String.valueOf(e.getClassName());
            if (screen.startsWith("com.")) adminPage = screen.contains("DeviceAdmin"); // Not its pop-ups, which are android.*
        }
        if (GUARDED.contains(String.valueOf(e.getPackageName()))) keepOut();
        // Page changes only matter in browsers; everywhere else just follow app switches.
        if (e.getEventType() == AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED || BROWSERS.contains(String.valueOf(e.getPackageName()))) check();
    }

    private void check() {
        AccessibilityNodeInfo root = getRootInActiveWindow();
        if (root == null || root.getPackageName() == null) return;
        String pkg = root.getPackageName().toString();
        // Shade, volume panel, keyboards and system pop-ups sit on top of an app; they are not a switch.
        if (pkg.equals("com.android.systemui") || pkg.equals("android") || pkg.contains("inputmethod")) return;
        if (!pkg.equals(front)) {
            front = pkg;
            colour();
        }
        if (pkg.equals("com.android.launcher") && !zenSession && Store.locked(this) && !getSystemService(android.app.role.RoleManager.class).isRoleHeld(android.app.role.RoleManager.ROLE_HOME)) showHome();
        setInstagram(pkg.equals(Store.INSTAGRAM) || BROWSERS.contains(pkg) && onInstagramSite(pkg, root) || instagramBeside());
        enforce();
    }

    /** Colour for the chosen apps, and for any app while it has the camera open (video calls, scanning to pay). */
    void colour() {
        if (CalmActivity.showing != null) { Store.colour(this, true); return; }
        if (front.isEmpty()) return;
        // On Plain's own screens the camera is only ever face unlock.
        boolean camera = !camerasInUse.isEmpty() && !front.equals(getPackageName());
        boolean photo = whatsappPhoto && front.equals("com.whatsapp");
        Store.colour(this, camera || photo || Store.wantsColour(this, front));
    }

    private static boolean press(AccessibilityNodeInfo n) {
        for (; n != null; n = n.getParent()) if (n.isClickable()) return n.performAction(AccessibilityNodeInfo.ACTION_CLICK);
        return false;
    }

    private void sliderMoved() {
        boolean zen = Store.zen(this);
        handler.removeCallbacks(startZen);
        colour();
        check();
        if (zen && !wasZen && getSystemService(PowerManager.class).isInteractive() && !getSystemService(KeyguardManager.class).isKeyguardLocked()
                && getSystemService(AudioManager.class).getMode() == AudioManager.MODE_NORMAL) { openZen(this); zenTries = 0; zenPressed = false; handler.postDelayed(startZen, 2000); }
        wasZen = zen;
        boolean calm = Store.calm(this);
        if (!calm && CalmActivity.showing != null) CalmActivity.showing.finish();
        if (calm && !wasCalm && getSystemService(PowerManager.class).isInteractive() && !getSystemService(KeyguardManager.class).isKeyguardLocked()
                && getSystemService(AudioManager.class).getMode() == AudioManager.MODE_NORMAL)
            startActivity(new Intent(this, CalmActivity.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
        wasCalm = calm;
    }

    /** Opens OnePlus Zen Mode ready to go. The lock itself is Zen Mode's; startZen presses its button. */
    static void openZen(Context c) {
        try {
            c.startActivity(new Intent().setClassName("com.oneplus.brickmode", "com.oneplus.brickmode.activity.MainControlActivity")
                // Otherwise it reopens on whatever page was last left open, with no start button.
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK));
        } catch (ActivityNotFoundException | SecurityException e) { Toast.makeText(c, "Zen Mode isn't available", Toast.LENGTH_SHORT).show(); }
    }

    /** Browsers that share Chrome's address bar. */
    private static final Set<String> BROWSERS = Set.of(BRAVE, "com.android.chrome", "com.chrome.beta", "com.microsoft.emmx", "com.vivaldi.browser", "com.kiwibrowser.browser");
    private static final String SETTINGS = "com.android.settings", INSTALLER = "com.google.android.packageinstaller", ROLES = "com.google.android.permissioncontroller";
    private static final Set<String> GUARDED = Set.of(SETTINGS, INSTALLER, ROLES);

    /** Split screen or a floating window: Instagram counts even while you are touching the other app. */
    private boolean instagramBeside() {
        List<AccessibilityWindowInfo> apps = new ArrayList<>();
        for (AccessibilityWindowInfo w : getWindows()) if (w.getType() == AccessibilityWindowInfo.TYPE_APPLICATION) apps.add(w);
        if (apps.size() < 2) return false;
        for (AccessibilityWindowInfo w : apps) {
            AccessibilityNodeInfo root = w.getRoot();
            if (root != null && Store.INSTAGRAM.contentEquals(String.valueOf(root.getPackageName()))) return true;
        }
        return false;
    }

    private static int exactly(AccessibilityNodeInfo root, String text) {
        int n = 0;
        for (AccessibilityNodeInfo i : root.findAccessibilityNodeInfosByText(text)) if (i.getText() != null && text.contentEquals(i.getText())) n++;
        return n;
    }
    /** The few system pages that could switch Plain off or remove it. Told apart by structure, not wording, so any language works. */
    private boolean tampering() {
        AccessibilityNodeInfo root = getRootInActiveWindow();
        if (root == null) return false;
        switch (String.valueOf(root.getPackageName())) {
            case SETTINGS:
                if (adminPage || !root.findAccessibilityNodeInfosByViewId(SETTINGS + ":id/active_state").isEmpty()
                        || !root.findAccessibilityNodeInfosByViewId(SETTINGS + ":id/admin_name").isEmpty()) return true;
                // Plain's own app info page.
                if (!root.findAccessibilityNodeInfosByViewId(SETTINGS + ":id/middle_button").isEmpty())
                    for (AccessibilityNodeInfo n : root.findAccessibilityNodeInfosByViewId(SETTINGS + ":id/app_name")) if ("Plain".contentEquals(String.valueOf(n.getText()))) return true;
                // Its accessibility page says the name twice, the list of services only once.
                return exactly(root, LABEL) > 1;
            case INSTALLER: return exactly(root, "Plain") > 0;
            case ROLES: // Choosing the home app.
                if (exactly(root, "Plain") == 0) return false;
                for (AccessibilityNodeInfo n : root.findAccessibilityNodeInfosByViewId("android:id/checkbox")) if ("android.widget.RadioButton".contentEquals(String.valueOf(n.getClassName()))) return true;
                return false;
            default: return false;
        }
    }
    private static final String LABEL = "Plain: colour and Instagram limit"; // As in the manifest.
    private boolean adminPage; // The list of phone admin apps, where Plain's uninstall protection could be removed.
    private long keptOutAt;
    private void keepOut() {
        if (SystemClock.elapsedRealtime() - keptOutAt < 700 || !Store.locked(this) || !tampering()) return;
        keptOutAt = SystemClock.elapsedRealtime();
        // Back first, so the rest of Settings stays usable; home if that wasn't enough.
        performGlobalAction(GLOBAL_ACTION_BACK);
        Toast.makeText(this, "Strict mode is on", Toast.LENGTH_SHORT).show();
        handler.postDelayed(() -> { if (Store.locked(this) && tampering()) performGlobalAction(GLOBAL_ACTION_HOME); }, 750);
    }
    private final android.database.ContentObserver repair = new android.database.ContentObserver(handler) {
        @Override public void onChange(boolean self) { Store.repair(GuardService.this); }
    };

    private static boolean onInstagramSite(String browser, AccessibilityNodeInfo root) {
        List<AccessibilityNodeInfo> bar = root.findAccessibilityNodeInfosByViewId(browser + ":id/url_bar");
        if (bar.isEmpty()) return false;
        AccessibilityNodeInfo n = bar.get(0);
        return !n.isFocused() && n.getText() != null && Limit.isInstagramUrl(n.getText().toString());
    }

    private void setInstagram(boolean now) {
        if (now == instagram) return;
        if (instagram) count();
        instagram = now;
        since = SystemClock.elapsedRealtime();
        handler.removeCallbacks(tick);
        if (now) handler.postDelayed(tick, 5000);
    }

    private void count() {
        if (!instagram) return;
        long now = SystemClock.elapsedRealtime();
        int s = (int) ((now - since) / 1000);
        since += s * 1000L;
        Limit l = Store.limit(this);
        l.add(Store.today(), s);
        Store.save(this, l);
    }

    private void enforce() {
        if (!instagram || !Store.limit(this).over(Store.today())) return;
        setInstagram(false);
        String browser = front;
        boolean website = BROWSERS.contains(browser);
        front = "";
        if (website) {
            // Going home would leave Instagram as Brave's open tab and shut you out of the whole browser.
            try { startActivity(new Intent(Intent.ACTION_VIEW, android.net.Uri.parse("about:blank"))
                .setClassName(browser, "com.google.android.apps.chrome.Main").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)); }
            catch (ActivityNotFoundException | SecurityException e) { performGlobalAction(GLOBAL_ACTION_HOME); }
        } else performGlobalAction(GLOBAL_ACTION_HOME);
        Toast.makeText(this, Store.instagramDone(this), Toast.LENGTH_LONG).show();
    }

    /** With no lock on the phone, the power button always wakes to the home screen. Calls stay where they are. */
    private void goHome() {
        if (getSystemService(KeyguardManager.class).isDeviceSecure() || getSystemService(AudioManager.class).getMode() != AudioManager.MODE_NORMAL) return;
        showHome();
    }

    private void showHome() {
        startActivity(new Intent(this, HomeActivity.class).setAction(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_NO_ANIMATION));
    }

    private void showLock() {
        if (!Store.prefs(this).getBoolean("lock", false)) return;
        if (!getSystemService(KeyguardManager.class).isDeviceSecure()) return;
        // Never get in the way of a call.
        if (getSystemService(AudioManager.class).getMode() != AudioManager.MODE_NORMAL) return;
        startActivity(new Intent(this, LockActivity.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_NO_ANIMATION));
    }

    @Override public void onInterrupt() { }
}
