import sg.Synth;

/**
 * Estimated render time on the 8707 for every preset (note C4, one-shot and HOLD), from the
 * speed measured on the phone: about 63 ms per 1000 voice-samples. Common tones in
 * progressions are rendered once, so this counts only the voices actually synthesised.
 * Fails if a preset would take more than 12 s.
 */
public class CpuDemo {
    static final int MS_PER_K = 63;

    public static void main(String[] a) {
        int[] p = new int[Synth.NPARAMS];
        int bad = 0;
        for (int pr = 0; pr <= Synth.PRESET_MAX; pr++) {
            Synth.loadPreset(p, pr);
            StringBuffer line = new StringBuffer(Synth.PRESET_NAMES[pr]);
            for (int lp = 0; lp < 2; lp++) {
                int work = voiced(p, lp == 1);
                int ms = work / 1000 * MS_PER_K;
                line.append(lp == 0 ? "  one-shot ~" : "  hold ~").append(ms / 100 / 10.0).append(" s");
                if (ms > 12000) {
                    bad++;
                    line.append(" TOO SLOW");
                }
            }
            line.append("  sound ").append(Synth.totalSamples(p, false) * 10 / Synth.RATE / 10.0).append(" s");
            System.out.println(line);
        }
        // first-key wait on the 8707 for each PLAY mode, INIT sound (later keys come from the cache)
        String[] modes = {"NOTE", "CHORD 3 voices", "CHORD 5 voices", "DICE 4 chords", "ARP"};
        for (int m = 0; m < modes.length; m++) {
            Synth.loadPreset(p, 0);
            if (m == 1 || m == 2) {
                p[Synth.P_PLAY] = Synth.PLAY_CHORD;
                p[Synth.P_VOICE] = (m == 2) ? 2 : 0;
            } else if (m == 3) {
                p[Synth.P_PLAY] = Synth.PLAY_PROG;
                p[Synth.P_PROG] = Synth.PROG_DICE;
            } else if (m == 4) {
                p[Synth.P_PLAY] = Synth.PLAY_ARP;
            }
            int ms = voiced(p, false) / 1000 * MS_PER_K;
            System.out.println("first key, INIT " + modes[m] + ": ~" + ms / 100 / 10.0 + " s (sound "
                    + Synth.totalSamples(p, false) * 10 / Synth.RATE / 10.0 + " s)");
        }
        System.out.println("cpu: " + (Synth.PRESET_MAX + 1) + " presets, too slow=" + bad);
        if (bad > 0) {
            System.exit(1);
        }
    }

    /** Voice-samples really synthesised: workSamples minus the reused common tones. */
    static int voiced(int[] p, boolean loop) {
        int work = Synth.workSamples(p, loop);
        if (p[Synth.P_PLAY] != Synth.PLAY_PROG) {
            return work;
        }
        int[][] c = Synth.chords(60, p);
        int all = 0;
        java.util.HashSet<Integer> seen = new java.util.HashSet<Integer>();
        for (int i = 0; i < c.length; i++) {
            for (int k = 0; k < c[i].length; k++) {
                all++;
                seen.add(c[i][k]);
            }
        }
        return (int) ((long) work * seen.size() / all);
    }
}
