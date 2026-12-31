package local.plain;

import android.app.*;
import android.content.*;
import android.media.*;
import android.os.*;
import android.view.*;
import android.widget.*;

/** The home screen's 30-minute timer, and the screen that rings when it ends. */
public class TimerActivity extends Activity {
    static final long LENGTH = 30 * 60_000L;
    private static final long RING = 60_000;
    private Ringtone sound;
    private final Handler handler = new Handler(Looper.getMainLooper());

    /** Milliseconds left, or 0 when it isn't running. */
    static long left(Context c) { return Math.max(0, Store.prefs(c).getLong("timerEnd", 0) - System.currentTimeMillis()); }

    static void set(Context c, boolean on) {
        AlarmManager am = c.getSystemService(AlarmManager.class);
        PendingIntent done = PendingIntent.getBroadcast(c, 0, new Intent(c, Done.class), PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
        long end = System.currentTimeMillis() + LENGTH;
        if (on) {
            // OnePlus stretches ordinary exact alarms by up to 22 minutes; only alarm-clock ones ring on time.
            PendingIntent show = PendingIntent.getActivity(c, 0, new Intent(c, HomeActivity.class), PendingIntent.FLAG_IMMUTABLE);
            am.setAlarmClock(new AlarmManager.AlarmClockInfo(end, show), done);
        } else am.cancel(done);
        Store.prefs(c).edit().putLong("timerEnd", on ? end : 0).apply();
    }

    public static class Done extends BroadcastReceiver {
        @Override public void onReceive(Context c, Intent i) {
            Store.prefs(c).edit().putLong("timerEnd", 0).apply();
            // Only the accessibility service may open a screen from the background.
            Context from = GuardService.running != null ? GuardService.running : c;
            from.startActivity(new Intent(from, TimerActivity.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
        }
    }

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        LinearLayout root = Ui.column(this);
        root.setGravity(Gravity.CENTER);
        TextView t = Ui.text(this, "Time's up", 44, Ui.WHITE), s = Ui.text(this, "Tap anywhere to stop", 16, Ui.DIM);
        t.setGravity(Gravity.CENTER); s.setGravity(Gravity.CENTER); s.setPadding(0, Ui.dp(this, 16), 0, 0);
        root.addView(t); root.addView(s);
        root.setOnClickListener(v -> finish());
        setContentView(root);
        getSystemService(Vibrator.class).vibrate(VibrationEffect.createWaveform(new long[]{0, 500, 700}, 0),
            new AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_ALARM).build());
        // On a call, vibrate only.
        if (getSystemService(AudioManager.class).getMode() == AudioManager.MODE_NORMAL) {
            sound = RingtoneManager.getRingtone(this, RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM));
            if (sound != null) {
                sound.setAudioAttributes(new AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_ALARM).build());
                sound.setLooping(true);
                sound.play();
            }
        }
        handler.postDelayed(() -> { quiet(); getWindow().clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON); }, RING);
    }

    private void quiet() { getSystemService(Vibrator.class).cancel(); if (sound != null) sound.stop(); }
    @Override protected void onStop() { super.onStop(); if (!isChangingConfigurations()) finish(); }
    @Override protected void onDestroy() { handler.removeCallbacksAndMessages(null); quiet(); super.onDestroy(); }
}
