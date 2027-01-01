package local.plain;

import android.content.Context;
import android.text.*;
import android.text.style.*;
import android.view.*;
import android.widget.*;
import java.util.*;
import java.util.function.*;
import local.plain.rules.*;

/** The home page itself: clock, your lines, and the bottom row. Also drawn small, as the preview in settings. */
final class HomeView extends LinearLayout {
    final ScrollView scroll;
    final LinearLayout lines;

    static int side(Context c) {
        switch (Store.get(c, "align", "left")) { case "center": return Gravity.CENTER_HORIZONTAL; case "right": return Gravity.END; default: return Gravity.START; }
    }

    /** tap and hold get the line that was touched and its list. note is an extra line under the clock, or null. */
    HomeView(Context c, String note, Runnable onNote, BiConsumer<Store.Item, String> tap, BiConsumer<Store.Item, String> hold) {
        super(c);
        setOrientation(VERTICAL);
        int side = side(c);
        setGravity(side);
        addView(new Clock(c), Ui.wide());
        if (note != null) {
            TextView t = Ui.button(c, note, 15, Ui.look(c).text, onNote);
            t.setPadding(0, Ui.dp(c, 12), 0, 0); t.setGravity(side | Gravity.CENTER_VERTICAL);
            addView(t, Ui.wide());
        }
        lines = Ui.column(c);
        String place = Store.get(c, "place", "middle");
        lines.setGravity(side | (place.equals("top") ? Gravity.TOP : place.equals("bottom") ? Gravity.BOTTOM : Gravity.CENTER_VERTICAL));
        lines.setPadding(0, Ui.dp(c, 20), 0, Ui.dp(c, 12));
        int size = Store.get(c, "size", 26);
        for (Store.Item i : Store.items(c, "homeItems")) add(lines, i, "homeItems", size, tap, hold, side);
        scroll = new ScrollView(c);
        scroll.setFillViewport(true); scroll.setVerticalScrollBarEnabled(false); scroll.setOverScrollMode(OVER_SCROLL_NEVER);
        scroll.addView(lines);
        addView(scroll, new LayoutParams(-1, 0, 1));

        List<Store.Item> dock = Store.items(c, "dockItems");
        if (dock.isEmpty()) return;
        // On one row that scrolls if it gets long.
        LinearLayout row = new LinearLayout(c);
        for (Store.Item i : dock) add(row, i, "dockItems", 16, tap, hold, side);
        HorizontalScrollView s = new HorizontalScrollView(c);
        s.setHorizontalScrollBarEnabled(false); s.setOverScrollMode(OVER_SCROLL_NEVER);
        s.addView(row);
        addView(s, new LayoutParams(-2, -2));
    }

    private static void add(LinearLayout to, Store.Item i, String list, float sp, BiConsumer<Store.Item, String> tap, BiConsumer<Store.Item, String> hold, int side) {
        Context c = to.getContext();
        String name = Actions.name(c, i.spec);
        if (name == null) return; // Not installed right now; it comes back with the app.
        name = Words.letters(i.label.isEmpty() ? name : i.label, Store.get(c, "homeCase", ""));
        TextView t = Ui.button(c, "", sp, Ui.look(c).text, () -> tap.accept(i, list));
        boolean home = list.equals("homeItems");
        t.setText(home ? with(c, name, left(c, i.spec)) : name);
        t.setGravity(side | Gravity.CENTER_VERTICAL);
        int gap = home ? new int[]{0, 5, 11}[Store.get(c, "gap", 1)] : 0;
        if (home) { t.setMinHeight(Ui.dp(c, 44)); t.setPadding(0, Ui.dp(c, gap), 0, Ui.dp(c, gap)); }
        else t.setPadding(side == Gravity.END ? Ui.dp(c, 16) : 0, 0, side == Gravity.END ? 0 : Ui.dp(c, 16), 0);
        t.setOnLongClickListener(v -> { hold.accept(i, list); return true; });
        StateListAnimatorFade.on(t);
        to.addView(t, new LayoutParams(-2, -2));
    }

    /** "12 min left", with steps towards the reward, for an app with a limit. */
    private static String left(Context c, String spec) {
        if (!spec.startsWith("app:")) return "";
        Apps.App a = Apps.find(c, spec.substring(4));
        if (a == null || !Store.limits(c).containsKey(a.pkg())) return "";
        int min = Limit.minutes(Store.left(c, a.pkg()));
        return (min == 0 ? "done" : min + " min left") + (!Store.walking(c) || Store.walked(c) ? "" : ",  " + Store.steps(c).on(Store.today()) + "/" + Store.goal(c) + " steps");
    }
    private static CharSequence with(Context c, String s, String note) {
        if (note.isEmpty()) return s;
        SpannableString t = new SpannableString(s + "   " + note);
        t.setSpan(new RelativeSizeSpan(0.55f), s.length(), t.length(), 0);
        t.setSpan(new ForegroundColorSpan(Ui.look(c).dim), s.length(), t.length(), 0);
        return t;
    }

    /** Words fade a little under the finger. */
    private static final class StateListAnimatorFade {
        static void on(View v) {
            android.animation.StateListAnimator s = new android.animation.StateListAnimator();
            s.addState(new int[]{android.R.attr.state_pressed}, android.animation.ObjectAnimator.ofFloat(v, "alpha", 0.45f).setDuration(40));
            s.addState(new int[]{}, android.animation.ObjectAnimator.ofFloat(v, "alpha", 1f).setDuration(160));
            v.setStateListAnimator(s);
        }
    }

    /** The home page as it will look, shrunk to fit. Touches do nothing. */
    static final class Preview extends FrameLayout {
        private final float scale = 0.46f;
        private final FrameLayout page;
        Preview(Context c) {
            super(c);
            page = new FrameLayout(c);
            addView(page);
            setOutlineProvider(new ViewOutlineProvider() {
                @Override public void getOutline(View v, android.graphics.Outline o) { o.setRoundRect(0, 0, v.getWidth(), v.getHeight(), Ui.dp(c, 22)); }
            });
            setClipToOutline(true);
            setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS);
            refresh();
        }
        void refresh() {
            Context c = getContext();
            page.removeAllViews();
            page.setBackground(Wall.now(c));
            HomeView h = new HomeView(c, null, null, (i, l) -> { }, (i, l) -> { });
            h.setPadding(Ui.side(c), Ui.dp(c, 52), Ui.side(c), Ui.dp(c, 30));
            page.addView(h);
            setForeground(Ui.box(c, 0, Tint.mix(Ui.look(c).back, Ui.look(c).text, 0.25), 22));
        }
        private int fullW() { return getResources().getDisplayMetrics().widthPixels; }
        private int fullH() { return Math.round(fullW() * 1.9f); }
        @Override protected void onMeasure(int w, int h) {
            page.measure(MeasureSpec.makeMeasureSpec(fullW(), MeasureSpec.EXACTLY), MeasureSpec.makeMeasureSpec(fullH(), MeasureSpec.EXACTLY));
            setMeasuredDimension(Math.round(fullW() * scale), Math.round(fullH() * scale));
        }
        @Override protected void onLayout(boolean ch, int l, int t, int r, int b) {
            page.layout(0, 0, fullW(), fullH());
            page.setPivotX(0); page.setPivotY(0); page.setScaleX(scale); page.setScaleY(scale);
        }
        @Override public boolean onInterceptTouchEvent(MotionEvent e) { return true; }
    }
}
