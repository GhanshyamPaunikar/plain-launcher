package local.plain;

import android.content.*;
import android.os.BatteryManager;
import android.text.format.DateFormat;
import android.view.*;
import android.widget.*;
import java.util.*;
import local.plain.rules.Words;

/** Clock over date and battery, then weather, then the next alarm and the timer. Each line can be switched off. */
final class Clock extends LinearLayout {
    private final TextView time, line, weather, alarm, timer;
    private final Ui.Toggle toggle, timerToggle;
    private final LinearLayout row;
    private final String style;
    private final boolean oneplus;
    private final BroadcastReceiver tick = new BroadcastReceiver() {
        @Override public void onReceive(Context c, Intent i) { update(); }
    };

    Clock(Context c) {
        super(c);
        Look l = Ui.look(c);
        setOrientation(VERTICAL);
        int side = HomeView.side(c), pad = side == Gravity.START ? Ui.dp(c, 4) : 0;
        setGravity(side);
        oneplus = OnePlus.hasClock(c);
        style = Store.get(c, "clockStyle", "numbers");
        time = Ui.text(c, "", 10, l.text);
        time.setGravity(side);
        if (l.font.equals("light") || l.font.equals("regular")) time.setLetterSpacing(-0.03f);
        size(c);
        time.setOnClickListener(v -> Actions.run(c, "alarms"));
        line = Ui.text(c, "", 16, l.dim); line.setPadding(pad, Ui.dp(c, 8), 0, 0); line.setGravity(side);
        line.setOnClickListener(v -> Actions.start(c, new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_APP_CALENDAR)));
        weather = Ui.text(c, "", 16, l.dim); weather.setPadding(pad, Ui.dp(c, 8), 0, 0);
        weather.setOnClickListener(v -> { Intent i = c.getPackageManager().getLaunchIntentForPackage(Weather.APP); if (i != null) Actions.start(c, i); });
        alarm = Ui.text(c, "", 16, l.dim); alarm.setGravity(Gravity.CENTER_VERTICAL);
        alarm.setOnClickListener(v -> Actions.run(c, "alarms"));
        toggle = new Ui.Toggle(c, "Alarm", false);
        toggle.setOnClickListener(v -> { if (GuardService.running != null) GuardService.running.oneplus.setAlarm((String) toggle.getTag(), !toggle.on); else Actions.run(c, "alarms"); });
        timer = Ui.text(c, "", 16, l.dim); timer.setGravity(Gravity.CENTER_VERTICAL);
        timerToggle = new Ui.Toggle(c, "Timer", false);
        timerToggle.setOnClickListener(v -> { TimerActivity.toggle(c); showTimer(); });
        row = new LinearLayout(c);
        row.setPadding(pad, 0, 0, 0);
        row.addView(alarm, new LayoutParams(-2, Ui.dp(c, 44)));
        row.addView(toggle, new LayoutParams(Ui.dp(c, 50), Ui.dp(c, 44)));
        View gap = new View(c); row.addView(gap, new LayoutParams(Ui.dp(c, 18), 1));
        row.addView(timer, new LayoutParams(-2, Ui.dp(c, 44)));
        row.addView(timerToggle, new LayoutParams(Ui.dp(c, 50), Ui.dp(c, 44)));
        for (View v : new View[]{time, line, weather, row}) addView(v, new LayoutParams(-2, -2));
    }

    /** As big as you asked for, but never wider than the screen. */
    private void size(Context c) {
        float want = Ui.dp(c, new float[]{54, 76, 104}[Store.get(c, "clockSize", 1)]) * Look.scale(Ui.look(c).font);
        if (style.equals("words")) want *= 0.56f;
        if (style.equals("stacked")) { want *= 1.25f; time.setLineSpacing(0, 0.86f); }
        time.setTextSize(android.util.TypedValue.COMPLEX_UNIT_PX, want);
        float wide = time.getPaint().measureText(style.equals("words") ? "twenty-seven" : style.equals("stacked") ? "00" : "00:00"), room = c.getResources().getDisplayMetrics().widthPixels - 2 * Ui.side(c);
        if (wide > room) time.setTextSize(android.util.TypedValue.COMPLEX_UNIT_PX, want * room / wide);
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
        timer.setText((left > 0 ? (left + 59_999) / 60_000 : TimerActivity.minutes(getContext())) + " min");
        timer.setTextColor(left > 0 ? Ui.look(getContext()).text : Ui.look(getContext()).dim);
        timerToggle.set(left > 0);
        removeCallbacks(count);
        if (left > 0) postDelayed(count, (left - 1) % 60_000 + 50);
    }

    /** From the broadcast every phone sends; the direct question isn't answered by all of them. */
    private static String battery(Context c) {
        Intent i = c.registerReceiver(null, new IntentFilter(Intent.ACTION_BATTERY_CHANGED));
        int level = i == null ? -1 : i.getIntExtra(BatteryManager.EXTRA_LEVEL, -1), of = i == null ? 0 : i.getIntExtra(BatteryManager.EXTRA_SCALE, 100);
        return level < 0 || of <= 0 ? "" : level * 100 / of + "%";
    }

    private static void show(View v, boolean on) { v.setVisibility(on ? VISIBLE : GONE); }

    void update() {
        Context c = getContext(); Calendar now = Calendar.getInstance();
        boolean h24 = DateFormat.is24HourFormat(c);
        show(time, Store.get(c, "showClock", true));
        time.setText(style.equals("words") ? Words.time(now.get(Calendar.HOUR_OF_DAY), now.get(Calendar.MINUTE))
            : DateFormat.format(style.equals("stacked") ? (h24 ? "HH\nmm" : "hh\nmm") : (h24 ? "HH:mm" : "h:mm"), now).toString());
        time.setContentDescription(DateFormat.getTimeFormat(c).format(now.getTime()));
        String s = Store.get(c, "showDate", true) ? DateFormat.format(DateFormat.getBestDateTimePattern(Locale.getDefault(), "EEEEdMMMM"), now).toString() : "";
        if (Store.get(c, "showBattery", true)) s += (s.isEmpty() ? "" : "   ") + battery(c);
        if (Store.get(c, "showSteps", false)) s += (s.isEmpty() ? "" : "   ") + Store.steps(c).on(Store.today()) + " steps";
        s = s.trim();
        line.setText(s); show(line, !s.isEmpty());
        String w = Store.get(c, "showWeather", true) ? Weather.now(c) : "";
        weather.setText(w); show(weather, !w.isEmpty());

        long at = Store.nextAlarm(c);
        String next = at != 0 && at - now.getTimeInMillis() < 24 * 3600_000L ? DateFormat.format(h24 ? "HH:mm" : "h:mm", at).toString() : "";
        String off = oneplus ? Store.get(c, "alarmOff", "") : "";
        // Switched back on inside the Clock app.
        if (!off.isEmpty() && off.equals(next)) { Store.prefs(c).edit().remove("alarmOff").apply(); off = ""; }
        boolean has = Store.get(c, "showAlarm", true) && !(off.isEmpty() && next.isEmpty());
        show(alarm, has); show(toggle, has && oneplus);
        alarm.setText(off.isEmpty() ? "Alarm " + next : next.isEmpty() ? "Alarm " + off + " off" : off + " off, " + next + " on");
        toggle.setTag(off.isEmpty() ? next : off);
        toggle.set(off.isEmpty());
        boolean timed = Store.get(c, "showTimer", true);
        show(timer, timed); show(timerToggle, timed); show(row.getChildAt(2), has && timed);
        showTimer();
    }
}
