package sgprobe;

import net.rim.device.api.system.DeviceInfo;

/** Signing probe: battery level for the top bar (build.bat leaves it out if this needs a signature). */
public final class P13_Battery {
    public static void main(String[] args) {
        int l = DeviceInfo.getBatteryLevel();
        if (l < -1) {
            System.out.println(l);
        }
    }
}
