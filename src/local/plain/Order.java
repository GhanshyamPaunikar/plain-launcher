package local.plain;

import android.content.Context;
import android.graphics.*;
import android.os.Bundle;
import android.view.*;
import android.view.accessibility.AccessibilityNodeInfo;
import android.widget.*;
import java.util.*;
import java.util.function.*;

/** A short list you can drag into order by the handle on the right. */
final class Order extends LinearLayout {
    private final List<Store.Item> items;
    private final Consumer<List<Store.Item>> save;

    Order(Context c, List<Store.Item> items, Consumer<Store.Item> tap, Consumer<List<Store.Item>> save) {
        super(c);
        this.items = items; this.save = save;
        setOrientation(VERTICAL);
        for (Store.Item i : items) addView(row(i, tap), Ui.wide());
    }

    private View row(Store.Item i, Consumer<Store.Item> tap) {
        Context c = getContext();
        LinearLayout row = Ui.line(c);
        String name = Actions.name(c, i.spec);
        TextView t = Ui.button(c, i.label.isEmpty() ? name == null ? "Not installed" : name : i.label, 19, name == null ? Ui.look(c).dim : Ui.look(c).text, () -> tap.accept(i));
        row.addView(t, Ui.rest());
        View handle = new View(c) {
            private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
            @Override protected void onDraw(Canvas k) {
                p.setColor(Ui.look(getContext()).dim); p.setStrokeWidth(Ui.dp(getContext(), 1.5f));
                float w = Ui.dp(getContext(), 18), x = getWidth() - w, y = getHeight() / 2f, g = Ui.dp(getContext(), 3);
                k.drawLine(x, y - g, x + w, y - g, p); k.drawLine(x, y + g, x + w, y + g, p);
            }
        };
        handle.setContentDescription("Move " + t.getText());
        handle.setOnTouchListener(new Drag(row));
        handle.setAccessibilityDelegate(new AccessibilityDelegate() {
            @Override public void onInitializeAccessibilityNodeInfo(View v, AccessibilityNodeInfo n) {
                super.onInitializeAccessibilityNodeInfo(v, n);
                n.addAction(new AccessibilityNodeInfo.AccessibilityAction(AccessibilityNodeInfo.ACTION_SCROLL_BACKWARD, "Move up"));
                n.addAction(new AccessibilityNodeInfo.AccessibilityAction(AccessibilityNodeInfo.ACTION_SCROLL_FORWARD, "Move down"));
            }
            @Override public boolean performAccessibilityAction(View v, int a, Bundle b) {
                int at = indexOfChild(row), to = a == AccessibilityNodeInfo.ACTION_SCROLL_BACKWARD ? at - 1 : a == AccessibilityNodeInfo.ACTION_SCROLL_FORWARD ? at + 1 : -1;
                if (to < 0 || to >= getChildCount()) return super.performAccessibilityAction(v, a, b);
                move(at, to); save.accept(items); return true;
            }
        });
        row.addView(handle, new LayoutParams(Ui.dp(c, 56), Ui.dp(c, 48)));
        return row;
    }

    private void move(int from, int to) {
        View v = getChildAt(from);
        removeViewAt(from); addView(v, to);
        items.add(to, items.remove(from));
    }

    /** The row follows the finger and the others slide out of its way; the list itself changes when you let go. */
    private final class Drag implements OnTouchListener {
        private final View row;
        private float start;
        private int from, to;
        Drag(View row) { this.row = row; }
        @Override public boolean onTouch(View v, MotionEvent e) {
            int h = row.getHeight(), n = getChildCount();
            switch (e.getActionMasked()) {
                case MotionEvent.ACTION_DOWN:
                    start = e.getRawY(); from = to = indexOfChild(row);
                    getParent().requestDisallowInterceptTouchEvent(true);
                    row.performHapticFeedback(HapticFeedbackConstants.LONG_PRESS);
                    row.setAlpha(0.6f);
                    return true;
                case MotionEvent.ACTION_MOVE:
                    float by = Math.max(-from * h, Math.min((n - 1 - from) * h, e.getRawY() - start));
                    row.setTranslationY(by);
                    int now = from + Math.round(by / h);
                    if (now == to) return true;
                    to = now;
                    row.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK);
                    for (int i = 0; i < n; i++) if (i != from) getChildAt(i).animate().translationY(i > from && i <= to ? -h : i < from && i >= to ? h : 0).setDuration(110).start();
                    return true;
                case MotionEvent.ACTION_UP: case MotionEvent.ACTION_CANCEL:
                    for (int i = 0; i < n; i++) { getChildAt(i).animate().cancel(); getChildAt(i).setTranslationY(0); }
                    row.setAlpha(1);
                    if (to != from) { move(from, to); save.accept(items); }
                    return true;
                default: return false;
            }
        }
    }
}
