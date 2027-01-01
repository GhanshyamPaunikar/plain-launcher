package local.plain;

import android.app.Dialog;
import android.content.Context;
import android.graphics.Color;
import android.graphics.drawable.*;
import android.text.InputType;
import android.view.*;
import android.widget.*;
import java.util.function.Consumer;

/** A panel that comes up from the bottom, in the theme's colours: a question, a list of choices, or both. */
final class Sheet {
    private final Context c;
    private final Dialog d;
    private final LinearLayout body;
    private LinearLayout foot;

    Sheet(Context c, String title) {
        this.c = c;
        d = new Dialog(c, android.R.style.Theme_DeviceDefault_NoActionBar);
        d.requestWindowFeature(Window.FEATURE_NO_TITLE);
        body = Ui.column(c);
        int s = Ui.dp(c, 28);
        body.setPadding(s, Ui.dp(c, 28), s, Ui.dp(c, 16));
        TextView t = Ui.text(c, title, 24, Ui.look(c).text);
        t.setPadding(0, 0, 0, Ui.dp(c, 12));
        t.setAccessibilityHeading(true);
        body.addView(t);
    }

    Sheet say(String s) {
        TextView t = Ui.note(c, s);
        t.setPadding(0, 0, 0, Ui.dp(c, 12));
        body.addView(t);
        return this;
    }
    Sheet add(View v) { body.addView(v, Ui.wide()); return this; }

    Sheet option(String name, Runnable r) { return option(name, null, r); }
    Sheet option(String name, String more, Runnable r) {
        LinearLayout row = Ui.column(c);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setMinimumHeight(Ui.dp(c, 52));
        row.setPadding(0, Ui.dp(c, 8), 0, Ui.dp(c, 8));
        row.addView(Ui.text(c, name, 19, Ui.look(c).text));
        if (more != null) { TextView m = Ui.text(c, more, 14, Ui.look(c).dim); m.setPadding(0, Ui.dp(c, 5), 0, 0); row.addView(m); }
        row.setOnClickListener(v -> { d.dismiss(); r.run(); });
        Ui.ripple(row);
        body.addView(row, Ui.wide());
        return this;
    }

    /** The choice on the right is the one most people want. */
    Sheet buttons(String no, Runnable onNo, String yes, Runnable onYes) {
        foot = Ui.line(c);
        foot.setPadding(0, Ui.dp(c, 12), 0, Ui.dp(c, 4));
        foot.addView(Ui.button(c, no, 17, Ui.look(c).dim, () -> { d.dismiss(); if (onNo != null) onNo.run(); }), Ui.rest());
        foot.addView(Ui.solid(c, yes, () -> { d.dismiss(); if (onYes != null) onYes.run(); }));
        body.addView(foot, Ui.wide());
        return this;
    }

    /** Asks for a line of text. */
    static void ask(Context c, String title, String hint, String now, Consumer<String> then) {
        EditText e = new EditText(c);
        e.setText(now); e.setHint(hint); e.setSelection(e.length()); e.setSingleLine();
        e.setTextColor(Ui.look(c).text); e.setHintTextColor(Ui.look(c).dim); e.setTypeface(Ui.look(c).face); e.setTextSize(22);
        e.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_CAP_SENTENCES | InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS);
        e.setBackgroundTintList(android.content.res.ColorStateList.valueOf(Ui.look(c).dim));
        Sheet s = new Sheet(c, title).add(e).buttons("Cancel", null, "Save", () -> then.accept(e.getText().toString().trim()));
        s.d.getWindow().setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_STATE_VISIBLE | WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE);
        s.show();
        e.requestFocus();
    }

    Dialog show() {
        ScrollView scroll = new ScrollView(c);
        scroll.addView(body);
        GradientDrawable g = Ui.box(c, Ui.look(c).card, 0, 0);
        float r = Ui.dp(c, 26);
        g.setCornerRadii(new float[]{r, r, r, r, 0, 0, 0, 0});
        scroll.setBackground(g);
        scroll.setClipToOutline(true);
        scroll.setOnApplyWindowInsetsListener((v, i) -> { v.setPadding(0, 0, 0, i.getSystemWindowInsetBottom()); return i; });
        d.setContentView(scroll, new ViewGroup.LayoutParams(-1, -2));
        Window w = d.getWindow();
        w.setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
        w.setLayout(Math.min(c.getResources().getDisplayMetrics().widthPixels, Ui.dp(c, 600)), -2);
        w.setGravity(Gravity.BOTTOM);
        w.setNavigationBarColor(Color.TRANSPARENT);
        w.getDecorView().setSystemUiVisibility(View.SYSTEM_UI_FLAG_LAYOUT_STABLE | View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION | (Ui.look(c).light ? View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR : 0));
        w.addFlags(WindowManager.LayoutParams.FLAG_DIM_BEHIND);
        w.setDimAmount(0.55f);
        w.setWindowAnimations(android.R.style.Animation_InputMethod);
        d.setCanceledOnTouchOutside(true);
        d.show();
        return d;
    }
}
