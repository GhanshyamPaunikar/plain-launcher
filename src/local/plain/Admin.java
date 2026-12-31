package local.plain;

import android.app.admin.*;
import android.content.*;

/** Being a phone admin app uses no admin powers; Android just won't uninstall one. */
public class Admin extends DeviceAdminReceiver {
    static void letGo(Context c) {
        DevicePolicyManager d = c.getSystemService(DevicePolicyManager.class);
        ComponentName me = new ComponentName(c, Admin.class);
        if (d.isAdminActive(me)) d.removeActiveAdmin(me);
    }
    @Override public CharSequence onDisableRequested(Context c, Intent i) { return "Strict mode keeps Plain on. Hold any app name on the home screen to ask to switch it off."; }
}
