package sg;

/**
 * Note-based sound for phones without MMAPI (BlackBerry 8700 series): turns the same parameters
 * into either a tone list for Alert.startAudio (frequency/duration pairs, one voice) or a
 * Standard MIDI File for Alert.startMIDI (polyphonic ringtone synth). Pure Java, no RIM classes,
 * so it is also tested on the desktop. Integer arithmetic only.
 */
public final class Tones {

    /** A HOLD loop is repeated up to this length (the Alert APIs have no loop flag). */
    public static final int LOOP_MS = 30000;

    /** Tone list resolution: pitch effects (vibrato, sweeps, noise) change every SEG ms. */
    private static final int SEG = 15;

    /** Max shorts in a tone list (pairs), keeps memory small on long loops. */
    private static final int MAX_TUNE = 6000;

    /** General MIDI program (0-based) for each engine, closest ringtone timbre. */
    private static final int[] GM_PROGRAM = {
        79,  // SINE   -> ocarina
        80,  // SQUARE -> lead 1 (square)
        81,  // SAW    -> lead 2 (sawtooth)
        73,  // TRI    -> flute
        122, // NOISE  -> seashore
        38,  // FM     -> synth bass 1
        90,  // SUPER  -> pad 3 (polysynth)
        46,  // PLUCK  -> harp
        16,  // ORGAN  -> drawbar organ
        88,  // WTAB   -> pad 1 (new age)
        14,  // BELL   -> tubular bells
        89,  // DRONE  -> pad 2 (warm)
        103, // ZAP    -> FX 8 (sci-fi)
        91   // STACK  -> pad 4 (choir): clean sines in one interval
    };

    private Tones() {
    }

    // ------------------------------------------------------------------ timing shared by both outputs

    /** Milliseconds a note actually sounds: DECAY shortens it (0 = blip, 100 = full LENGTH). */
    static int gateMs(int[] p) {
        int len = Synth.lengthMs(p);
        int e = p[Synth.P_ENGINE];
        int d = p[Synth.P_DECAY];
        if (e == Synth.E_PLUCK || e == Synth.E_BELL) {
            d = d / 2; // percussive engines ring shorter
        }
        int g = len * (15 + d * 85 / 100) / 100;
        return g < 30 ? 30 : g;
    }

    /** Length of one step: an arp note, or one chord / note. */
    static int stepMs(int[] p) {
        return Synth.isArp(p) ? Synth.stepMs(p) : Synth.lengthMs(p);
    }

    /** Length of one pass of the event in ms (what a HOLD loop repeats). */
    static int passMs(int[] p, int count) {
        return count * stepMs(p);
    }

    /** How long each step sounds: arp notes at most one step; chords their gate, or all of it in HOLD. */
    private static int gate(int[] p, boolean loop) {
        if (Synth.isArp(p)) {
            return arpGate(p);
        }
        int st = stepMs(p) - 5;
        if (loop) {
            return st;
        }
        int g = gateMs(p);
        return g < st ? g : st;
    }

    /** MIDI notes of every step: Synth.chords made absolute and kept in range. */
    private static int[][] steps(int note, int[] p) {
        int[][] c = Synth.chords(note, p);
        for (int i = 0; i < c.length; i++) {
            for (int k = 0; k < c[i].length; k++) {
                int n = note + c[i][k];
                c[i][k] = n < Synth.MIN_NOTE ? Synth.MIN_NOTE : (n > Synth.MAX_NOTE ? Synth.MAX_NOTE : n);
            }
        }
        return c;
    }

    /** Arp notes sound at most one step, so a mono tone list keeps the rhythm. */
    private static int arpGate(int[] p) {
        int g = gateMs(p);
        int st = Synth.stepMs(p) - 10;
        return g < st ? g : st;
    }

    // ------------------------------------------------------------------ Alert.startAudio tone list

