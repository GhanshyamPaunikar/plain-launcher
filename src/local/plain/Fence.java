package local.plain;

import android.accessibilityservice.AccessibilityService;
import android.os.*;
import android.view.accessibility.*;
import java.util.Set;

/** Strict mode's guard: closes the few system pages that could switch Plain off or remove it. */
final class Fence {
    static final String LABEL = "Plain: buttons, colour and limits"; // As in the manifest.
    private static final String SETTINGS = "com.android.settings";
    private static final Set<String> INSTALLERS = Set.of("com.google.android.packageinstaller", "com.android.packageinstaller");
    private static final Set<String> ROLES = Set.of("com.google.android.permissioncontroller", "com.android.permissioncontroller");
    private final GuardService s;
    private final Handler handler = new Handler(Looper.getMainLooper());
    private boolean adminPage; // The list of phone admin apps, where Plain's uninstall protection could be removed.
    private long at;

    Fence(GuardService s) { this.s = s; }

    void see(AccessibilityEvent e) {
        String pkg = String.valueOf(e.getPackageName());
        if (!pkg.equals(SETTINGS) && !INSTALLERS.contains(pkg) && !ROLES.contains(pkg)) return;
        if (e.getEventType() == AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED && pkg.equals(SETTINGS)) {
            String screen = String.valueOf(e.getClassName());
            if (screen.startsWith("com.")) adminPage = screen.contains("DeviceAdmin"); // Not its pop-ups, which are android.*
        }
        if (SystemClock.elapsedRealtime() - at < 700 || !Store.locked(s) || !tampering()) return;
        at = SystemClock.elapsedRealtime();
        // Back first, so the rest of Settings stays usable; home if that wasn't enough.
        s.performGlobalAction(AccessibilityService.GLOBAL_ACTION_BACK);
        Actions.say(s, "Strict mode is on");
        handler.postDelayed(() -> { if (Store.locked(s) && tampering()) s.performGlobalAction(AccessibilityService.GLOBAL_ACTION_HOME); }, 750);
    }

    private static int exactly(AccessibilityNodeInfo root, String text) {
        int n = 0;
        for (AccessibilityNodeInfo i : root.findAccessibilityNodeInfosByText(text)) if (i.getText() != null && text.contentEquals(i.getText())) n++;
        return n;
    }
    private static boolean has(AccessibilityNodeInfo root, String id) { return !root.findAccessibilityNodeInfosByViewId(SETTINGS + ":id/" + id).isEmpty(); }
    private static boolean titled(AccessibilityNodeInfo root, String id) {
        for (AccessibilityNodeInfo n : root.findAccessibilityNodeInfosByViewId(SETTINGS + ":id/" + id)) if ("Plain".contentEquals(String.valueOf(n.getText()))) return true;
        return false;
    }

    /** Told apart by structure, not wording, so any language works. */
    private boolean tampering() {
        AccessibilityNodeInfo root = s.getRootInActiveWindow();
        if (root == null) return false;
        String pkg = String.valueOf(root.getPackageName());
        if (pkg.equals(SETTINGS)) {
            if (adminPage || has(root, "active_state") || has(root, "admin_name")) return true;
            // Plain's own app info page: first as OnePlus draws it, then as stock Android does.
            if (has(root, "middle_button") && titled(root, "app_name") || has(root, "button2") && titled(root, "entity_header_title")) return true;
            // Its accessibility page says the name twice, the list of services only once.
            return exactly(root, LABEL) > 1;
        }
        if (INSTALLERS.contains(pkg)) return exactly(root, "Plain") > 0;
        if (!ROLES.contains(pkg) || exactly(root, "Plain") == 0) return false;
        // Choosing the home app.
        for (AccessibilityNodeInfo n : root.findAccessibilityNodeInfosByViewId("android:id/checkbox")) if ("android.widget.RadioButton".contentEquals(String.valueOf(n.getClassName()))) return true;
        return false;
    }
}
