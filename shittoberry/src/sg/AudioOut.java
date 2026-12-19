package sg;

import java.util.Vector;

/**
 * Picks and switches the audio output: WAV (MMAPI, plays the real synth) if present, then MIDI
 * and TONE (RIM Alert API) if present. Thread-safe: called from the render thread and the UI thread.
 */
public final class AudioOut {

    private final Vector outs = new Vector();
    private int cur = 0;
    private String error;
    private String missing;

    public AudioOut() {
        // by name, so this class links against neither MMAPI nor the Alert API
        add("sg.MmapiSound");
        add("sg.AlertSound");
        if (outs.size() == 0) {
            outs.addElement(new Silent());
        }
    }

    private void add(String cls) {
        try {
            Sound[] s = ((Sound) Class.forName(cls).newInstance()).all();
            for (int i = 0; i < s.length; i++) {
                outs.addElement(s[i]);
            }
        } catch (Throwable t) {
            missing = (missing == null ? "" : missing + " ") + "no-" + cls.substring(3);
        }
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

    /** The next clip, made ready while the current one plays (errors only mean "not ahead"). */
    public synchronized void prepare(byte[] wav, boolean loop) {
        try {
            sound().prepare(wav, loop);
        } catch (Throwable t) {
            // play() will make it ready itself
        }
    }

    public synchronized void volume(int v) {
        for (int i = 0; i < outs.size(); i++) {
            ((Sound) outs.elementAt(i)).volume(v);
        }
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
        if (missing != null) {
            b.append(' ').append(missing);
        }
        return b.toString();
    }

    /** Used only when the build contains no output at all. */
    private static final class Silent extends Sound {
        public String name() {
            return "NONE";
        }

        public boolean needsWav() {
            return false;
        }

        public void play(int note, int[] p, boolean loop, byte[] wav) throws Exception {
            throw new Exception("no audio output in this build");
        }

        public void stop() {
        }

        public String info() {
            return "none";
        }
    }
}
