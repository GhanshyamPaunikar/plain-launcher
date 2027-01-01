package local.plain;

import android.app.Activity;
import android.content.Intent;
import android.os.Bundle;
import android.view.*;
import android.widget.*;
import java.util.*;
import local.plain.rules.Theme;

/** The first five minutes: a look, a few apps, the home button, and the extras if you want them. */
public class WelcomeActivity extends Activity {
    private int step;
    private Drawer drawer;

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        Migrate.run(this);
        step = b == null ? 0 : b.getInt("step");
        if (Store.items(this, "homeItems").isEmpty()) {
            List<Store.Item> l = new ArrayList<>();
            for (String s : Apps.starters(this)) l.add(new Store.Item(s, ""));
            Store.items(this, "homeItems", l);
        }
    }
    @Override protected void onSaveInstanceState(Bundle b) { super.onSaveInstanceState(b); b.putInt("step", step); }
    @Override protected void onResume() { super.onResume(); build(); }
    @Override public void onBackPressed() { if (step == 0) super.onBackPressed(); else go(step - 1); }
    @Override protected void onActivityResult(int request, int result, Intent data) { SettingsActivity.homeAnswer(this, request, result); }
    private void go(int to) { step = to; build(); }

    private void build() {
        Look l = Ui.look(this);
        LinearLayout root = Ui.column(this), foot = Ui.column(this);
        drawer = null;
        switch (step) {
            case 0:
                root.addView(Ui.space(this));
                say(root, "Plain", 64); note(root, "Your phone, as a short list of words. Everything still works. It just stops pulling at you.");
                root.addView(Ui.space(this));
                foot.addView(Ui.solid(this, "Set it up", () -> go(1)), Ui.wide());
                break;
            case 1:
                say(root, "Pick a look", 38); note(root, "You can change every part of it later.");
                GridLayout g = new GridLayout(this);
                g.setColumnCount(2);
                int w = (getResources().getDisplayMetrics().widthPixels - 2 * Ui.side(this) - Ui.dp(this, 12)) / 2, i = 0;
                for (Theme t : Theme.ALL) {
                    TextView v = new TextView(this);
                    v.setText(t.name); v.setTextSize(21 * Look.scale(t.font)); v.setTypeface(Look.face(this, t.font)); v.setTextColor(t.text); v.setGravity(Gravity.CENTER_VERTICAL); v.setPadding(Ui.dp(this, 20), 0, 0, 0);
                    boolean on = Store.get(this, "theme", "plain").equals(t.id);
                    v.setBackground(Ui.box(this, t.back, on ? l.text : local.plain.rules.Tint.mix(t.back, t.text, 0.25), 18));
                    v.setSelected(on);
                    v.setOnClickListener(x -> { Look.choose(this, t.id); build(); });
                    GridLayout.LayoutParams p = new GridLayout.LayoutParams();
                    p.setGravity(Gravity.TOP); p.width = w; p.height = Ui.dp(this, 76); p.bottomMargin = Ui.dp(this, 12); p.rightMargin = i++ % 2 == 0 ? Ui.dp(this, 12) : 0;
                    g.addView(v, p);
                }
                ScrollView s = new ScrollView(this); s.setVerticalScrollBarEnabled(false); s.addView(g);
                root.addView(s, new LinearLayout.LayoutParams(-1, 0, 1));
                foot.addView(Ui.solid(this, "Next", () -> go(2)), Ui.wide());
                break;
            case 2:
                say(root, "What do you need?", 38); note(root, "These go on your home page. Five or six is plenty; the rest are one swipe away.");
                drawer = new Drawer(this, true, a -> Store.indexOf(Store.items(this, "homeItems"), a.spec()) >= 0, a -> { Store.toggleItem(this, "homeItems", a.spec()); drawer.refresh(); }, null);
                root.addView(drawer, new LinearLayout.LayoutParams(-1, 0, 1));
                drawer.open(false);
                foot.addView(Ui.solid(this, "Next", () -> { drawer.hideKeyboard(); go(3); }), Ui.wide());
                break;
            case 3:
                root.addView(Ui.space(this));
                boolean home = HomeActivity.isHome(this);
                say(root, home ? "Plain is your home page" : "Make Plain your home page", 38);
                note(root, home ? "The Home button now brings you here. You can go back to your old one any time in the phone's settings." : "Then the Home button brings you here. Your old home page isn't deleted, and you can switch back any time.");
                root.addView(Ui.space(this));
                foot.addView(Ui.solid(this, home ? "Next" : "Choose Plain", () -> { if (home) go(4); else SettingsActivity.askHome(this); }), Ui.wide());
                if (!home) skip(foot, "Later", 4);
                break;
            case 4:
                root.addView(Ui.space(this));
                boolean on = Store.guarding(this);
                say(root, on ? "The extras are on" : "Want the extras?", 38);
                note(root, on ? "You can now map the volume and power buttons, limit apps, and use Plain's lock screen." : "Map the volume and power buttons, limit apps, and use Plain's lock screen. These need one Android permission, and you can add it later.");
                root.addView(Ui.space(this));
                foot.addView(Ui.solid(this, on ? "Next" : "Turn them on", () -> { if (on) go(5); else SettingsActivity.askGuard(this); }), Ui.wide());
                if (!on) skip(foot, "Skip", 5);
                break;
            default:
                root.addView(Ui.space(this));
                say(root, "That's it", 38);
                note(root, "Swipe up for all your apps.\n\nHold an empty part of the home page to change anything.\n\nHold an app's name to rename it, limit it or take it away.");
                root.addView(Ui.space(this));
                foot.addView(Ui.solid(this, "Go to my home page", () -> {
                    Store.put(this, "welcomed", true);
                    startActivity(HomeActivity.intent(this).putExtra("show", ""));
                    finish();
                }), Ui.wide());
        }
        root.addView(foot, Ui.wide());
        int side = Ui.side(this);
        Ui.page(this, root, step == 2 ? new android.graphics.drawable.ColorDrawable(l.back) : Wall.now(this), (top, bottom) -> {
            root.setPadding(side, top + Ui.dp(this, 36), step == 2 ? 0 : side, bottom + Ui.dp(this, 20));
            foot.setPadding(0, Ui.dp(this, 12), step == 2 ? side : 0, 0);
        });
    }
    private void skip(LinearLayout to, String s, int step) { TextView t = Ui.button(this, s, 17, Ui.look(this).dim, () -> go(step)); t.setGravity(Gravity.CENTER); to.addView(t, Ui.wide()); }
    private void say(LinearLayout to, String s, float size) { TextView t = Ui.text(this, s, size, Ui.look(this).text); t.setAccessibilityHeading(true); to.addView(t, Ui.wide()); }
    private void note(LinearLayout to, String s) { TextView t = Ui.text(this, s, 18, Ui.look(this).dim); t.setLineSpacing(Ui.dp(this, 6), 1); t.setPadding(0, Ui.dp(this, 14), step == 2 ? Ui.side(this) : 0, Ui.dp(this, 24)); to.addView(t, Ui.wide()); }
}
