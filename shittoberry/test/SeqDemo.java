import sg.Gen;
import sg.Synth;

/**
 * Simulates the SEQ page as the phone runs it (same steps as SynthScreen.Worker.gen): every
 * preset x PLAY x VOICES x BPM x MOVE, a few steps each, with a key played in the middle (the
 * root stays). Checks every step clip: exact length on the beat grid, soft edges (no click),
 * a sane level, that the 8707 can render the next step while this one plays, and that the
 * chords keep changing. Prints a summary and "seq: ... bad=N".
 */
public class SeqDemo {
    public static void main(String[] a) {
        int bad = 0;
        int clips = 0;
        int worstPct = 0;
        String worst = "";
        int[] modes = {Synth.PLAY_NOTE, Synth.PLAY_CHORD, Synth.PLAY_ARP};
        Synth.setRate(Synth.RATE_FAST);
        for (int pr = 0; pr <= Synth.PRESET_MAX; pr++) {
            for (int mi = 0; mi < modes.length; mi++) {
                for (int v = 0; v <= 2; v += 2) {
                    for (int b = 0; b <= 10; b += 10) {
                        int mv = (mi == 1 && b == 0) ? 2 : 0;
                        int[] p = Synth.defaults();
                        Synth.loadSound(p, pr);
                        p[Synth.P_PLAY] = modes[mi];
                        p[Synth.P_VOICE] = v;
                        p[Synth.P_BPM] = b;
                        p[Synth.P_MOVE] = mv;
                        String id = Synth.PRESET_NAMES[pr] + " " + Synth.PLAY_NAMES[modes[mi]] + " v" + (v + 3) + " " + (85 + b) + "bpm" + (mv > 0 ? " move" : "");
                        Gen walk = new Gen(Synth.freq100(57), 1000 + pr * 31 + mi * 7 + v);
                        int f = walk.current();
                        int lastDeg = 0;
                        StringBuffer chords = new StringBuffer();
                        java.util.Hashtable seen = new java.util.Hashtable();
                        for (int step = 0; step < 8; step++) {
                            int[] q = (int[]) p.clone();
                            Synth.useTempo(q);
                            if (step == 4) {
                                walk.steer(Synth.freq100(62), q); // a key in the middle: the root stays
                                f = walk.current();
                            }
                            int renderF = f;
                            String txt = Synth.noteName(Synth.noteOf(f));
                            if (step == 0) {
                                if (modes[mi] != Synth.PLAY_ARP) {
                                    q[Synth.P_PLAY] = Synth.PLAY_NOTE;
                                    q[Synth.P_LENGTH] = Math.min(q[Synth.P_LENGTH], 15);
                                }
                            } else {
                                walk.moveFilter(p, q);
                                if (modes[mi] == Synth.PLAY_CHORD) {
                                    int d = walk.degree(q) % Synth.scaleSize(q);
                                    int size = Synth.scaleSize(q);
                                    for (int t = 0; t < size && ((d == lastDeg && step != 4) || Synth.diminished(q, d)); t++) {
                                        d = (d + (d == lastDeg ? 3 : 2)) % size;
                                    }
                                    lastDeg = d;
                                    q[Synth.P_DEG] = 7 + d;
                                    q[Synth.P_SHAPE] = Synth.shapeOf(q[Synth.P_VOICE], walk.roll(1000));
                                    q[Synth.P_PROG] = v == 2 ? walk.roll(3) : 0;
                                    renderF = walk.key();
                                    txt = Synth.chordName(q, d, q[Synth.P_SHAPE]);
                                    seen.put(txt, txt);
                                }
                            }
                            int halves = step == 0 ? 4 : walk.holdHalves();
                            byte[] w = Synth.playArm(renderF, q, halves);
                            clips++;
                            int n = (w.length - 44) / 2;
                            if (n != (int) ((long) halves * (30000 / Synth.BPM) * Synth.RATE / 1000)) { // the ms grid of the screen
                                bad++;
                                System.out.println("SEQ LEN " + id + " step " + step);
                            }
                            int pk = 0;
                            for (int i = 0; i < n; i++) {
                                pk = Math.max(pk, Math.abs(s(w, i)));
                            }
                            if (pk < 300 || pk > 32767) {
                                bad++;
                                System.out.println("SEQ LEVEL " + id + " step " + step + " peak " + pk);
                            }
                            if (Math.abs(s(w, 0)) > 300 || Math.abs(s(w, n - 1)) > 300) {
                                bad++;
                                System.out.println("SEQ CLICK " + id + " step " + step + " " + s(w, 0) + " " + s(w, n - 1));
                            }
                            // the 8707 renders about 1000 work samples in 65 ms: the next step must be
                            // ready before this one ends (if not, the clip loops: no silence, but late)
                            int stepMs = halves * 30000 / Synth.BPM;
                            int renderMs = Synth.armWork(q) * 65 / 1000;
                            int pct = renderMs * 100 / stepMs;
                            if (step > 0 && pct > worstPct) {
                                worstPct = pct;
                                worst = id;
                            }
                            chords.append(txt).append(' ');
                            f = walk.next(q);
                        }
                        if (modes[mi] == Synth.PLAY_CHORD && seen.size() < 3) {
                            bad++;
                            System.out.println("SEQ SAME " + id + ": " + chords);
                        }
                        if (pr == 0 && b == 0) {
                            System.out.println("seq " + id + ": " + chords);
                        }
                    }
                }
            }
        }
        System.out.println("seq: " + clips + " step clips, worst 8707 render " + worstPct + "% of the step (" + worst + "), bad=" + bad);
    }

    private static int s(byte[] w, int i) {
        return (short) ((w[44 + 2 * i] & 255) | (w[45 + 2 * i] << 8));
    }
}
