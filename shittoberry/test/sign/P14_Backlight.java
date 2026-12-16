package sgprobe;

import net.rim.device.api.system.Backlight;

/** Signing probe: keep the screen lit (build.bat leaves it out if this needs a signature). */
public final class P14_Backlight {
    public static void main(String[] args) {
        Backlight.enable(true, 30);
    }
}
