package sg;

/**
 * One audio output. The MMAPI output lives in its own class (MmapiSound) that is created by
 * name, so a build without it, or a phone without MMAPI, still starts with the Alert outputs.
 */
public abstract class Sound {

    /** Short name for the status line. */
    public abstract String name();

    /** True if play() needs the rendered WAV (slow); false for note-based outputs (instant). */
    public abstract boolean needsWav();

    /** Starts the sound; throws on failure. wav is null when needsWav() is false. */
    public abstract void play(int note, int[] p, boolean loop, byte[] wav) throws Exception;

    public abstract void stop();

    /** One line of what this output supports on this phone, for the probe. */
    public abstract String info();
}
