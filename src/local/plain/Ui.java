package local.plain;

import android.app.Activity;
import android.content.Context;
import android.content.res.ColorStateList;
import android.graphics.*;
import android.graphics.drawable.*;
import android.view.*;
import android.view.accessibility.AccessibilityNodeInfo;
import android.widget.*;
import java.util.function.*;
import local.plain.rules.Tint;

/** The few pieces every page is made of. */
final class Ui {
    static int dp(Context c, float v) { return Math.round(v * c.getResources().getDisplayMetrics().density); }
    static Look look(Context c) { return Look.now(c); }
    /** Side margin. Wide screens keep a phone-sized column in the middle. */
    static int side(Context c) { return Math.max(dp(c, 30), (c.getResources().getDisplayMetrics().widthPixels - dp(c, 520)) / 2); }

    static TextView text(Context c, String s, float sp, int colour) {
        TextView t = new TextView(c);
        t.setText(s); t.setTextSize(sp * Look.scale(look(c).font)); t.setTextColor(colour);
        t.setTypeface(look(c).face);
        t.setIncludeFontPadding(false);
        return t;
    }
    /** A paragraph. */
    static TextView note(Context c, String s) {
        TextView t = text(c, s, 15, look(c).dim);
        t.setLineSpacing(dp(c, 5), 1);
        return t;
    }
    static TextView button(Context c, String s, float sp, int colour, Runnable onClick) {
        TextView t = text(c, s, sp, colour);
        t.setGravity(Gravity.CENTER_VERTICAL);
        t.setMinHeight(dp(c, 48));
        t.setOnClickListener(v -> onClick.run());
        return t;
    }
    /** The one thing to do next, in a solid block. */
    static TextView solid(Context c, String s, Runnable onClick) {
        TextView t = button(c, s, 18, look(c).back, onClick);
        GradientDrawable g = new GradientDrawable();
        g.setColor(look(c).accent); g.setCornerRadius(dp(c, 28));
        t.setBackground(new RippleDrawable(ColorStateList.valueOf(Tint.alpha(look(c).back, 0.25)), g, null));
        t.setGravity(Gravity.CENTER); t.setMinHeight(dp(c, 56)); t.setPadding(dp(c, 28), dp(c, 12), dp(c, 28), dp(c, 12));
        return t;
    }

    static LinearLayout column(Context c) { LinearLayout l = new LinearLayout(c); l.setOrientation(LinearLayout.VERTICAL); return l; }
    static LinearLayout line(Context c) { LinearLayout l = new LinearLayout(c); l.setGravity(Gravity.CENTER_VERTICAL); return l; }
    static View space(Context c) { View v = new View(c); v.setLayoutParams(new LinearLayout.LayoutParams(1, 0, 1)); return v; }
    static View gap(Context c, float h) { View v = new View(c); v.setLayoutParams(new LinearLayout.LayoutParams(1, dp(c, h))); return v; }
    static LinearLayout.LayoutParams wide() { return new LinearLayout.LayoutParams(-1, -2); }
    static LinearLayout.LayoutParams rest() { return new LinearLayout.LayoutParams(0, -2, 1); }

    static void ripple(View v) { v.setBackground(new RippleDrawable(ColorStateList.valueOf(Tint.alpha(look(v.getContext()).text, 0.14)), null, new ColorDrawable(Color.WHITE))); }
    static GradientDrawable box(Context c, int fill, int edge, float radius) {
        GradientDrawable g = new GradientDrawable();
        g.setColor(fill); g.setCornerRadius(dp(c, radius));
        if (edge != 0) g.setStroke(dp(c, 1.5f), edge);
        return g;
    }

    /** Draws a page edge to edge in the theme's colours, and hands it the space the bars and keyboard take. */
    static void page(Activity a, View v, Drawable back, BiConsumer<Integer, Integer> edges) {
        Look l = look(a);
        Window w = a.getWindow();
        w.setBackgroundDrawable(new ColorDrawable(l.back));
        w.setStatusBarColor(Color.TRANSPARENT); w.setNavigationBarColor(Color.TRANSPARENT);
        w.setNavigationBarContrastEnforced(false);
        w.getDecorView().setSystemUiVisibility(View.SYSTEM_UI_FLAG_LAYOUT_STABLE | View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN | View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION
            | (l.light ? View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR | View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR : 0));
        v.setBackground(back);
        v.setOnApplyWindowInsetsListener((x, i) -> { edges.accept(i.getSystemWindowInsetTop(), i.getSystemWindowInsetBottom()); return i; });
        a.setContentView(v);
    }

    /** Tells TalkBack that a whole row is one switch. */
    static void asSwitch(View v, String name, BooleanSupplier on) {
        v.setContentDescription(name);
        v.setAccessibilityDelegate(new View.AccessibilityDelegate() {
            @Override public void onInitializeAccessibilityNodeInfo(View h, AccessibilityNodeInfo i) {
                super.onInitializeAccessibilityNodeInfo(h, i);
                i.setClassName("android.widget.Switch"); i.setCheckable(true); i.setChecked(on.getAsBoolean());
            }
        });
    }

