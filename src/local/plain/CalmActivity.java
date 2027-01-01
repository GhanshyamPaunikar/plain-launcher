package local.plain;

import android.app.Activity;
import android.graphics.*;
import android.media.*;
import android.os.*;
import android.view.*;

/** Guided breathing, in the rhythm and for the time you chose. Home or Back ends it, and so does moving the sound switch that started it. */
public class CalmActivity extends Activity {
    static CalmActivity showing;
    private static final long SETTLE = 3000;
    /** id, name, then seconds to breathe in, hold, breathe out and hold again. */
    static final String[][] RHYTHMS = {{"calm", "Calm", "4", "4", "6", "0"}, {"box", "Box", "4", "4", "4", "4"}, {"sleep", "Sleep", "4", "7", "8", "0"}, {"even", "Even", "5", "0", "5", "0"}};
    /** The same as choices for settings. */
    static final String[][] RHYTHMS_SHORT = {{"calm", "Calm"}, {"box", "Box"}, {"sleep", "Sleep"}, {"even", "Even"}};
    private long in, hold, out, round, length;
    private boolean vibrate;
    private Vibrator motor;
    private AudioTrack bell;

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        String[] r = RHYTHMS[0];
        for (String[] x : RHYTHMS) if (x[0].equals(Store.get(this, "rhythm", "calm"))) r = x;
        in = Long.parseLong(r[2]) * 1000; hold = Long.parseLong(r[3]) * 1000; out = Long.parseLong(r[4]) * 1000;
        round = in + hold + out + Long.parseLong(r[5]) * 1000;
        // Whole breaths only, so it never stops halfway through one.
        length = Math.round(Store.get(this, "calmMinutes", 5) * 60000f / round) * round;
        vibrate = Store.get(this, "calmVibrate", true);
        motor = getSystemService(Vibrator.class);
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        WindowManager.LayoutParams p = getWindow().getAttributes();
        p.screenBrightness = 0.15f;
        getWindow().setAttributes(p);
        getWindow().setBackgroundDrawable(new android.graphics.drawable.ColorDrawable(Ui.look(this).back));
        setContentView(new Breath());
        getWindow().getDecorView().setSystemUiVisibility(View.SYSTEM_UI_FLAG_FULLSCREEN | View.SYSTEM_UI_FLAG_HIDE_NAVIGATION | View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY);
        ring();
    }

    @Override protected void onStart() { super.onStart(); showing = this; colour(); }
    @Override protected void onStop() { super.onStop(); finish(); }
    @Override protected void onDestroy() {
        if (showing == this) { showing = null; colour(); }
        motor.cancel();
        if (bell != null) bell.release();
        super.onDestroy();
    }
    /** Real black while it is open, even with the phone's colours inverted. */
    private static void colour() { if (GuardService.running != null) GuardService.running.colour(); }

    /** A soft bell, made here so there is no sound file to carry. */
    private void ring() {
        if (!Store.get(this, "calmBell", true)) return;
        int rate = 44100, n = rate * 4;
        short[] s = new short[n];
        double[] tone = {396, 794, 1190}, loud = {0.6, 0.25, 0.1}, fade = {1.1, 1.8, 3};
        for (int i = 0; i < n; i++) {
            double t = (double) i / rate, v = 0;
            for (int k = 0; k < tone.length; k++) v += loud[k] * Math.exp(-fade[k] * t) * Math.sin(2 * Math.PI * tone[k] * t);
            s[i] = (short) (v * Math.min(1, t / 0.02) * 9000);
        }
        if (bell != null) bell.release();
        bell = new AudioTrack.Builder()
            .setAudioAttributes(new AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_MEDIA).setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION).build())
            .setAudioFormat(new AudioFormat.Builder().setSampleRate(rate).setEncoding(AudioFormat.ENCODING_PCM_16BIT).setChannelMask(AudioFormat.CHANNEL_OUT_MONO).build())
            .setTransferMode(AudioTrack.MODE_STATIC).setBufferSizeInBytes(n * 2).build();
        bell.write(s, 0, n);
        bell.play();
    }

    /** Breathing in is felt as pulses that grow, out as pulses that fade, so eyes can stay closed. */
    private void feel(boolean inward) {
        if (!vibrate) return;
        int n = (int) (inward ? in / 500 : out / 1000);
        long[] times = new long[n * 2];
        int[] power = new int[n * 2];
        for (int i = 0; i < n; i++) {
            times[i * 2] = inward ? 460 : 960; times[i * 2 + 1] = 40;
            int grow = 126 * i / Math.max(1, n - 1);
            power[i * 2 + 1] = inward ? 30 + grow : 130 - grow * 5 / 6;
        }
        motor.vibrate(VibrationEffect.createWaveform(times, power, -1));
    }

    private final class Breath extends View {
        private final Paint ring = new Paint(Paint.ANTI_ALIAS_FLAG), fill = new Paint(Paint.ANTI_ALIAS_FLAG), text = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final long start = SystemClock.uptimeMillis() + SETTLE;
        private int stage = -1;
        private boolean done;

        Breath() {
            super(CalmActivity.this);
            setBackgroundColor(Ui.look(getContext()).back);
            ring.setStyle(Paint.Style.STROKE);
            ring.setStrokeWidth(Ui.dp(getContext(), 2));
            Look l = Ui.look(getContext());
            ring.setColor(l.accent);
            fill.setColor(local.plain.rules.Tint.alpha(l.accent, 0.14));
            text.setTextAlign(Paint.Align.CENTER);
            text.setTypeface(l.face);
        }

        @Override protected void onDraw(Canvas c) {
            float x = getWidth() / 2f, y = getHeight() * 0.45f, small = getWidth() * 0.16f, big = getWidth() * 0.38f, open = 0;
            long t = SystemClock.uptimeMillis() - start, at = Math.floorMod(t, round);
            String word, foot = "";
            if (t < 0) word = "Settle in";
            else if (t >= length) {
                word = "Well done";
                foot = "Tap to finish";
                if (!done) {
                    done = true;
                    motor.cancel();
                    ring();
                    getWindow().clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
                }
            } else {
                int now = at < in ? 0 : at < in + hold ? 1 : at < in + hold + out ? 2 : 3;
                if (now != stage) { stage = now; if (now == 0 || now == 2) feel(now == 0); }
                word = now == 0 ? "Breathe in" : now == 2 ? "Breathe out" : "Hold";
                open = now == 0 ? ease(at / (float) in) : now == 1 ? 1 : now == 3 ? 0 : 1 - ease((at - in - hold) / (float) out);
                long left = (length - t + 59999) / 60000;
                foot = left + " min";
            }
            float r = small + (big - small) * open;
            c.drawCircle(x, y, r, fill);
            c.drawCircle(x, y, r, ring);
            text.setColor(Ui.look(getContext()).text); text.setTextSize(Ui.dp(getContext(), 26));
            c.drawText(word, x, y + big + Ui.dp(getContext(), 64), text);
            text.setColor(Ui.look(getContext()).dim); text.setTextSize(Ui.dp(getContext(), 15));
            c.drawText(foot, x, getHeight() - Ui.dp(getContext(), 48), text);
            if (!done) postInvalidateOnAnimation();
        }
        @Override public boolean onTouchEvent(MotionEvent e) {
            if (done && e.getAction() == MotionEvent.ACTION_UP) finish();
            return true;
        }

        private float ease(float f) { return (float) (0.5 - Math.cos(Math.PI * f) / 2); }
    }
}
