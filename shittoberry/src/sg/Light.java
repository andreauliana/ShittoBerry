package sg;

import net.rim.device.api.system.Backlight;

/**
 * Keeps the screen lit while ShittoBerry plays (the 8707 turns it off after a few seconds).
 * Built in only if build.bat finds that Backlight needs no RIM signature on this JDE (probe
 * test/sign/P14_Backlight.java); the screen loads it with Class.forName and calls run()
 * every few seconds, so without it the phone just uses its own backlight timeout.
 */
public final class Light implements Runnable {
    public void run() {
        try {
            Backlight.enable(true, 10); // on for 10 s more; refreshed every 3 s while a sound plays
        } catch (Throwable t) {
            // not available: the phone's own timeout applies
        }
    }
}
