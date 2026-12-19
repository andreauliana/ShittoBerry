package sg;

/**
 * One audio output. Each implementation (MmapiSound, AlertSound) is created by name in AudioOut,
 * so build.bat can leave either out of the .cod: a class the .cod does not contain can never
 * make the phone refuse to start the app (missing class, or an API that needs RIM signing).
 */
public abstract class Sound {

    /** Short name for the status line. */
    public abstract String name();

    /** True if play() needs the rendered WAV (slow); false for note-based outputs (instant). */
    public abstract boolean needsWav();

    /** Starts the sound; throws on failure. wav is null when needsWav() is false. */
    public abstract void play(int note, int[] p, boolean loop, byte[] wav) throws Exception;

    public abstract void stop();

    /** Gets wav ready to start at once on the next play(wav) (outputs that need no WAV ignore it). */
    public void prepare(byte[] wav, boolean loop) {
    }

    /** Output volume 0..100 (outputs without a volume control ignore it). */
    public void volume(int v) {
    }

    /** One line of what this output supports on this phone, for the probe. */
    public abstract String info();

    /** The outputs this class offers on this phone (AlertSound gives MIDI and/or TONE). */
    public Sound[] all() {
        return new Sound[] {this};
    }
}
