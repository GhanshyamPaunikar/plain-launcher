package local.plain;

import android.app.Activity;
import android.graphics.*;
import android.media.*;
import android.os.*;
import android.view.*;

/** Slider at the bottom: five minutes of guided breathing. Sliding back, Home or Back ends it. */
public class CalmActivity extends Activity {
    static CalmActivity showing;
    private static final int MINUTES = 5;
    private static final long IN = 4000, HOLD = 4000, OUT = 6000, ROUND = IN + HOLD + OUT, SETTLE = 3000;
    /** Whole breaths only, so it never stops halfway through one. */
    private static final long LENGTH = Math.round(MINUTES * 60000f / ROUND) * ROUND;
    private Vibrator motor;
    private AudioTrack bell;

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        motor = getSystemService(Vibrator.class);
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        WindowManager.LayoutParams p = getWindow().getAttributes();
        p.screenBrightness = 0.15f;
        getWindow().setAttributes(p);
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
    private void feel(boolean in) {
        int n = in ? 8 : 6;
        long[] times = new long[n * 2];
        int[] power = new int[n * 2];
        for (int i = 0; i < n; i++) {
            times[i * 2] = in ? 460 : 960; times[i * 2 + 1] = 40;
            power[i * 2 + 1] = in ? 30 + i * 18 : 120 - i * 18;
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
            setBackgroundColor(Color.BLACK);
            ring.setStyle(Paint.Style.STROKE);
            ring.setStrokeWidth(Ui.dp(getContext(), 2));
            ring.setColor(Color.WHITE);
            fill.setColor(0x24FFFFFF);
            text.setTextAlign(Paint.Align.CENTER);
            text.setTypeface(Typeface.create("sans-serif-light", Typeface.NORMAL));
        }

        @Override protected void onDraw(Canvas c) {
            float x = getWidth() / 2f, y = getHeight() * 0.45f, small = getWidth() * 0.16f, big = getWidth() * 0.38f, open = 0;
            long t = SystemClock.uptimeMillis() - start, at = Math.floorMod(t, ROUND);
            String word, foot = "";
            if (t < 0) word = "Settle in";
            else if (t >= LENGTH) {
                word = "Well done";
                foot = "Slide up when you're ready";
                if (!done) {
                    done = true;
                    motor.cancel();
                    ring();
                    getWindow().clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
                }
            } else {
                int now = at < IN ? 0 : at < IN + HOLD ? 1 : 2;
                if (now != stage) { stage = now; if (now != 1) feel(now == 0); }
                word = now == 0 ? "Breathe in" : now == 1 ? "Hold" : "Breathe out";
                open = now == 0 ? ease(at / (float) IN) : now == 1 ? 1 : 1 - ease((at - IN - HOLD) / (float) OUT);
                long left = (LENGTH - t + 59999) / 60000;
                foot = left + " min";
            }
            float r = small + (big - small) * open;
            c.drawCircle(x, y, r, fill);
            c.drawCircle(x, y, r, ring);
            text.setColor(Color.WHITE); text.setTextSize(Ui.dp(getContext(), 26));
            c.drawText(word, x, y + big + Ui.dp(getContext(), 64), text);
            text.setColor(0xFF8A8A8A); text.setTextSize(Ui.dp(getContext(), 15));
            c.drawText(foot, x, getHeight() - Ui.dp(getContext(), 48), text);
            if (!done) postInvalidateOnAnimation();
        }

        private float ease(float f) { return (float) (0.5 - Math.cos(Math.PI * f) / 2); }
    }
}
