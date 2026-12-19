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
    // the next ARM step, made ready while the current one still sounds (see prepare)
    private Player pending;
    private byte[] pendingWav;
    private int level = 80;

    public void volume(int v) {
        level = v;
        setLevel(player, v);
        setLevel(pending, v);
    }

    /**
     * Realizes and prefetches the player for wav now, while the current one plays, so that
     * play(wav) later only has to start it: the swap happens on time, and the old clip is never
     * caught after it has wrapped round to its start (that cut was the faint click).
     */
    public void prepare(byte[] wav, boolean loop) {
        close(pending);
        pending = null;
        pendingWav = null;
        try {
            pending = ready(wav, loop, level);
            pendingWav = wav;
        } catch (Throwable t) {
            pending = null; // one player at a time on this phone: play() makes it the old way
        }
    }

    private static void setLevel(Player pl, int v) {
        if (pl == null) {
            return;
        }
        try {
            VolumeControl vc = (VolumeControl) pl.getControl("VolumeControl");
            if (vc != null) {
                vc.setLevel(v);
            }
        } catch (Throwable t) {
            // volume control is optional
        }
    }

    public String name() {
        return "WAV";
    }

    public boolean needsWav() {
        return true;
    }

    public void play(int note, int[] p, boolean loop, byte[] wav) throws Exception {
        // the next player is made ready while the old one still sounds, then they swap at once:
        // no silence between two ARM steps (realize + prefetch can take a while on the 8707)
        Player next = null;
        if (pending != null && pendingWav == wav) {
            next = pending; // ready since the step before: start it at once
        } else {
            close(pending);
            try {
                next = ready(wav, loop, level);
            } catch (Exception e) {
                // some phones prefetch only one player at a time: free the old one and try again
                close(next);
                stop();
                next = ready(wav, loop, level);
            }
        }
        pending = null;
        pendingWav = null;
        Player old = player;
        player = next;
        // the new one first, then the old one goes (it is in its fade-out by now): no gap
        try {
            next.start();
        } catch (Exception e) {
            // this phone plays one at a time: free the old one and start again
            close(old);
            old = null;
            try {
                next.start();
            } catch (Exception e2) {
                stop();
                throw e2;
            }
        }
        close(old);
    }

    private static Player ready(byte[] wav, boolean loop, int level) throws Exception {
        Player pl = Manager.createPlayer(new ByteArrayInputStream(wav), "audio/x-wav");
        try {
            pl.realize();
            pl.prefetch();
            setLevel(pl, level);
            if (loop) {
                pl.setLoopCount(-1);
            }
            return pl;
        } catch (Exception e) {
            close(pl);
            throw e;
        }
    }

    private static void close(Player pl) {
        if (pl == null) {
            return;
        }
        try {
            pl.stop();
        } catch (Throwable t) {
            // ignore
        }
        try {
            pl.close();
        } catch (Throwable t) {
            // ignore
        }
    }

    public void stop() {
        close(player);
        player = null;
        close(pending);
        pending = null;
        pendingWav = null;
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
