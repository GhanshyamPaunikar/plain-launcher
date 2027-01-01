package local.plain;

import android.app.Activity;
import android.os.Bundle;

/** Holding the power button, once Plain is the phone's assistant app. Nothing to see: it does your action and goes. */
public class AssistActivity extends Activity {
    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        String spec = Triggers.get(this, "powerHold");
        if (spec.isEmpty()) SettingsActivity.open(this, "buttons");
        else if (GuardService.running != null) GuardService.running.press(spec);
        else Actions.run(getApplicationContext(), spec);
        finish();
    }
}
