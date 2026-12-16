package sg;

import net.rim.device.api.system.DeviceInfo;

/**
 * Battery level for the top bar, e.g. "87%". Built in only if build.bat finds that
 * DeviceInfo needs no RIM signature on this JDE (probe test/sign/P13_Battery.java);
 * the screen loads it with Class.forName, so without it the app shows the clock only.
 */
public final class Battery {
    public String toString() {
        try {
            int l = DeviceInfo.getBatteryLevel();
            return (l < 0 || l > 100) ? "" : l + "%";
        } catch (Throwable t) {
            return "";
        }
    }
}
