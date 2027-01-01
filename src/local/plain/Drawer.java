package local.plain;

import android.content.Context;
import android.text.*;
import android.view.*;
import android.view.inputmethod.*;
import android.widget.*;
import java.util.*;
import java.util.function.*;
import local.plain.rules.Words;

/** A searchable list of apps with the A–Z strip. Used for the app drawer and wherever settings asks for an app. */
final class Drawer extends LinearLayout {
    private final EditText search;
    private final Letters letters;
    private final ListView list;
    private final ArrayAdapter<Apps.App> shown;
    private final Consumer<Apps.App> tap;
    private final Predicate<Apps.App> ticked;
    private final boolean full;
    private final String style;
    private boolean opening;

    /** hold may be null. ticked, when given, puts a mark beside chosen apps; full lists hidden apps too. */
    Drawer(Context c, boolean full, Predicate<Apps.App> ticked, Consumer<Apps.App> tap, Consumer<Apps.App> hold) {
        super(c);
        this.tap = tap; this.ticked = ticked; this.full = full;
        style = Store.get(c, "drawerCase", "");
        Look l = Ui.look(c);
        setOrientation(VERTICAL);
        setFocusableInTouchMode(true);
        search = new EditText(c);
        search.setHint("Search apps"); search.setHintTextColor(l.dim); search.setTextColor(l.text); search.setTextSize(26 * Look.scale(l.font));
        search.setTypeface(l.face); search.setBackground(null); search.setPadding(0, 0, 0, Ui.dp(c, 16)); search.setSingleLine();
        search.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS);
        search.setImeOptions(EditorInfo.IME_ACTION_GO);
        search.setOnEditorActionListener((v, id, e) -> { if (adapter().getCount() > 0) tap.accept(adapter().getItem(0)); return true; });
        search.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int a, int b, int n) { }
            @Override public void onTextChanged(CharSequence s, int a, int b, int n) { if (!opening) filter(true); }
            @Override public void afterTextChanged(Editable e) { }
        });
        shown = new ArrayAdapter<>(c, 0, new ArrayList<>()) {
            @Override public View getView(int i, View old, ViewGroup p) { return row(getItem(i), (TextView) old); }
        };
        list = new ListView(c);
        list.setDivider(null); list.setVerticalScrollBarEnabled(false); list.setAdapter(shown); list.setOverScrollMode(OVER_SCROLL_NEVER);
        list.setSelector(new android.graphics.drawable.ColorDrawable(0)); list.setClipToPadding(false);
        list.setOnItemClickListener((p, v, i, id) -> tap.accept(shown.getItem(i)));
        if (hold != null) list.setOnItemLongClickListener((p, v, i, id) -> { hold.accept(shown.getItem(i)); return true; });
        addView(search, Ui.wide());
        letters = new Letters(c, s -> {
            for (int i = 0; i < shown.getCount(); i++) if (Letters.of(shown.getItem(i).label).equals(s)) { list.setSelection(i); return; }
        });
        LinearLayout row = new LinearLayout(c);
        row.addView(list, new LayoutParams(0, -1, 1));
        LayoutParams strip = new LayoutParams(Ui.dp(c, 76), -1);
        strip.bottomMargin = Ui.dp(c, 12);
        row.addView(letters, strip);
        letters.setVisibility(Store.get(c, "drawerLetters", true) ? VISIBLE : INVISIBLE);
        addView(row, new LayoutParams(-1, 0, 1));
    }
    private ArrayAdapter<Apps.App> adapter() { return shown; }

    private View row(Apps.App a, TextView old) {
        Context c = getContext();
        boolean on = ticked != null && ticked.test(a);
        TextView t = old != null ? old : Ui.text(c, "", 20, Ui.look(c).text);
        t.setGravity(Gravity.CENTER_VERTICAL); t.setMinHeight(Ui.dp(c, 48));
        t.setTextColor(ticked == null || on ? Ui.look(c).text : Ui.look(c).dim);
        String name = Words.letters(a.label, style);
        t.setText((on ? "\u2713  " : "") + name + (a.work ? "  (work)" : ""));
        t.setContentDescription(name + (a.work ? ", work" : "") + (ticked == null ? "" : on ? ", chosen" : ", not chosen"));
        return t;
    }

    /** Names that start with what you typed, then names that contain it. Hidden apps only turn up when you search for them. */
    private void filter(boolean typed) {
        Context c = getContext();
        String q = search.getText().toString().trim().toLowerCase(Locale.getDefault());
        Set<String> hidden = full ? Set.of() : Store.set(c, "hidden");
        List<Apps.App> starts = new ArrayList<>(), contains = new ArrayList<>();
        for (Apps.App a : Apps.all(c)) {
            if (q.length() < 3 && hidden.contains(a.key)) continue;
            String l = a.label.toLowerCase(Locale.getDefault());
            if (l.startsWith(q)) starts.add(a); else if (l.contains(q)) contains.add(a);
        }
        shown.clear(); shown.addAll(starts); shown.addAll(contains);
        Set<String> used = new LinkedHashSet<>();
        if (q.isEmpty()) for (Apps.App a : starts) used.add(Letters.of(a.label));
        letters.set(used);
        if (typed && ticked == null && !q.isEmpty() && shown.getCount() == 1 && Store.get(c, "drawerJump", false)) tap.accept(shown.getItem(0));
    }

    void refresh() { filter(false); }

    /** From the top with an empty search box. */
    void open(boolean keyboard) {
        opening = true; search.setText(""); opening = false;
        filter(false);
        list.setSelection(0);
        if (!keyboard) { requestFocus(); return; } // Not the search box, so the keyboard waits until you tap it.
        search.requestFocus();
        search.post(() -> getContext().getSystemService(InputMethodManager.class).showSoftInput(search, 0));
    }
    void hideKeyboard() { getContext().getSystemService(InputMethodManager.class).hideSoftInputFromWindow(getWindowToken(), 0); }
    boolean atTop() { return !list.canScrollVertically(-1); }
    void bottom(int px) { list.setPadding(0, 0, 0, px); ((LayoutParams) letters.getLayoutParams()).bottomMargin = px + Ui.dp(getContext(), 8); letters.requestLayout(); }
}
