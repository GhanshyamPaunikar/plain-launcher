package local.plain;

import android.app.*;
import android.content.*;
import android.media.*;
import android.os.*;
import android.provider.Settings;
import android.view.*;
import android.widget.*;

/** The home page's timer, and the screen that rings when it ends. */
public class TimerActivity extends Activity {
    private static final long RING = 60_000;
    /** While this screen rings, any volume button stops it. */
    static boolean ringing;
    private Ringtone sound;
    private final Handler handler = new Handler(Looper.getMainLooper());

    static int minutes(Context c) { return Store.get(c, "timerMinutes", 30); }
    /** Milliseconds left, or 0 when it isn't running. */
    static long left(Context c) { return Math.max(0, Store.prefs(c).getLong("timerEnd", 0) - System.currentTimeMillis()); }

    static void toggle(Context c) {
        boolean on = left(c) == 0;
        if (!set(c, on)) return;
        if (!(c instanceof HomeActivity)) Actions.say(c, on ? minutes(c) + " minute timer started" : "Timer stopped");
    }
    private static boolean set(Context c, boolean on) {
        AlarmManager am = c.getSystemService(AlarmManager.class);
        PendingIntent done = PendingIntent.getBroadcast(c, 0, new Intent(c, Done.class), PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
        long end = System.currentTimeMillis() + minutes(c) * 60_000L;
        if (on && Build.VERSION.SDK_INT >= 31 && !am.canScheduleExactAlarms()) {
            Actions.say(c, "Allow alarms here so the timer can ring on time");
            Actions.start(c, new Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM, android.net.Uri.fromParts("package", c.getPackageName(), null)));
            return false;
        }
        if (on) {
            // Some phones stretch ordinary exact alarms by up to 22 minutes; only alarm-clock ones ring on time.
            PendingIntent show = PendingIntent.getActivity(c, 0, new Intent(c, HomeActivity.class), PendingIntent.FLAG_IMMUTABLE);
            am.setAlarmClock(new AlarmManager.AlarmClockInfo(end, show), done);
        } else am.cancel(done);
        Store.prefs(c).edit().putLong("timerEnd", on ? end : 0).apply();
        return true;
    }

    public static class Done extends BroadcastReceiver {
        @Override public void onReceive(Context c, Intent i) {
            Store.prefs(c).edit().putLong("timerEnd", 0).apply();
            // Only the accessibility service or the phone's home app may open a screen from the background.
            Context from = GuardService.running != null ? GuardService.running : c;
            from.startActivity(new Intent(from, TimerActivity.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
        }
    }

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        LinearLayout root = Ui.column(this);
        root.setGravity(Gravity.CENTER);
        TextView t = Ui.text(this, "Time's up", 44, Ui.look(this).text), s = Ui.text(this, "Tap anywhere to stop", 16, Ui.look(this).dim);
        t.setGravity(Gravity.CENTER); s.setGravity(Gravity.CENTER); s.setPadding(0, Ui.dp(this, 16), 0, 0);
        root.addView(t); root.addView(s);
        root.setOnClickListener(v -> finish());
        Ui.page(this, root, Wall.now(this), (top, bottom) -> { });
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
        ringing = true;
        handler.postDelayed(() -> { quiet(); getWindow().clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON); }, RING);
    }

    @Override public boolean onKeyDown(int code, KeyEvent e) {
        if (code == KeyEvent.KEYCODE_VOLUME_UP || code == KeyEvent.KEYCODE_VOLUME_DOWN) { finish(); return true; }
        return super.onKeyDown(code, e);
    }
    private void quiet() { ringing = false; getSystemService(Vibrator.class).cancel(); if (sound != null) sound.stop(); }
    @Override protected void onStop() { super.onStop(); if (!isChangingConfigurations()) finish(); }
    @Override protected void onDestroy() { handler.removeCallbacksAndMessages(null); quiet(); super.onDestroy(); }
}
