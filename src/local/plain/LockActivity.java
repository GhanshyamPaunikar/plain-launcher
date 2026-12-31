package local.plain;

import android.app.*;
import android.content.*;
import android.hardware.camera2.*;
import android.os.*;
import android.provider.MediaStore;
import android.view.*;
import android.widget.*;

/** Sits in front of the phone's own lock. The real PIN or fingerprint is still required to get in. */
public class LockActivity extends Activity {
    private GestureDetector gestures;
    private boolean torch;
    private final BroadcastReceiver unlocked = new BroadcastReceiver() {
        @Override public void onReceive(Context c, Intent i) { finish(); }
    };

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        gestures = Ui.gestures(this, this::unlock, () -> { }, () -> { });
        LinearLayout root = Ui.column(this);
        int m = Ui.dp(this, 32);
        root.setPadding(m, Ui.dp(this, 72), m, Ui.dp(this, 24));
        root.addView(new Ui.Clock(this));
        root.addView(Ui.space(this));
        TextView hint = Ui.button(this, "Swipe up to unlock", 16, Ui.DIM, this::unlock);
        hint.setGravity(Gravity.CENTER);
        root.addView(hint, new LinearLayout.LayoutParams(-1, -2));
        LinearLayout row = new LinearLayout(this);
        TextView light = Ui.button(this, "Torch", 18, Ui.WHITE, () -> { });
        light.setOnClickListener(v -> { toggleTorch(); light.setText(torch ? "Torch on" : "Torch"); });
        row.addView(light);
        row.addView(new View(this), new LinearLayout.LayoutParams(0, 1, 1));
        row.addView(Ui.button(this, "Camera", 18, Ui.WHITE, this::camera));
        root.addView(row, new LinearLayout.LayoutParams(-1, -2));
        setContentView(root);
        registerReceiver(unlocked, new IntentFilter(Intent.ACTION_USER_PRESENT));
        if (getIntent().getBooleanExtra("unlock", false)) unlock();
    }

    @Override protected void onNewIntent(Intent i) { super.onNewIntent(i); if (i.getBooleanExtra("unlock", false)) unlock(); }

    @Override protected void onResume() {
        super.onResume();
        // While the screen is off the phone may not have locked itself yet, so only decide once it is on.
        if (getSystemService(PowerManager.class).isInteractive() && !getSystemService(KeyguardManager.class).isKeyguardLocked()) finish();
    }

    @Override protected void onDestroy() { unregisterReceiver(unlocked); if (torch) toggleTorch(); super.onDestroy(); }
    @Override public void onBackPressed() { }
    @Override public boolean dispatchTouchEvent(MotionEvent e) { return gestures.onTouchEvent(e) && e.getAction() == MotionEvent.ACTION_UP || super.dispatchTouchEvent(e); }
    @Override public boolean onTouchEvent(MotionEvent e) { return true; }

    private void unlock() { getSystemService(KeyguardManager.class).requestDismissKeyguard(this, null); }

    private void camera() {
        Store.colour(this, true);
        try { startActivity(new Intent(MediaStore.INTENT_ACTION_STILL_IMAGE_CAMERA_SECURE)); } catch (ActivityNotFoundException e) { unlock(); }
    }

    private void toggleTorch() {
        CameraManager m = getSystemService(CameraManager.class);
        try {
            for (String id : m.getCameraIdList())
                if (Boolean.TRUE.equals(m.getCameraCharacteristics(id).get(CameraCharacteristics.FLASH_INFO_AVAILABLE))) { m.setTorchMode(id, !torch); torch = !torch; return; }
        } catch (CameraAccessException | IllegalArgumentException e) { Toast.makeText(this, "Torch is busy", Toast.LENGTH_SHORT).show(); }
    }
}
