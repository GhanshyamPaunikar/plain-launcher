package local.plain;

import android.app.admin.*;
import android.content.*;

/** Being a device admin app uses no admin powers; Android just won't uninstall one. */
public class Admin extends DeviceAdminReceiver {
    static void letGo(Context c) {
        DevicePolicyManager d = c.getSystemService(DevicePolicyManager.class);
        ComponentName me = new ComponentName(c, Admin.class);
        if (d.isAdminActive(me)) d.removeActiveAdmin(me);
    }
    @Override public CharSequence onDisableRequested(Context c, Intent i) { return "Strict mode keeps Plain on. Open Plain's settings and choose Strict mode to ask to switch it off."; }
}