    /** Builds the frequency/duration list (Hz, ms) for one event; loop repeats it to LOOP_MS. */
    public static short[] tune(int note, int[] p, boolean loop) {
        int[][] st = steps(note, p);
        TuneBuf b = new TuneBuf();
        int step = stepMs(p);
        int pass = passMs(p, st.length);
        int reps = loop ? Math.max(1, LOOP_MS / Math.max(pass, 1)) : 1;
        int g = gate(p, loop);
        int seed = 0x1234567 + note * 7919;
        int t = 0;
        for (int r = 0; r < reps && !b.full(); r++) {
            for (int k = 0; k < st.length && !b.full(); k++) {
                if (st[k].length == 1) {
                    seed = voice(b, st[k][0], p, g, t, seed);
                } else {
                    seed = chord(b, st[k], p, g, t, seed);
                }
                b.add(0, step - g); // gap: also stops equal notes from bleeding together
                t += step;
            }
        }
        return b.toArray();
    }

    /** A mono "chord": the three notes alternate every 30 ms, like an old sound chip. */
    private static int chord(TuneBuf b, int[] notes, int[] p, int ms, int t0, int seed) {
        int n = 0;
        for (int t = 0; t < ms && !b.full(); t += 30) {
            int d = Math.min(30, ms - t);
            seed = voice(b, notes[n % notes.length], p, d, t0 + t, seed);
            n++;
        }
        return seed;
    }

    /**
     * One note of length ms, starting at absolute time t0 (keeps the LFO phase continuous).
     * Engine and LFO are mapped to pitch movement, the only thing a tone list can do.
     */
    private static int voice(TuneBuf b, int note, int[] p, int ms, int t0, int seed) {
        int e = p[Synth.P_ENGINE];
        int f0 = Synth.freq100(note); // 1/100 Hz
        int atk = Synth.attackMs(p);
        boolean amp = p[Synth.P_LFO_DEST] == 3 && p[Synth.P_LFO_DEPTH] > 0;
        for (int t = 0; t < ms && !b.full(); t += SEG) {
            int d = Math.min(SEG, ms - t);
            int f = f0;
            int at = t0 + t;
            switch (e) {
                case Synth.E_NOISE:
                    seed = xorshift(seed);
                    // random pitch around the note, TIMBRE widens the band
                    f = f0 / 2 + (int) (((long) (seed >>> 8) % 1000) * f0 * (1 + p[Synth.P_TIMBRE] / 25) / 1000);
                    break;
                case Synth.E_ZAP:
                    // falls from 4x to 1x over the note
                    f = f0 + f0 * 3 * (ms - t) / Math.max(ms, 1);
                    break;
                case Synth.E_FM:
                case Synth.E_BELL:
                    // alternate with the modulator ratio: a metallic warble
                    if (((t / SEG) & 1) == 1 && p[Synth.P_COLOR] > 0) {
                        f = f0 * (100 + p[Synth.P_COLOR] * 7) / 100;
                    }
                    break;
                case Synth.E_SUPER:
                case Synth.E_DRONE:
                case Synth.E_ORGAN:
                case Synth.E_WTAB:
                    // detuned pair: alternating slightly sharp gives a chorus-like beat
                    if (((t / SEG) & 1) == 1) {
                        f = f0 * (1000 + 2 + p[Synth.P_COLOR] / 3) / 1000;
                    }
                    break;
                case Synth.E_SQUARE:
                case Synth.E_SAW:
                    // TIMBRE adds an octave sub flicker
                    if (p[Synth.P_TIMBRE] > 50 && ((t / SEG) % 4) == 3) {
                        f = f0 / 2;
                    }
                    break;
                default:
                    break;
            }
            f = lfoPitch(f, p, at);
            if (atk > 0 && t < atk) {
                // attack = slide up from a fifth below
                f = f * (67 + 33 * t / atk) / 100;
            }
            if (amp && lfo(p, at) < -(p[Synth.P_LFO_DEPTH] * 327)) {
                f = 0; // tremolo as a stutter: silence in the LFO trough
            }
            b.add(f == 0 ? 0 : (f + 50) / 100, d);
        }
        return seed;
    }

