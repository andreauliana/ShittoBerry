package sg;

import java.io.ByteArrayInputStream;
import javax.microedition.media.Manager;
import javax.microedition.media.Player;
import javax.microedition.media.control.VolumeControl;

/**
 * WAV playback through MMAPI (javax.microedition.media). Only this class refers to MMAPI:
 * AudioOut creates it with Class.forName, and "build.bat lite" leaves it out of the .cod.
 */
public final class MmapiSound extends Sound {

    private Player player;

    public String name() {
        return "WAV";
    }

    public boolean needsWav() {
        return true;
    }

    public void play(int note, int[] p, boolean loop, byte[] wav) throws Exception {
        stop();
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
        } catch (Exception e) {
            stop();
            throw e;
        }
    }

    public void stop() {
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

    public String info() {
        try {
            String[] ct = Manager.getSupportedContentTypes(null);
            boolean wav = false;
            boolean midi = false;
            for (int i = 0; ct != null && i < ct.length; i++) {
                if (ct[i].indexOf("wav") >= 0) {
                    wav = true;
                }
                if (ct[i].indexOf("midi") >= 0) {
                    midi = true;
                }
            }
            return "mmapi wav " + (wav ? "Y" : "N") + " midi " + (midi ? "Y" : "N");
        } catch (Throwable t) {
            return "mmapi ERR " + t;
        }
    }
}
