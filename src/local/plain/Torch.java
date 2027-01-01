package local.plain;

import android.content.Context;
import android.hardware.camera2.*;
import android.os.*;

/** The phone's torch, kept in step with the switch in quick settings. */
final class Torch {
    static boolean on;
    private static String camera;
    private static Runnable changed;

    private static boolean ready(Context c) {
        if (camera != null) return true;
        CameraManager m = c.getApplicationContext().getSystemService(CameraManager.class);
        try {
            for (String id : m.getCameraIdList())
                if (Boolean.TRUE.equals(m.getCameraCharacteristics(id).get(CameraCharacteristics.FLASH_INFO_AVAILABLE))) { camera = id; break; }
        } catch (CameraAccessException | IllegalArgumentException e) { return false; }
        if (camera == null) return false;
        m.registerTorchCallback(new CameraManager.TorchCallback() {
            @Override public void onTorchModeChanged(String id, boolean lit) { if (id.equals(camera)) { on = lit; if (changed != null) changed.run(); } }
        }, new Handler(Looper.getMainLooper()));
        return true;
    }
    /** Called whenever the torch goes on or off. Null to stop. */
    static void watch(Context c, Runnable r) { changed = r; if (r != null) ready(c); }

    static void toggle(Context c) {
        try {
            if (!ready(c)) { Actions.say(c, "No torch on this phone"); return; }
            c.getSystemService(CameraManager.class).setTorchMode(camera, !on);
            on = !on;
        } catch (CameraAccessException | IllegalArgumentException e) { Actions.say(c, "Torch is busy"); }
    }
}
