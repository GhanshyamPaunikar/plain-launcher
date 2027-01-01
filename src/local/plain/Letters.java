package local.plain;

import android.content.Context;
import android.graphics.*;
import android.view.*;
import java.util.*;
import java.util.function.Consumer;

/** The A–Z strip beside the app list: tap or slide to jump. */
final class Letters extends View {
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Consumer<String> jump;
    private List<String> letters = List.of();
    private int active = -1;

    Letters(Context c, Consumer<String> jump) {
        super(c);
        this.jump = jump;
        paint.setTextAlign(Paint.Align.CENTER);
        setContentDescription("Jump to letter");
    }

    static String of(String label) {
        String s = label.isEmpty() ? "#" : label.substring(0, 1).toUpperCase(Locale.getDefault());
        return Character.isLetter(s.charAt(0)) ? s : "#";
    }

    void set(Collection<String> l) { letters = new ArrayList<>(l); active = -1; invalidate(); }

    @Override protected void onDraw(Canvas canvas) {
        if (letters.isEmpty()) return;
        Look l = Ui.look(getContext());
        paint.setTypeface(l.font.equals("light") ? Typeface.create("sans-serif", Typeface.NORMAL) : l.face);
        float step = (float) getHeight() / letters.size(), x = getWidth() - Ui.dp(getContext(), 20);
        float size = Math.min(step * 0.72f, Ui.dp(getContext(), 15));
        for (int i = 0; i < letters.size(); i++) {
            boolean on = i == active;
            paint.setColor(on || active < 0 ? l.text : l.dim);
            paint.setTextSize(on ? Ui.dp(getContext(), 34) : size);
            // The letter under the finger steps out to the left so the thumb doesn't hide it.
            canvas.drawText(letters.get(i), on ? x - Ui.dp(getContext(), 34) : x, step * (i + 0.5f) + (on ? Ui.dp(getContext(), 12) : size * 0.36f), paint);
        }
    }

    @Override public boolean onTouchEvent(MotionEvent e) {
        int a = e.getActionMasked();
        if (a == MotionEvent.ACTION_UP || a == MotionEvent.ACTION_CANCEL) active = -1;
        else if (!letters.isEmpty()) {
            int i = Math.max(0, Math.min(letters.size() - 1, (int) (e.getY() * letters.size() / Math.max(1, getHeight()))));
            if (i != active) { active = i; performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK); jump.accept(letters.get(i)); }
        }
        invalidate();
        return true;
    }
}
