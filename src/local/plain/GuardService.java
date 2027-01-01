package local.plain;

import android.accessibilityservice.*;
import android.app.KeyguardManager;
import android.content.*;
import android.content.pm.PackageManager;
import android.hardware.*;
import android.hardware.camera2.CameraManager;
import android.hardware.display.DisplayManager;
import android.media.AudioManager;
import android.net.Uri;
import android.os.*;
import android.provider.Settings;
import android.view.*;
import android.view.accessibility.*;
import java.util.*;
import local.plain.rules.*;

/** Listens to the buttons and follows the app in front: runs your actions, switches colour, counts limits and shows the lock screen. */
public class GuardService extends AccessibilityService {
    static GuardService running;
    final OnePlus oneplus = new OnePlus(this);
    private final Fence fence = new Fence(this);
    private final Handler handler = new Handler(Looper.getMainLooper());
    private String front = "";

    @Override protected void onServiceConnected() {
        running = this;
        Migrate.run(this);
        sound = sound();
        IntentFilter f = new IntentFilter(Intent.ACTION_SCREEN_OFF);
        f.addAction(Intent.ACTION_USER_PRESENT);
        f.addAction(AudioManager.RINGER_MODE_CHANGED_ACTION);
        registerReceiver(phone, f);
        lit = screenOn();
        getSystemService(DisplayManager.class).registerDisplayListener(display, handler);
        getSystemService(CameraManager.class).registerAvailabilityCallback(cameras, handler);
        Store.repair(this);
        for (String key : new String[]{Settings.Global.AUTO_TIME, Settings.Global.AUTO_TIME_ZONE})
            getContentResolver().registerContentObserver(Settings.Global.getUriFor(key), false, repair);
        settingsChanged();
        handler.postDelayed(this::takeBackHome, 700);
    }

    @Override public boolean onUnbind(Intent i) {
        watch(Set.of());
        Context app = getApplicationContext();
        handler.postDelayed(() -> Store.repair(app), 1500); // If it was switched off in Settings.
        if (running == this) {
            running = null;
            unregisterReceiver(phone);
            getContentResolver().unregisterContentObserver(repair);
            getSystemService(SensorManager.class).unregisterListener(walk);
            getSystemService(DisplayManager.class).unregisterDisplayListener(display);
            getSystemService(CameraManager.class).unregisterAvailabilityCallback(cameras);
        }
        return super.onUnbind(i);
    }
    @Override public void onInterrupt() { }

    private final android.database.ContentObserver repair = new android.database.ContentObserver(handler) {
        @Override public void onChange(boolean self) { Store.repair(GuardService.this); }
    };

    /** Asks Android for no more than the choices made in settings need. */
    void settingsChanged() {
        limits = Store.limits(this);
        launchers = Apps.launchers(this);
        volumeUp.map(mapped("volUp"), mapped("volUp2"), mapped("volUpHold"));
        volumeDown.map(mapped("volDown"), mapped("volDown2"), mapped("volDownHold"));
        boolean sites = false;
        for (String app : limits.keySet()) sites |= !Sites.of(app).isEmpty();
        AccessibilityServiceInfo i = getServiceInfo();
        if (i != null) {
            i.flags = volumeUp.mapped() || volumeDown.mapped() ? i.flags | AccessibilityServiceInfo.FLAG_REQUEST_FILTER_KEY_EVENTS : i.flags & ~AccessibilityServiceInfo.FLAG_REQUEST_FILTER_KEY_EVENTS;
            // Changes inside a page only matter for websites with a limit and for Strict mode.
            i.eventTypes = AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED | (sites || Store.locked(this) ? AccessibilityEvent.TYPE_WINDOW_CONTENT_CHANGED : 0);
            setServiceInfo(i);
        }
        boolean steps = (Store.walking(this) || Store.get(this, "showSteps", false)) && checkSelfPermission("android.permission.ACTIVITY_RECOGNITION") == PackageManager.PERMISSION_GRANTED;
        if (steps != walking) {
            SensorManager m = getSystemService(SensorManager.class);
            Sensor counter = m.getDefaultSensor(Sensor.TYPE_STEP_COUNTER);
            walking = steps && counter != null && m.registerListener(walk, counter, SensorManager.SENSOR_DELAY_NORMAL, 30_000_000);
            if (!steps) m.unregisterListener(walk);
        }
        colour();
    }
    private boolean mapped(String id) { return Triggers.mapped(this, id); }

    // Running an action from a button

    boolean onCall() { return getSystemService(AudioManager.class).getMode() != AudioManager.MODE_NORMAL; }
    private boolean locked() { return getSystemService(KeyguardManager.class).isKeyguardLocked(); }

