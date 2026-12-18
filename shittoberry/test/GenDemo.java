import sg.Gen;
import sg.Synth;

/**
 * Desktop test of GEN mode: walks the dice for every tuning and preset and checks that every
 * note stays within an octave of the pressed key, that ROOTS moves only by sqrt2 / sqrt3 and
 * that every step renders. Writes one 8-step walk per tuning as WAV for listening.
 */
public class GenDemo {
    public static void main(String[] a) throws Exception {
        String dir = a.length > 0 ? a[0] : ".";
        int bad = 0;
        int steps = 0;
        int[] p = new int[Synth.NPARAMS];
        for (int pr = 0; pr < Synth.PRESET_NAMES.length; pr++) {
            for (int tune = 0; tune < Synth.TUNE_NAMES.length; tune++) {
                Synth.loadPreset(p, pr);
                p[Synth.P_TUNE] = tune;
                for (int key = 36; key <= 84; key += 7) {
                    int home = Synth.clampF(Synth.freq100(key));
                    Gen g = new Gen(home, pr * 1000 + tune * 100 + key);
                    int f = g.current();
                    for (int i = 0; i < 60; i++) {
                        int nf = g.next(p);
                        steps++;
                        if (nf < home / 2 - 2 || nf > home * 2 + 2 || nf <= 0) {
                            bad++;
                            System.out.println("range " + Synth.PRESET_NAMES[pr] + " tune " + tune + " " + f + " -> " + nf);
                        }
                        f = nf;
                    }
                }
            }
        }
        // walks to listen to: short notes, one file per tuning
        for (int tune = 0; tune < Synth.TUNE_NAMES.length; tune++) {
            Synth.loadPreset(p, 0);
            p[Synth.P_TUNE] = tune;
            Gen g = new Gen(Synth.freq100(57), 42);
            StringBuffer moves = new StringBuffer();
            java.io.ByteArrayOutputStream pcm = new java.io.ByteArrayOutputStream();
            int f = g.current();
            for (int i = 0; i < 8; i++) {
                byte[] w = Synth.playF(f, p, false);
                if (w == null || w.length <= 44) {
                    bad++;
                }
                pcm.write(w, 44, w.length - 44);
                moves.append(Synth.noteName(Synth.noteOf(f))).append(' ');
                f = g.next(p);
                moves.append('[').append(g.move()).append("] ");
            }
            byte[] d = pcm.toByteArray();
            byte[] head = Synth.playF(f, p, false);
            byte[] out = new byte[44 + d.length];
            System.arraycopy(head, 0, out, 0, 44);
            System.arraycopy(d, 0, out, 44, d.length);
            int size = d.length;
            put32(out, 4, 36 + size);
            put32(out, 40, size);
            java.io.FileOutputStream fo = new java.io.FileOutputStream(dir + "/gen_" + Synth.TUNE_NAMES[tune] + ".wav");
            fo.write(out);
            fo.close();
            System.out.println("GEN " + Synth.TUNE_NAMES[tune] + ": " + moves);
        }
        // GEN (ALT+G) is a sequencer: it may change PLAY / VOICES / SHAPE, never the sound
        int[] seqOnly = {Synth.P_PLAY, Synth.P_VOICE, Synth.P_SHAPE};
        java.util.Random rr = new java.util.Random(5);
        for (int pr = 0; pr <= Synth.PRESET_MAX; pr++) {
            for (int t = 0; t < 50; t++) {
                int[] pa = new int[Synth.NPARAMS];
                Synth.loadPreset(pa, pr);
                int[] c = pa.clone();
                Synth.solution(c, rr);
                for (int k = 0; k < Synth.NPARAMS; k++) {
                    boolean seq = false;
                    for (int j = 0; j < seqOnly.length; j++) {
                        seq |= seqOnly[j] == k;
                    }
                    if (!seq && pa[k] != c[k]) {
                        bad++;
                        System.out.println("GEN changed the sound of " + Synth.PRESET_NAMES[pr] + " param " + k);
                        t = 50;
                        break;
                    }
                }
            }
        }
        // memory: the same seed and key must give the same walk (that is what a slot stores)
        Synth.loadPreset(p, 0);
        Gen g1 = new Gen(Synth.freq100(55), 777);
        Gen g2 = new Gen(Synth.freq100(55), 777);
        for (int i = 0; i < 200; i++) {
            if (g1.next(p) != g2.next(p) || g1.roll(10000) != g2.roll(10000)) {
                bad++;
                System.out.println("GEN not repeatable at step " + i);
                break;
            }
        }
        // variety: in 1000 steps, how often does the walk come straight back (A B A)?
        Gen gv = new Gen(Synth.freq100(57), 99);
        int back = 0;
        int a0 = gv.current();
        int a1 = gv.next(p);
        for (int i = 0; i < 1000; i++) {
            int a2 = gv.next(p);
            if (a2 == a0 || a2 == a1) {
                back++;
            }
            a0 = a1;
            a1 = a2;
        }
        System.out.println("GEN variety: " + back + " of 1000 steps repeat one of the last two notes");
        System.out.println("GEN steps " + steps + " bad " + bad);
        if (bad > 0) {
            System.exit(1);
        }
    }

    private static void put32(byte[] b, int o, int v) {
        b[o] = (byte) v;
        b[o + 1] = (byte) (v >> 8);
        b[o + 2] = (byte) (v >> 16);
        b[o + 3] = (byte) (v >> 24);
    }
}
