package sg;

import java.util.Vector;

/**
 * Picks and switches the audio output: WAV (MMAPI, plays the real synth) if present, then MIDI
 * and TONE (RIM Alert API). Thread-safe: called from the render thread and the UI thread.
 */
public final class AudioOut {

    private final Vector outs = new Vector();
    private int cur = 0;
    private String error;
    private String mmapiError;

    public AudioOut() {
        try {
            // by name, so this class does not link against MMAPI
            outs.addElement((Sound) Class.forName("sg.MmapiSound").newInstance());
        } catch (Throwable t) {
            mmapiError = t.toString();
        }
        if (AlertSound.hasMidi()) {
            outs.addElement(new AlertSound(true));
        }
        outs.addElement(new AlertSound(false)); // TONE: always offered, error shows if missing
    }

    private Sound sound() {
        return (Sound) outs.elementAt(cur);
    }

    public synchronized String name() {
        return sound().name();
    }

    public synchronized boolean needsWav() {
        return sound().needsWav();
    }

    /** Switches to the next output; returns its name. */
    public synchronized String next() {
        sound().stop();
        cur = (cur + 1) % outs.size();
        return sound().name();
    }

    /** Last error text, or null. */
    public synchronized String error() {
        return error;
    }

    public synchronized void play(int note, int[] p, boolean loop, byte[] wav) {
        error = null;
        try {
            sound().play(note, p, loop, wav);
        } catch (Throwable t) {
            error = t.toString();
        }
    }

    public synchronized void stop() {
        sound().stop();
    }

    /** Probe line: which outputs exist and what they support. */
    public synchronized String info() {
        StringBuffer b = new StringBuffer();
        for (int i = 0; i < outs.size(); i++) {
            if (i > 0) {
                b.append(' ');
            }
            b.append(((Sound) outs.elementAt(i)).info());
        }
        if (mmapiError != null) {
            b.append(" no-mmapi");
        }
        return b.toString();
    }
}