    private String wanted = "";
    void afterUnlock(String spec) { wanted = spec; }
    /** Does it now, or as soon as the phone is unlocked if it needs that. */
    void press(String spec) {
        if (!locked() || Actions.worksLocked(spec)) { Actions.run(this, spec); return; }
        afterUnlock(spec);
        startActivity(new Intent(this, LockActivity.class).putExtra("unlock", true).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
    }

    // Volume buttons. Android only passes these on while the screen is on.

    private final Keys volumeUp = new Keys(what -> volume(what, "volUp", AudioManager.ADJUST_RAISE)), volumeDown = new Keys(what -> volume(what, "volDown", AudioManager.ADJUST_LOWER));
    private final Set<Integer> taken = new HashSet<>();
    private final Runnable keyUp = () -> tick(volumeUp, true), keyDown = () -> tick(volumeDown, false);

    private void volume(int what, String id, int way) {
        if (what == Keys.STEP) { getSystemService(AudioManager.class).adjustSuggestedStreamVolume(way, AudioManager.USE_DEFAULT_STREAM_TYPE, AudioManager.FLAG_SHOW_UI); return; }
        if (what == Keys.HOLD) getSystemService(Vibrator.class).vibrate(VibrationEffect.createPredefined(VibrationEffect.EFFECT_CLICK));
        press(Triggers.get(this, id + (what == Keys.TWICE ? "2" : what == Keys.HOLD ? "Hold" : "")));
    }
    @Override protected boolean onKeyEvent(KeyEvent e) {
        boolean up = e.getKeyCode() == KeyEvent.KEYCODE_VOLUME_UP;
        if (!up && e.getKeyCode() != KeyEvent.KEYCODE_VOLUME_DOWN) return false;
        Keys k = up ? volumeUp : volumeDown;
        if (e.getAction() == KeyEvent.ACTION_DOWN) {
            if (e.getRepeatCount() > 0) return taken.contains(e.getKeyCode());
            // Calls and alarms need the real buttons, and in a camera they take the picture.
            if (!k.mapped() || onCall() || !camerasInUse.isEmpty() || TimerActivity.ringing) return false;
            taken.add(e.getKeyCode());
            k.down(e.getEventTime());
        } else {
            if (!taken.remove(e.getKeyCode())) return false;
            k.up(e.getEventTime());
        }
        plan(k, up);
        return true;
    }
    private void tick(Keys k, boolean up) { k.tick(SystemClock.uptimeMillis()); plan(k, up); }
    private void plan(Keys k, boolean up) {
        handler.removeCallbacks(up ? keyUp : keyDown);
        if (k.next() >= 0) handler.postAtTime(up ? keyUp : keyDown, k.next());
    }

    // Power button

    /**
     * Apps can't see the power button, only the display, which follows it steadily: on a OnePlus 7T, off shows about 0.13 s after
     * the press and on up to 0.35 s after. So these limits mean two presses within roughly 0.3 s. Half a second apart is somebody
     * changing their mind, not a double press. (The SCREEN_OFF broadcast can't be used: it can be 1 s late.)
     */
    private static final long TWICE_MS = 400;
    private long switchedAt, ignoreUntil;
    private boolean lit = true;
    private boolean screenOn() { Display d = getSystemService(DisplayManager.class).getDisplay(Display.DEFAULT_DISPLAY); return d != null && d.getState() == Display.STATE_ON; }
    private final DisplayManager.DisplayListener display = new DisplayManager.DisplayListener() {
        @Override public void onDisplayAdded(int id) { }
        @Override public void onDisplayRemoved(int id) { }
        @Override public void onDisplayChanged(int id) {
            if (id != Display.DEFAULT_DISPLAY) return;
            boolean on = screenOn();
            if (on == lit) return;
            lit = on;
            if (on) handler.postDelayed(GuardService.this::takeBackHome, 500); // Plain may have restarted while the screen was off.
            switched();
        }
    };
    private void switched() {
        long now = SystemClock.elapsedRealtime(), gap = now - switchedAt;
        boolean ours = now < ignoreUntil, twice = !ours && switchedAt != 0 && gap <= TWICE_MS;
        switchedAt = ours || twice ? 0 : now;
        String spec = Triggers.get(this, "power2");
        if (!twice || spec.isEmpty() || spec.equals("none") || onCall()) return;
        ignoreUntil = now + 2000; // The wake-up below is ours, not a press.
        // Pressed twice from a dark screen, the phone has just gone back to sleep, so wake it.
        getSystemService(PowerManager.class).newWakeLock(PowerManager.SCREEN_BRIGHT_WAKE_LOCK | PowerManager.ACQUIRE_CAUSES_WAKEUP, "plain:power").acquire(3000);
        handler.postDelayed(() -> press(spec), 400);
    }

    // Screen off, unlock, and the sound switch

    private final BroadcastReceiver phone = new BroadcastReceiver() {
        @Override public void onReceive(Context c, Intent i) {
            if (Intent.ACTION_SCREEN_OFF.equals(i.getAction())) {
                watch(Set.of());
                // This can arrive after your double-press action is already on its way up; don't push it aside.
                if (SystemClock.elapsedRealtime() < ignoreUntil) return;
                wanted = "";
                Grey.forNow = false;
                if (onCall()) return;
                if (Store.get(c, "wakeHome", false)) showHome();
                if (Store.get(c, "lock", false) && getSystemService(KeyguardManager.class).isDeviceSecure())
                    startActivity(new Intent(c, LockActivity.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_NO_ANIMATION));
            } else if (Intent.ACTION_USER_PRESENT.equals(i.getAction())) {
                String spec = wanted;
                wanted = "";
                if (!spec.isEmpty()) Actions.run(GuardService.this, spec);
                check();
            } else if (!isInitialStickyBroadcast()) {
                // An alert slider going from ring to silent passes through vibrate; wait for it to settle.
                handler.removeCallbacks(soundMoved);
                handler.postDelayed(soundMoved, 400);
            }
        }
    };
    private String sound = "";
    private String sound() {
        switch (getSystemService(AudioManager.class).getRingerMode()) { case AudioManager.RINGER_MODE_SILENT: return "silent"; case AudioManager.RINGER_MODE_VIBRATE: return "vibrate"; default: return "ring"; }
    }
    private final Runnable soundMoved = () -> {
        String now = sound();
        if (now.equals(sound)) return;
        sound = now;
        oneplus.cancelZen();
        if (CalmActivity.showing != null) CalmActivity.showing.finish();
        String spec = Triggers.get(this, now);
        if (!getSystemService(PowerManager.class).isInteractive() || onCall() || locked() && !Actions.worksLocked(spec)) return;
        Actions.run(this, spec);
    };

    void showHome() { startActivity(HomeActivity.intent(this).putExtra("show", "")); }

    private Set<String> launchers = Set.of();
    /** When Plain restarts, Android shows the phone's own launcher in its place. Step back in front of it. */
    private void takeBackHome() {
        AccessibilityNodeInfo root = getRootInActiveWindow();
        if (root != null && launchers.contains(String.valueOf(root.getPackageName())) && HomeActivity.isHome(this)) showHome();
    }

    // The app in front

    /** Browsers and the id of their address bar. */
    private static final Map<String, String> BROWSERS = Map.of("com.brave.browser", "url_bar", "com.android.chrome", "url_bar", "com.chrome.beta", "url_bar", "com.microsoft.emmx", "url_bar",
        "com.vivaldi.browser", "url_bar", "com.kiwibrowser.browser", "url_bar", "com.sec.android.app.sbrowser", "location_bar_edit_text", "org.mozilla.firefox", "mozac_browser_toolbar_url_view");

    @Override public void onAccessibilityEvent(AccessibilityEvent e) {
        String pkg = String.valueOf(e.getPackageName()), screen = String.valueOf(e.getClassName());
        boolean moved = e.getEventType() == AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED;
        // WhatsApp closes the camera before showing the photo you just took, so go by its screen there.
        if (moved && pkg.equals("com.whatsapp") && screen.startsWith("com.whatsapp")) {
            String s = screen.toLowerCase(Locale.ROOT);
            whatsappPhoto = s.contains("camera") || s.contains("composer");
            if (front.equals(pkg)) colour();
        }
        if (moved && pkg.equals(OnePlus.ZEN)) oneplus.screen(screen);
        fence.see(e);
        // Page changes only matter in browsers; everywhere else just follow app switches.
        if (moved || BROWSERS.containsKey(pkg)) check();
    }

    private void check() {
        AccessibilityNodeInfo root = getRootInActiveWindow();
        if (root == null || root.getPackageName() == null) return;
        String pkg = root.getPackageName().toString();
        // Shade, volume panel, keyboards and system pop-ups sit on top of an app; they are not a switch.
        if (pkg.equals("com.android.systemui") || pkg.equals("android") || pkg.contains("inputmethod")) return;
        if (!pkg.equals(front)) { front = pkg; colour(); }
        if (launchers.contains(pkg) && !oneplus.inZen() && Store.locked(this) && !HomeActivity.isHome(this)) showHome();
        if (!limits.isEmpty() || !watching.isEmpty()) watch(limitedNow(pkg, root));
        enforce();
    }

    // Colour

    private boolean whatsappPhoto;
    private final Set<String> camerasInUse = new HashSet<>();
    private final CameraManager.AvailabilityCallback cameras = new CameraManager.AvailabilityCallback() {
        @Override public void onCameraUnavailable(String id) { camerasInUse.add(id); colour(); }
        @Override public void onCameraAvailable(String id) { camerasInUse.remove(id); colour(); }
    };
    void colourForNow() {
        if (!Grey.forNow && Store.locked(this)) { Actions.say(this, "Strict mode is on, so no extra colour"); return; }
        Grey.forNow = !Grey.forNow;
        colour();
        Actions.say(this, Grey.forNow ? "Colour until the screen goes off" : "Back to black and white");
    }
    /** Colour for the chosen apps, and for any app while it has the camera open (video calls, scanning to pay). */
    void colour() {
        if (!Grey.on(this)) return;
        if (CalmActivity.showing != null) { Grey.colour(this, true); return; }
        if (front.isEmpty()) return;
        // On Plain's own screens the camera is only ever face unlock.
        if (front.equals(getPackageName())) { Grey.home(this); return; }
        boolean camera = Store.get(this, "greyCamera", true) && (!camerasInUse.isEmpty() || whatsappPhoto && front.equals("com.whatsapp"));
        Grey.colour(this, camera || Grey.wants(this, front));
    }

    // Daily limits

    private Map<String, Integer> limits = Map.of();
    private Set<String> watching = Set.of();
    private long since;
    private final Runnable tick = new Runnable() {
        @Override public void run() { count(); check(); if (!watching.isEmpty()) handler.postDelayed(this, 5000); }
    };

    /** The limited apps on screen: in front, as a website, or beside another app. */
    private Set<String> limitedNow(String pkg, AccessibilityNodeInfo root) {
        Set<String> s = new HashSet<>();
        if (limits.containsKey(pkg)) s.add(pkg);
        if (BROWSERS.containsKey(pkg)) {
            List<AccessibilityNodeInfo> bar = root.findAccessibilityNodeInfosByViewId(pkg + ":id/" + BROWSERS.get(pkg));
            if (!bar.isEmpty() && !bar.get(0).isFocused() && bar.get(0).getText() != null)
                for (String app : limits.keySet()) if (Sites.match(app, bar.get(0).getText().toString())) s.add(app);
        }
        List<AccessibilityWindowInfo> apps = new ArrayList<>();
        for (AccessibilityWindowInfo w : getWindows()) if (w.getType() == AccessibilityWindowInfo.TYPE_APPLICATION) apps.add(w);
        if (apps.size() > 1) for (AccessibilityWindowInfo w : apps) {
            AccessibilityNodeInfo r = w.getRoot();
            if (r != null && limits.containsKey(String.valueOf(r.getPackageName()))) s.add(r.getPackageName().toString());
        }
        return s;
    }
    private void watch(Set<String> now) {
        if (now.equals(watching)) return;
        count();
        watching = now;
        since = SystemClock.elapsedRealtime();
        handler.removeCallbacks(tick);
        if (!now.isEmpty()) handler.postDelayed(tick, 5000);
    }
    private void count() {
        if (watching.isEmpty()) return;
        int s = (int) ((SystemClock.elapsedRealtime() - since) / 1000);
        if (s <= 0) return;
        since += s * 1000L;
        Limit l = Store.used(this);
        for (String app : watching) {
            int before = Store.left(this, app);
            l.add(Store.today(), app, s);
            if (before > 60 && before - s <= 60 && before - s > 0) Actions.say(this, "One more minute on " + Apps.label(this, app));
        }
        Store.save(this, l);
    }
    private void enforce() {
        for (String app : watching) {
            if (!Store.over(this, app)) continue;
            watch(Set.of());
            String was = front;
            front = "";
            String done = Store.done(this, app);
            // Going home would leave the site as the browser's open tab and shut you out of the whole browser.
            if (was.equals(app) || !"url_bar".equals(BROWSERS.get(was)) || !blank(was)) performGlobalAction(GLOBAL_ACTION_HOME);
            Actions.say(this, done);
            return;
        }
    }
    private boolean blank(String browser) {
        try { startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse("about:blank")).setClassName(browser, "com.google.android.apps.chrome.Main").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)); return true; }
        catch (ActivityNotFoundException | SecurityException e) { return false; }
    }

    private boolean walking;
    private final SensorEventListener walk = new SensorEventListener() {
        @Override public void onAccuracyChanged(Sensor s, int a) { }
        @Override public void onSensorChanged(SensorEvent e) {
            boolean had = Store.walked(GuardService.this);
            Steps s = Store.steps(GuardService.this);
            s.read(Store.today(), (long) e.values[0]);
            Store.save(GuardService.this, s);
            if (!had && Store.walked(GuardService.this)) Actions.say(GuardService.this, Store.goal(GuardService.this) + " steps! " + Store.bonus(GuardService.this) + " more minutes for today");
        }
    };
}
