package sg;

import java.io.ByteArrayInputStream;
import javax.microedition.media.Manager;
import javax.microedition.media.Player;
import javax.microedition.media.control.VolumeControl;

/** One-voice WAV playback through MMAPI (javax.microedition.media). Thread-safe: called from the render thread and the UI thread. */
public final class AudioOut {

    private Player player;
    private String error;

    /** Last error text, or null. */
    public synchronized String error() {
        return error;
    }

    public synchronized void play(byte[] wav, boolean loop) {
        stop();
        error = null;
        try {
            player = Manager.createPlayer(new ByteArrayInputStream(wav), "audio/x-wav");
            player.realize();
            player.prefetch();
            try {
                VolumeControl vc = (VolumeControl) player.getControl("VolumeControl");
                if (vc != null) {
                    vc.setLevel(100);
                }
            } catch (Throwable t) {
                // volume control is optional
            }
            if (loop) {
                player.setLoopCount(-1);
            }
            player.start();
        } catch (Throwable t) {
            error = t.toString();
            player = null;
        }
    }

    public synchronized void stop() {
        if (player != null) {
            try {
                player.stop();
            } catch (Throwable t) {
                // ignore
            }
            try {
                player.close();
            } catch (Throwable t) {
                // ignore
            }
            player = null;
        }
    }
}
