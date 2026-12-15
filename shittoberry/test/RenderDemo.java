import java.io.File;
import java.io.FileOutputStream;
import java.util.Random;
import sg.Synth;

/**
 * Desktop test for the ShittoBerry engine (not part of the BlackBerry build).
 * Usage: java -cp out/classes RenderDemo <outdir>
 */
public class RenderDemo {

    static void write(File f, byte[] b) throws Exception {
        FileOutputStream o = new FileOutputStream(f);
        o.write(b);
        o.close();
    }

    static int sample(byte[] w, int i) {
        return (w[44 + 2 * i + 1] << 8) | (w[44 + 2 * i] & 0xFF);
    }

    static int le32(byte[] w, int off) {
        return (w[off] & 0xFF) | ((w[off + 1] & 0xFF) << 8) | ((w[off + 2] & 0xFF) << 16) | ((w[off + 3] & 0xFF) << 24);
    }

    public static void main(String[] a) throws Exception {
        File out = new File(a[0]);
        out.mkdirs();
        int[] notes = {36, 60, 84};

        // 1) pure sustained tones for pitch analysis
        for (int e = 0; e < Synth.ENGINES; e++) {
            for (int k = 0; k < notes.length; k++) {
                int[] p = Synth.defaults();
                p[Synth.P_ENGINE] = e;
                p[Synth.P_TIMBRE] = 0;
                p[Synth.P_COLOR] = (e == Synth.E_PLUCK) ? 100 : 0;
                p[Synth.P_LENGTH] = 30;
                p[Synth.P_ATTACK] = 0;
                p[Synth.P_DECAY] = 100;
                p[Synth.P_CUTOFF] = 100;
                p[Synth.P_CRUSH] = 0;
                p[Synth.P_DRIVE] = 0;
                p[Synth.P_PLAY] = Synth.PLAY_NOTE; // one voice, dry: pitch only
                p[Synth.P_SPACE] = 0;
                p[Synth.P_LFO_DEPTH] = 0;
                if (e == Synth.E_FM) {
                    p[Synth.P_TIMBRE] = 5; // low index: fundamental stays the strongest partial
                }
                byte[] w = Synth.render(notes[k], p);
                write(new File(out, "pure_" + Synth.ENGINE_NAMES[e] + "_" + notes[k] + ".wav"), w);
            }
        }

        // 2) default-ish presets, one per engine, note 60
        for (int e = 0; e < Synth.ENGINES; e++) {
            int[] p = Synth.defaults();
            p[Synth.P_ENGINE] = e;
            long t0 = System.nanoTime();
            byte[] w = Synth.render(60, p);
            long us = (System.nanoTime() - t0) / 1000;
            int n = (w.length - 44) / 2;
            int peak = 0;
            double sum = 0;
            for (int i = 0; i < n; i++) {
                int v = Math.abs(sample(w, i));
                if (v > peak) {
                    peak = v;
                }
                sum += (double) v * v;
            }
            System.out.println("preset " + Synth.ENGINE_NAMES[e] + " samples=" + n + " peak=" + peak
                    + " rms=" + (int) Math.sqrt(sum / n) + " desktop_us=" + us);
            write(new File(out, "preset_" + Synth.ENGINE_NAMES[e] + "_60.wav"), w);
        }

        // 3) fuzz: random params and notes must never throw or break the WAV header
        Random r = new Random(42);
        int bad = 0;
        long maxUs = 0;
        int peakAll = 0;
        for (int t = 0; t < 3000; t++) {
            int[] p = new int[Synth.NPARAMS];
            for (int i = 0; i < Synth.NPARAMS; i++) {
                p[i] = (r.nextInt() >>> 1) % (Synth.PARAM_MAX[i] + 1);
            }
            int note = 12 + (r.nextInt() >>> 1) % 97;
            boolean lpf = (r.nextInt() & 1) == 0;
            try {
                long t0 = System.nanoTime();
                byte[] w = Synth.play(note, p, lpf);
                long us = (System.nanoTime() - t0) / 1000;
                if (us > maxUs) {
                    maxUs = us;
                }
                int n = Synth.totalSamples(p, lpf);
                if (w.length != 44 + 2 * n || le32(w, 40) != 2 * n || le32(w, 4) != 36 + 2 * n) {
                    bad++;
                    System.out.println("BAD HEADER p=" + java.util.Arrays.toString(p) + " note=" + note);
                }
                for (int i = 0; i < n; i++) {
                    int v = Math.abs(sample(w, i));
                    if (v > peakAll) {
                        peakAll = v;
                    }
                }
            } catch (Throwable ex) {
                bad++;
                System.out.println("EXC " + ex + " p=" + java.util.Arrays.toString(p) + " note=" + note);
            }
        }
        // 4) every preset x 3 notes, plain and loop: header, peak, loop-boundary continuity
        int loopBad = 0;
        for (int pr = 0; pr <= Synth.PRESET_MAX; pr++) {
            for (int k = 0; k < notes.length; k++) {
                for (int lp = 0; lp < 2; lp++) {
                    int[] p = new int[Synth.NPARAMS];
                    Synth.loadPreset(p, pr);
                    byte[] w = Synth.play(notes[k], p, lp == 1);
                    int n = (w.length - 44) / 2;
                    if (n != Synth.totalSamples(p, lp == 1) || le32(w, 40) != 2 * n) {
                        loopBad++;
                        System.out.println("PRESET BAD LEN " + Synth.PRESET_NAMES[pr]);
                    }
                    int pk = 0;
                    int maxd = 1;
                    for (int i = 0; i < n; i++) {
                        pk = Math.max(pk, Math.abs(sample(w, i)));
                        if (i > 0) {
                            maxd = Math.max(maxd, Math.abs(sample(w, i) - sample(w, i - 1)));
                        }
                    }
                    if (pk < 500 || pk > 32767) {
                        loopBad++;
                        System.out.println("PRESET LEVEL " + Synth.PRESET_NAMES[pr] + " note " + notes[k] + " peak " + pk);
                    }
                    if (lp == 1 && p[Synth.P_ENGINE] != Synth.E_NOISE && p[Synth.P_CRUSH] == 0) {
                        int jump = Math.abs(sample(w, 0) - sample(w, n - 1));
                        if (jump > 2 * maxd + 50) {
                            loopBad++;
                            System.out.println("LOOP JUMP " + Synth.PRESET_NAMES[pr] + " note " + notes[k]
                                    + " jump=" + jump + " maxstep=" + maxd);
                        }
                    }
                    if (lp == 0 && k == 1) {
                        write(new File(out, "preset_" + pr + "_" + Synth.PRESET_NAMES[pr].replace(' ', '_') + ".wav"), w);
                    }
                }
            }
        }
        System.out.println("presets: bad=" + loopBad);
        bad += loopBad;

        System.out.println("fuzz: 3000 renders, bad=" + bad + ", max_peak=" + peakAll + ", max_desktop_us=" + maxUs);
        if (bad != 0 || peakAll > 32767) {
            System.exit(1);
        }
    }
}