    /** Vibrato: up to +-1 semitone-ish (6 %) at depth 100. */
    private static int lfoPitch(int f, int[] p, int at) {
        if (p[Synth.P_LFO_DEST] != 1 || p[Synth.P_LFO_DEPTH] == 0) {
            return f;
        }
        int l = lfo(p, at); // +-32767
        return f + (int) ((long) f * l * p[Synth.P_LFO_DEPTH] / (32767L * 1700));
    }

    /** Triangle LFO, +-32767, rate 0.05 .. 12.5 Hz as in the WAV engine. */
    private static int lfo(int[] p, int ms) {
        int mhz = 50 + p[Synth.P_LFO_RATE] * 1245 / 10; // milli-Hz
        long ph = ((long) ms * mhz) % 1000000L;         // phase in 1/1000000 cycle
        int x = (int) (ph * 4 * 32767 / 1000000L);      // 0 .. 4*32767
        if (x < 32767) {
            return x;
        }
        if (x < 3 * 32767) {
            return 2 * 32767 - x;
        }
        return x - 4 * 32767;
    }

    private static int xorshift(int x) {
        x ^= x << 13;
        x ^= x >>> 17;
        x ^= x << 5;
        return x;
    }

    /** Growable list of (Hz, ms) pairs that merges equal neighbours. */
    private static final class TuneBuf {
        private short[] a = new short[256];
        private int n = 0;

        boolean full() {
            return n >= MAX_TUNE - 2;
        }

        void add(int hz, int ms) {
            if (ms <= 0 || full()) {
                return;
            }
            if (hz > 32767) {
                hz = 32767;
            }
            if (n >= 2 && a[n - 2] == hz && a[n - 1] + ms < 30000) {
                a[n - 1] = (short) (a[n - 1] + ms);
                return;
            }
            if (n + 2 > a.length) {
                short[] b = new short[a.length * 2];
                System.arraycopy(a, 0, b, 0, n);
                a = b;
            }
            a[n++] = (short) hz;
            a[n++] = (short) ms;
        }

        short[] toArray() {
            short[] o = new short[n];
            System.arraycopy(a, 0, o, 0, n);
            return o;
        }
    }

    // ------------------------------------------------------------------ Alert.startMIDI file

    /**
     * Builds a format-0 Standard MIDI File for one event. 480 ticks per quarter at 480000 us per
     * quarter, so 1 tick = 1 ms. Chords are real chords here (the MIDI synth is polyphonic).
     */
    public static byte[] midi(int note, int[] p, boolean loop) {
        int[][] st = steps(note, p);
        int step = stepMs(p);
        int pass = passMs(p, st.length);
        int reps = loop ? Math.max(1, LOOP_MS / Math.max(pass, 1)) : 1;
        int g = gate(p, loop);
        int vel = 70 + p[Synth.P_DRIVE] * 57 / 100;
        boolean vib = p[Synth.P_LFO_DEST] == 1 && p[Synth.P_LFO_DEPTH] > 0;

        Track tr = new Track();
        tr.meta(0, 0x51, new byte[] {0x07, 0x53, 0x00}); // tempo 480000 us/quarter
        tr.ev(0, 0xC0, GM_PROGRAM[p[Synth.P_ENGINE]], -1);
        tr.ev(0, 0xB0, 7, 127);   // channel volume
        tr.ev(0, 0xB0, 91, p[Synth.P_COLOR] * 127 / 100); // reverb send, if the synth has it
        if (p[Synth.P_LFO_DEST] == 3) {
            tr.ev(0, 0xB0, 1, p[Synth.P_LFO_DEPTH] * 127 / 100); // mod wheel
        }

        // collect note on/off times, then write them in time order
        int voices = st[0].length;
        int max = reps * st.length * voices * 2;
        int[] at = new int[max];
        int[] key = new int[max];
        boolean[] on = new boolean[max];
        int n = 0;
        int t = 0;
        for (int r = 0; r < reps; r++) {
            for (int c = 0; c < st.length; c++) {
                for (int k = 0; k < st[c].length; k++) {
                    at[n] = t;
                    key[n] = st[c][k];
                    on[n++] = true;
                    at[n] = t + g;
                    key[n] = st[c][k];
                    on[n++] = false;
                }
                t += step;
            }
        }
        // insertion sort by time, note-offs before note-ons at the same tick
        for (int i = 1; i < n; i++) {
            int a = at[i];
            int k = key[i];
            boolean o = on[i];
            int j = i - 1;
            while (j >= 0 && (at[j] > a || (at[j] == a && on[j] && !o))) {
                at[j + 1] = at[j];
                key[j + 1] = key[j];
                on[j + 1] = on[j];
                j--;
            }
            at[j + 1] = a;
            key[j + 1] = k;
            on[j + 1] = o;
        }

        int now = 0;
        int end = n > 0 ? at[n - 1] : 0;
        int nextBend = 0;
        for (int i = 0; i < n; i++) {
            // vibrato as pitch bend every 20 ms between events
            while (vib && nextBend < at[i]) {
                int l = lfo(p, nextBend);
                int bend = 8192 + (int) ((long) l * p[Synth.P_LFO_DEPTH] * 40 / (32767L * 100) * 100);
                bend = Math.max(0, Math.min(16383, bend));
                tr.ev(nextBend - now, 0xE0, bend & 0x7F, bend >> 7);
                now = nextBend;
                nextBend += 20;
            }
            tr.ev(at[i] - now, on[i] ? 0x90 : 0x80, key[i], on[i] ? vel : 0);
            now = at[i];
        }
        tr.meta(Math.max(0, end - now) + 10, 0x2F, new byte[0]);
        return tr.file();
    }

