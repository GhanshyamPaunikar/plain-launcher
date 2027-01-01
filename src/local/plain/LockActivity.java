package local.plain;

import android.app.*;
import android.content.*;
import android.os.*;
import android.view.*;
import android.widget.*;

/** Sits in front of the phone's own lock. The real PIN or fingerprint is still required to get in. */
public class LockActivity extends Activity {
    private GestureDetector gestures;
    private TextView left, right;
    private final BroadcastReceiver unlocked = new BroadcastReceiver() {
        @Override public void onReceive(Context c, Intent i) { finish(); }
    };

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        gestures = Ui.gestures(this, way -> { if (way.equals("up")) unlock(); });
        LinearLayout root = Ui.column(this);
        root.addView(new Clock(this), Ui.wide());
        root.addView(Ui.space(this));
        TextView hint = Ui.button(this, "Swipe up to unlock", 16, Ui.look(this).dim, () -> unlock());
        hint.setGravity(Gravity.CENTER);
        root.addView(hint, Ui.wide());
        LinearLayout row = new LinearLayout(this);
        left = corner("lockLeft"); right = corner("lockRight");
        row.addView(left);
        row.addView(new View(this), new LinearLayout.LayoutParams(0, 1, 1));
        row.addView(right);
        root.addView(row, Ui.wide());
        int s = Ui.side(this);
        Ui.page(this, root, Wall.now(this), (top, bottom) -> root.setPadding(s, top + Ui.dp(this, 48), s, bottom + Ui.dp(this, 16)));
        registerReceiver(unlocked, new IntentFilter(Intent.ACTION_USER_PRESENT));
        Torch.watch(this, this::names);
        names();
        if (getIntent().getBooleanExtra("unlock", false)) unlock();
    }

    private TextView corner(String id) {
        TextView t = Ui.button(this, "", 18, Ui.look(this).text, () -> {
            String spec = Triggers.get(this, id);
            if (!Actions.worksLocked(spec) && GuardService.running != null) { GuardService.running.afterUnlock(spec); unlock(); } else Actions.run(this, spec);
        });
        if (Triggers.get(this, id).equals("none")) t.setVisibility(View.INVISIBLE);
        return t;
    }
    private void names() {
        left.setText(name("lockLeft")); right.setText(name("lockRight"));
    }
    private String name(String id) { return Triggers.describe(this, id) + (Triggers.get(this, id).equals("torch") && Torch.on ? " on" : ""); }

    @Override protected void onNewIntent(Intent i) { super.onNewIntent(i); if (i.getBooleanExtra("unlock", false)) unlock(); }

    @Override protected void onResume() {
        super.onResume();
        // While the screen is off the phone may not have locked itself yet, so only decide once it is on.
        if (getSystemService(PowerManager.class).isInteractive() && !getSystemService(KeyguardManager.class).isKeyguardLocked()) finish();
    }

    @Override protected void onDestroy() { unregisterReceiver(unlocked); Torch.watch(this, null); super.onDestroy(); }
    @Override public void onBackPressed() { }
    @Override public boolean dispatchTouchEvent(MotionEvent e) { return gestures.onTouchEvent(e) && e.getAction() == MotionEvent.ACTION_UP || super.dispatchTouchEvent(e); }
    @Override public boolean onTouchEvent(MotionEvent e) { return true; }

    /** Asks for the PIN or fingerprint. */
    private void unlock() { getSystemService(KeyguardManager.class).requestDismissKeyguard(this, null); }
}
