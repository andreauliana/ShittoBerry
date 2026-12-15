package sg;

import net.rim.device.api.system.Alert;

/**
 * Outputs that need no MMAPI: the RIM Alert API (BlackBerry API 4.0+). MIDI plays a generated
 * MIDI file on the ringtone synth (polyphonic, real chords); TONE plays a frequency list
 * (one voice, square-ish, pitch effects only). Both use the headset jack when it is plugged in.
 */
public final class AlertSound extends Sound {

    private final boolean midi;
    private boolean playing;

    /** Created by name from AudioOut (no-argument constructor): the MIDI flavour. */
    public AlertSound() {
        this(true);
    }

    private AlertSound(boolean midi) {
        this.midi = midi;
    }

    /** MIDI if the phone has it, then TONE (always offered; an error shows if it is missing). */
    public Sound[] all() {
        if (hasMidi()) {
            return new Sound[] {this, new AlertSound(false)};
        }
        return new Sound[] {new AlertSound(false)};
    }

    /** Which Alert outputs this phone has. */
    public static boolean hasMidi() {
        try {
            return Alert.isMIDISupported();
        } catch (Throwable t) {
            return false;
        }
    }

    public static boolean hasTone() {
        try {
            return Alert.isAudioSupported();
        } catch (Throwable t) {
            return false;
        }
    }

    public String name() {
        return midi ? "MIDI" : "TONE";
    }

    public boolean needsWav() {
        return false;
    }

    public void play(int note, int[] p, boolean loop, byte[] wav) throws Exception {
        stop();
        if (midi) {
            Alert.startMIDI(Tones.midi(note, p, loop), false); // false: keys must not cut the sound
        } else {
            Alert.startAudio(Tones.tune(note, p, loop), 100);
        }
        playing = true;
    }

    public void stop() {
        if (!playing) {
            return;
        }
        playing = false;
        try {
            if (midi) {
                Alert.stopMIDI();
            } else {
                Alert.stopAudio();
            }
        } catch (Throwable t) {
            // ignore
        }
    }

    public String info() {
        return "alert midi " + (hasMidi() ? "Y" : "N") + " tone " + (hasTone() ? "Y" : "N");
    }
}