    /** Minimal MIDI track writer. */
    private static final class Track {
        private byte[] a = new byte[512];
        private int n = 0;

        private void put(int b) {
            if (n == a.length) {
                byte[] c = new byte[a.length * 2];
                System.arraycopy(a, 0, c, 0, n);
                a = c;
            }
            a[n++] = (byte) b;
        }

        private void vlq(int v) {
            if (v < 0) {
                v = 0;
            }
            int buf = v & 0x7F;
            while ((v >>= 7) > 0) {
                buf <<= 8;
                buf |= (v & 0x7F) | 0x80;
            }
            while (true) {
                put(buf & 0xFF);
                if ((buf & 0x80) != 0) {
                    buf >>= 8;
                } else {
                    break;
                }
            }
        }

        /** Channel event on channel 0; d2 < 0 means a 1-byte event (program change). */
        void ev(int delta, int status, int d1, int d2) {
            vlq(delta);
            put(status);
            put(d1 & 0x7F);
            if (d2 >= 0) {
                put(d2 & 0x7F);
            }
        }

        void meta(int delta, int type, byte[] data) {
            vlq(delta);
            put(0xFF);
            put(type);
            vlq(data.length);
            for (int i = 0; i < data.length; i++) {
                put(data[i]);
            }
        }

        byte[] file() {
            byte[] o = new byte[14 + 8 + n];
            int i = 0;
            i = tag(o, i, "MThd");
            i = be32(o, i, 6);
            o[i++] = 0;
            o[i++] = 0; // format 0
            o[i++] = 0;
            o[i++] = 1; // one track
            o[i++] = (byte) (480 >> 8);
            o[i++] = (byte) 480;
            i = tag(o, i, "MTrk");
            i = be32(o, i, n);
            System.arraycopy(a, 0, o, i, n);
            return o;
        }

        private static int tag(byte[] o, int i, String s) {
            for (int k = 0; k < 4; k++) {
                o[i++] = (byte) s.charAt(k);
            }
            return i;
        }

        private static int be32(byte[] o, int i, int v) {
            o[i++] = (byte) (v >> 24);
            o[i++] = (byte) (v >> 16);
            o[i++] = (byte) (v >> 8);
            o[i++] = (byte) v;
            return i;
        }
    }
}
