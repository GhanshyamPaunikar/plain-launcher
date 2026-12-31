package local.plain;

import android.content.*;
import android.graphics.*;
import android.os.BatteryManager;
import android.text.format.DateFormat;
import android.view.*;
import android.widget.*;
import java.util.*;

/** The one look shared by the home and lock screens. */
final class Ui {
    static final int WHITE = 0xFFFFFFFF, DIM = 0xFF9A9A9A;

    static int dp(Context c, float v) { return Math.round(v * c.getResources().getDisplayMetrics().density); }

    static TextView text(Context c, String s, float sp, int colour) {
        TextView t = new TextView(c);
        t.setText(s); t.setTextSize(sp); t.setTextColor(colour);
        t.setTypeface(Typeface.create("sans-serif-light", Typeface.NORMAL));
        t.setIncludeFontPadding(false);
        return t;
    }

    static TextView button(Context c, String s, float sp, int colour, Runnable onClick) {
        TextView t = text(c, s, sp, colour);
        t.setGravity(Gravity.CENTER_VERTICAL);
        t.setMinHeight(dp(c, 48));
        t.setOnClickListener(v -> onClick.run());
        return t;
    }

    static LinearLayout column(Context c) {
        LinearLayout l = new LinearLayout(c);
        l.setOrientation(LinearLayout.VERTICAL);
        return l;
    }

    static View space(Context c) {
        View v = new View(c);
        v.setLayoutParams(new LinearLayout.LayoutParams(1, 0, 1));
        return v;
    }

    /** A plain outlined switch. */
    static final class Toggle extends View {
        private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        boolean on;
        private final String name;
        Toggle(Context c, String name) { super(c); this.name = name; }
        void set(boolean on) { this.on = on; setContentDescription(name + (on ? " on" : " off")); invalidate(); }
        @Override protected void onDraw(Canvas c) {
            float w = dp(getContext(), 38), h = dp(getContext(), 21), s = dp(getContext(), 1.5f), x = dp(getContext(), 12), y = (getHeight() - h) / 2f;
            p.setColor(on ? WHITE : DIM);
            p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(s);
            c.drawRoundRect(x + s, y + s, x + w - s, y + h - s, h / 2, h / 2, p);
            p.setStyle(Paint.Style.FILL);
            c.drawCircle(on ? x + w - h / 2 : x + h / 2, y + h / 2, h / 2 - dp(getContext(), 5), p);
        }
    }