    /** A plain outlined switch. */
    static final class Toggle extends View {
        private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        boolean on;
        private final boolean right;
        /** right: sits against the right edge, as in settings. */
        Toggle(Context c, String name, boolean right) { super(c); this.right = right; if (name != null) asSwitch(this, name, () -> on); }
        void set(boolean on) { this.on = on; invalidate(); }
        @Override protected void onDraw(Canvas c) {
            Context x = getContext();
            float w = dp(x, 38), h = dp(x, 21), s = dp(x, 1.5f), left = right ? getWidth() - w : dp(x, 12), y = (getHeight() - h) / 2f;
            p.setColor(on ? look(x).text : look(x).dim);
            p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(s);
            c.drawRoundRect(left + s, y + s, left + w - s, y + h - s, h / 2, h / 2, p);
            p.setStyle(Paint.Style.FILL);
            c.drawCircle(on ? left + w - h / 2 : left + h / 2, y + h / 2, h / 2 - dp(x, 5), p);
        }
    }

    /** A thin line with a round handle. */
    static final class Slide extends View {
        private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final int least, most, step;
        private final IntConsumer moved, done;
        private final IntFunction<String> say;
        private int value;
        Slide(Context c, String name, int least, int most, int step, int value, IntFunction<String> say, IntConsumer moved, IntConsumer done) {
            super(c);
            this.least = least; this.most = most; this.step = step; this.value = Math.max(least, Math.min(most, value)); this.moved = moved; this.done = done; this.say = say;
            setContentDescription(name + ", " + say.apply(value));
            setFocusable(true);
            setAccessibilityDelegate(new AccessibilityDelegate() {
                @Override public void onInitializeAccessibilityNodeInfo(View h, AccessibilityNodeInfo i) {
                    super.onInitializeAccessibilityNodeInfo(h, i);
                    i.setClassName("android.widget.SeekBar");
                    i.addAction(AccessibilityNodeInfo.AccessibilityAction.ACTION_SCROLL_FORWARD); i.addAction(AccessibilityNodeInfo.AccessibilityAction.ACTION_SCROLL_BACKWARD);
                }
                @Override public boolean performAccessibilityAction(View h, int a, android.os.Bundle b) {
                    if (a != AccessibilityNodeInfo.ACTION_SCROLL_FORWARD && a != AccessibilityNodeInfo.ACTION_SCROLL_BACKWARD) return super.performAccessibilityAction(h, a, b);
                    set(Slide.this.value + (a == AccessibilityNodeInfo.ACTION_SCROLL_FORWARD ? step : -step)); done.accept(Slide.this.value); return true;
                }
            });
        }
        private void set(int v) {
            v = Math.max(least, Math.min(most, Math.round((float) (v - least) / step) * step + least));
            if (v == value) return;
            value = v;
            setContentDescription(getContentDescription().toString().split(", ")[0] + ", " + say.apply(v));
            performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK);
            invalidate(); moved.accept(v);
        }
        @Override protected void onMeasure(int w, int h) { setMeasuredDimension(MeasureSpec.getSize(w), dp(getContext(), 44)); }
        @Override protected void onDraw(Canvas c) {
            float r = dp(getContext(), 9), y = getHeight() / 2f, x = r + (getWidth() - 2 * r) * (value - least) / (most - least);
            p.setStrokeWidth(dp(getContext(), 1.5f));
            p.setColor(look(getContext()).dim); c.drawLine(r, y, getWidth() - r, y, p);
            p.setColor(look(getContext()).accent); c.drawLine(r, y, x, y, p); c.drawCircle(x, y, r, p);
        }
        @Override public boolean onTouchEvent(MotionEvent e) {
            getParent().requestDisallowInterceptTouchEvent(true);
            float r = dp(getContext(), 9);
            set(Math.round(least + (e.getX() - r) / (getWidth() - 2 * r) * (most - least)));
            if (e.getAction() == MotionEvent.ACTION_UP) done.accept(value);
            return true;
        }
    }

    /** Calls back with "up", "down", "left" or "right" on a clear swipe, or "double" on a double tap. */
    static GestureDetector gestures(Context c, Consumer<String> what) {
        return new GestureDetector(c, new GestureDetector.SimpleOnGestureListener() {
            @Override public boolean onFling(MotionEvent a, MotionEvent b, float vx, float vy) {
                if (a == null) return false;
                float dx = b.getX() - a.getX(), dy = b.getY() - a.getY();
                if (Math.abs(dx) > Math.abs(dy) * 1.5f && Math.abs(dx) > dp(c, 60)) what.accept(dx < 0 ? "left" : "right");
                else if (Math.abs(dy) > Math.abs(dx) * 1.5f && Math.abs(dy) > dp(c, 70)) what.accept(dy < 0 ? "up" : "down");
                else return false;
                return true;
            }
            @Override public boolean onDoubleTap(MotionEvent e) { what.accept("double"); return true; }
        });
    }
}
