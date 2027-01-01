package local.plain;

import android.accessibilityservice.AccessibilityService;
import android.app.KeyguardManager;
import android.content.*;
import android.media.AudioManager;
import android.os.*;
import android.view.accessibility.*;
import java.util.List;

/** Extras for OnePlus phones: starting Zen Mode, and the alarm switch on the home page. None of this runs on other phones. */
final class OnePlus {
    static final String ZEN = "com.oneplus.brickmode";
    private static final String ZEN_TIME = "60 minutes", CLOCK = "com.oneplus.deskclock";
    private final GuardService s;
    private final Handler handler = new Handler(Looper.getMainLooper());

    OnePlus(GuardService s) { this.s = s; }

    static boolean hasClock(Context c) { return Apps.installed(c, CLOCK); }

    // Zen Mode

    private int tries;
    private boolean pressed;
    /** True from the start of a Zen session, so the screen is switched off once and you can still wake it. */
    private boolean session;
    boolean inZen() { return session; }

    /** Opens Zen Mode and presses its own start button. You still get its 7 seconds to cancel. */
    void zen() {
        try {
            s.startActivity(new Intent().setClassName(ZEN, ZEN + ".activity.MainControlActivity")
                // Otherwise it reopens on whatever page was last left open, with no start button.
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK));
        } catch (ActivityNotFoundException | SecurityException e) { Actions.say(s, "Zen Mode isn't available"); return; }
        tries = 0; pressed = false;
        handler.removeCallbacks(start);
        handler.postDelayed(start, 2000);
    }
    /** You slid back. */
    void cancelZen() { handler.removeCallbacks(start); }

    private final Runnable dark = this::goDark;
    private void goDark() {
        AccessibilityNodeInfo root = s.getRootInActiveWindow();
        if (session && root != null && ZEN.contentEquals(String.valueOf(root.getPackageName())) && !s.onCall()) s.performGlobalAction(AccessibilityService.GLOBAL_ACTION_LOCK_SCREEN);
    }
    void screen(String name) {
        if (!name.startsWith(ZEN + ".activity.")) return; // Its pop-ups aren't a change of screen.
        boolean now = name.contains("InBreathMode");
        if (now == session) return;
        session = now;
        handler.removeCallbacks(dark);
        // Zen counts down 7 seconds in which you can still cancel; go dark once it has really locked.
        if (now) handler.postDelayed(dark, 8000);
    }
    private final Runnable start = new Runnable() {
        @Override public void run() {
            AccessibilityNodeInfo root = s.getRootInActiveWindow();
            if (root != null && ZEN.contentEquals(String.valueOf(root.getPackageName()))) {
                // One step per pass: open the time menu, pick the time, then start. Never starts on any other time.
                AccessibilityNodeInfo go = null, wanted = null, other = null;
                for (AccessibilityNodeInfo n : root.findAccessibilityNodeInfosByText("s Go")) go = n;
                for (AccessibilityNodeInfo n : root.findAccessibilityNodeInfosByText("minute")) {
                    if (ZEN_TIME.contentEquals(n.getText() == null ? "" : n.getText())) wanted = n; else if (n.getText() != null) other = n;
                }
                if (pressed) {
                    // Zen Mode may show its rules page before starting; its OK is the last step.
                    for (AccessibilityNodeInfo n : root.findAccessibilityNodeInfosByText("OK"))
                        if ("OK".contentEquals(n.getText() == null ? "" : n.getText()) && press(n)) return;
                }
                if (go != null && wanted != null) pressed = press(go);
                else if (!pressed && go != null && other != null) press(other);
                else if (!pressed && wanted != null) press(wanted);
            }
            if (++tries < 14) handler.postDelayed(this, 600);
            else if (!pressed) Actions.say(s, "Zen Mode didn't start");
        }
    };
    private static boolean press(AccessibilityNodeInfo n) {
        for (; n != null; n = n.getParent()) if (n.isClickable()) return n.performAction(AccessibilityNodeInfo.ACTION_CLICK);
        return false;
    }

    // Alarms

    private Runnable step;

    /** The Clock app ignores Android's "turn off" request, so open its alarm page, flip that alarm's own switch and come back. */
    void setAlarm(String time, boolean on) {
        if (step != null || time == null || time.isEmpty()) return;
        if (!Actions.start(s, new Intent(android.provider.AlarmClock.ACTION_SHOW_ALARMS))) return;
        step = new Runnable() {
            private int tries;
            private boolean pressed;
            @Override public void run() {
                AccessibilityNodeInfo sw = alarmSwitch(time, pressed ? null : !on);
                if (sw != null && sw.isChecked() == on) {
                    SharedPreferences.Editor e = Store.prefs(s).edit();
                    (on ? e.remove("alarmOff") : e.putString("alarmOff", time)).apply();
                    step = null;
                    s.showHome();
                    return;
                }
                if (sw != null && !pressed) pressed = sw.performAction(AccessibilityNodeInfo.ACTION_CLICK);
                if (++tries < 20) { handler.postDelayed(this, 250); return; }
                // Left on the alarm page on purpose, so the real state is in front of you.
                step = null;
                if (on) Store.prefs(s).edit().remove("alarmOff").apply(); // It may have been deleted there.
                Actions.say(s, "Couldn't switch the " + time + " alarm. Please do it here.");
            }
        };
        handler.postDelayed(step, 400);
    }

    /** The switch of the alarm at this time; with two at the same time, the one in the given state if there is one. */
    private AccessibilityNodeInfo alarmSwitch(String time, Boolean state) {
        AccessibilityNodeInfo root = s.getRootInActiveWindow(), hit = null;
        if (root == null || !CLOCK.contentEquals(String.valueOf(root.getPackageName()))) return null;
        for (AccessibilityNodeInfo n : root.findAccessibilityNodeInfosByViewId(CLOCK + ":id/digital_clock")) {
            if (n.getText() == null || !time.equals(n.getText().toString().trim())) continue;
            for (AccessibilityNodeInfo p = n.getParent(); p != null; p = p.getParent()) {
                List<AccessibilityNodeInfo> l = p.findAccessibilityNodeInfosByViewId(CLOCK + ":id/onoff");
                if (l.isEmpty()) continue;
                if (l.size() == 1) { if (state != null && l.get(0).isChecked() == state) return l.get(0); if (hit == null) hit = l.get(0); }
                break;
            }
        }
        return hit;
    }
}