    /** Clock over date and battery, then the weather, then the next alarm with its switch. */
    static final class Clock extends LinearLayout {
        private final TextView time, line, weather, alarm, timer;
        private final Toggle toggle, timerToggle;
        private final BroadcastReceiver tick = new BroadcastReceiver() {
            @Override public void onReceive(Context c, Intent i) { update(); }
        };
        Clock(Context c) {
            super(c);
            setOrientation(VERTICAL);
            time = text(c, "", 76, WHITE); time.setLetterSpacing(-0.03f);
            line = text(c, "", 16, DIM); line.setPadding(dp(c, 4), dp(c, 8), 0, 0); line.setLineSpacing(dp(c, 4), 1);
            weather = text(c, "", 16, DIM); weather.setPadding(dp(c, 4), dp(c, 8), 0, 0);
            weather.setOnClickListener(v -> open(c, c.getPackageManager().getLaunchIntentForPackage("net.oneplus.weather")));
            alarm = text(c, "", 16, DIM); alarm.setGravity(Gravity.CENTER_VERTICAL); alarm.setPadding(dp(c, 4), 0, 0, 0);
            alarm.setOnClickListener(v -> open(c, new Intent(android.provider.AlarmClock.ACTION_SHOW_ALARMS)));
            toggle = new Toggle(c, "Alarm");
            toggle.setOnClickListener(v -> { if (GuardService.running != null) GuardService.running.setAlarm((String) toggle.getTag(), !toggle.on); });
            timer = text(c, "", 16, DIM); timer.setGravity(Gravity.CENTER_VERTICAL); timer.setPadding(dp(c, 4), 0, 0, 0);
            timerToggle = new Toggle(c, "Timer");
            timerToggle.setOnClickListener(v -> { TimerActivity.set(c, !timerToggle.on); showTimer(); });
            LinearLayout alarmRow = new LinearLayout(c);
            alarmRow.addView(alarm, new LayoutParams(-2, dp(c, 44)));
            alarmRow.addView(toggle, new LayoutParams(dp(c, 58), dp(c, 44)));
            alarmRow.addView(timer, new LayoutParams(-2, dp(c, 44)));
            alarmRow.addView(timerToggle, new LayoutParams(dp(c, 54), dp(c, 44)));
            addView(time); addView(line); addView(weather); addView(alarmRow);
        }
        @Override protected void onAttachedToWindow() {
            super.onAttachedToWindow();
            IntentFilter f = new IntentFilter(Intent.ACTION_TIME_TICK);
            f.addAction(Intent.ACTION_TIME_CHANGED); f.addAction(Intent.ACTION_TIMEZONE_CHANGED); f.addAction(Intent.ACTION_BATTERY_CHANGED);
            f.addAction(android.app.AlarmManager.ACTION_NEXT_ALARM_CLOCK_CHANGED);
            getContext().registerReceiver(tick, f);
            update();
        }
        @Override protected void onDetachedFromWindow() { getContext().unregisterReceiver(tick); removeCallbacks(count); super.onDetachedFromWindow(); }
        private final Runnable count = this::showTimer;
        /** Minutes left, redrawn exactly when the number changes. */
        private void showTimer() {
            long left = TimerActivity.left(getContext());
            timer.setText((left > 0 ? (left + 59_999) / 60_000 : TimerActivity.LENGTH / 60_000) + " min");
            timer.setTextColor(left > 0 ? WHITE : DIM);
            timerToggle.set(left > 0);
            removeCallbacks(count);
            if (left > 0) postDelayed(count, (left - 1) % 60_000 + 50);
        }
        void update() {
            showTimer();
            Context c = getContext(); Date now = new Date();
            boolean h24 = DateFormat.is24HourFormat(c);
            time.setText(DateFormat.format(h24 ? "HH:mm" : "h:mm", now));
            String s = DateFormat.format("EEEE, d MMMM", now) + "   " + c.getSystemService(BatteryManager.class).getIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY) + "%";
            long at = Store.nextAlarm(c);
            line.setText(s);
            String w = Weather.now(c);
            weather.setText(w); weather.setVisibility(w.isEmpty() ? GONE : VISIBLE);
            String next = at != 0 && at - now.getTime() < 24 * 3600_000L ? DateFormat.format(h24 ? "HH:mm" : "h:mm", at).toString() : "";
            String off = Store.prefs(c).getString("alarmOff", "");
            // Switched back on inside the Clock app.
            if (!off.isEmpty() && off.equals(next)) { Store.prefs(c).edit().remove("alarmOff").apply(); off = ""; }
            int has = off.isEmpty() && next.isEmpty() ? GONE : VISIBLE;
            alarm.setVisibility(has); toggle.setVisibility(has);
            alarm.setText(off.isEmpty() ? "Alarm " + next : next.isEmpty() ? "Alarm " + off + " off" : off + " off, " + next + " on");
            toggle.setTag(off.isEmpty() ? next : off);
            toggle.set(off.isEmpty());
        }
        private static void open(Context c, Intent i) {
            try { if (i != null) c.startActivity(i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)); } catch (ActivityNotFoundException | SecurityException e) { Toast.makeText(c, "Can't open that", Toast.LENGTH_SHORT).show(); }
        }
    }

    /** Calls back on a clear swipe up or left, or a double tap. */
    static GestureDetector gestures(Context c, Runnable up, Runnable left, Runnable doubleTap) {
        return new GestureDetector(c, new GestureDetector.SimpleOnGestureListener() {
            @Override public boolean onFling(MotionEvent a, MotionEvent b, float vx, float vy) {
                if (a == null) return false;
                float dx = a.getX() - b.getX(), dy = a.getY() - b.getY();
                Runnable r = Math.abs(dx) > Math.abs(dy) * 1.5f ? (dx > dp(c, 60) ? left : null) : (dy > dp(c, 80) ? up : null);
                if (r == null) return false;
                r.run(); return true;
            }
            @Override public boolean onDoubleTap(MotionEvent e) { doubleTap.run(); return true; }
        });
    }
}
