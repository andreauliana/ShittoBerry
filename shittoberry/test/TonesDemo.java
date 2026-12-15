import java.io.File;
import java.io.FileOutputStream;
import sg.Synth;
import sg.Tones;

/**
 * Desktop test for the no-MMAPI outputs (not part of the BlackBerry build): builds the Alert tone
 * list and the MIDI file for every preset, play mode and HOLD, checks them, writes MIDIs to disk.
 * Usage: java -cp build/classes TonesDemo <outdir>
 */
public class TonesDemo {

    static int fails = 0;

    static void check(boolean ok, String what) {
        if (!ok) {
            fails++;
            System.out.println("FAIL " + what);
        }
    }

    public static void main(String[] a) throws Exception {
        File out = new File(a[0]);
        out.mkdirs();
        int count = 0;
        for (int pr = 0; pr <= Synth.PRESET_MAX; pr++) {
            for (int mode = 0; mode < Synth.PLAY_NAMES.length; mode++) {
                for (int loop = 0; loop < 2; loop++) {
                    for (int note = Synth.MIN_NOTE; note <= Synth.MAX_NOTE; note += 24) {
                        int[] p = Synth.defaults();
                        Synth.loadPreset(p, pr);
                        p[Synth.P_PLAY] = mode;
                        p[Synth.P_PROG] = (pr + note) % Synth.PROG_NAMES.length;
                        p[Synth.P_VOICE] = (pr + mode) % Synth.VOICE_NAMES.length;
                        p[Synth.P_TUNE] = (pr + loop) % Synth.TUNE_NAMES.length;
                        boolean l = loop == 1;
                        String id = Synth.PRESET_NAMES[pr] + " mode" + mode + (l ? " HOLD" : "") + " n" + note;
                        short[] t = Tones.tune(note, p, l);
                        check(t.length >= 2 && t.length % 2 == 0, id + " tune length " + t.length);
                        int ms = 0;
                        for (int i = 0; i < t.length; i += 2) {
                            check(t[i] >= 0 && t[i + 1] > 0, id + " pair " + t[i] + "," + t[i + 1]);
                            ms += t[i + 1];
                        }
                        check(ms > 0 && ms <= Tones.LOOP_MS + 5000, id + " tune ms " + ms);
                        byte[] m = Tones.midi(note, p, l);
                        check(m.length > 22 && m[0] == 'M' && m[1] == 'T', id + " midi header");
                        if (pr == 0 || note == 60) {
                            FileOutputStream o = new FileOutputStream(new File(out,
                                    ("p" + pr + "_m" + mode + (l ? "_hold" : "") + "_n" + note + ".mid")));
                            o.write(m);
                            o.close();
                        }
                        count++;
                    }
                }
            }
        }
        System.out.println("tones: " + count + " cases, " + fails + " failures");
        if (fails > 0) {
            System.exit(1);
        }
    }
}
