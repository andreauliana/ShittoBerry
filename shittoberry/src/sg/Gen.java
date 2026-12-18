package sg;

import java.util.Random;

/**
 * GEN mode: a dice walk that plays by itself, starting from the pressed key (the root).
 *
 * Hidden logic, never named on screen; each family has its own job so the result stays musical:
 * - NOTES: prime harmonics (3/2, 4/3, 5/4, 6/5, 8/5, 7/4, 11/8, 13/8). The dice pick one,
 *   simpler ratios more often (weights are primes too), and the result is SNAPPED to the
 *   nearest note of the chosen scale, so it is always in key and usable for pop / R&B.
 * - TIME AND FORM: sqrt2, sqrt3 (Winchester) and the golden section phi, as equals. They stretch how
 *   long each event lasts (always whole half beats at the tempo, 85 BPM unless changed), so the carpet breathes without
 *   a regular pattern.
 * - The walk is a SEQUENCER only: it picks notes, chords and time, never the sound. Engine,
 *   envelope, filter and FX stay exactly as the user (or the preset) set them.
 * - Tuning is the sound's own (the preset's); the walk does not change it (simpler, never odd).
 * Now and then the key moves by a fifth or a fourth: when the gap to the next prime of the walk is
 * large (about 2.5 x ln p, some 1 in 16 steps, never periodic), counted in equal-tempered semitones
 * from the pressed key (so an endless run never drifts out of tune). The walk never leaves
 * the pressed key +- 1 octave, and the key stays within a tritone (sqrt2) of it. Pure Java and integer only; also used by the desktop test.
 */
public final class Gen {

    // note moves (x10000) and their weights: the smaller the primes, the more likely
    private static final int[] NOTE_MOVE = {15000, 13333, 12500, 12000, 16000, 17500, 13750, 16250};
    private static final int[] NOTE_W = {13, 13, 11, 11, 7, 5, 3, 2};
    // VOICES sets how bold the walk is: 3 voices = plain moves (fifths, fourths, thirds) and rare
    // key changes; 5 voices = the odd prime moves (7/4, 11/8, 13/8) much more often, wider leaps
    // and more key changes, to match the richer chords
    private static final int[][] NOTE_W_BY_VOICES = {
        {17, 17, 11, 11, 5, 2, 1, 1},
        NOTE_W,
        {11, 11, 11, 11, 11, 7, 7, 5}
    };
    // key change when the prime gap is over 2.5 ln p times this / 10: rarer with 3, more often with 5
    private static final int[] KEY_GAP_X10 = {12, 10, 8};
    private static final String[] NOTE_TEXT = {"3/2", "4/3", "5/4", "6/5", "8/5", "7/4", "11/8", "13/8"};

    // time / form proportions x10000: 1, sqrt2, sqrt3, phi (golden section), and the inverses
    private static final int[] FORM = {10000, 14142, 17321, 16180, 7071, 5774, 6180};
    private static final int[] FORM_W = {5, 5, 4, 5, 3, 2, 3};

    private final Random rnd;
    private final int home;   // the pressed key, frequency x100
    private int key;          // current key (moves rarely, by a fifth or fourth)
    private int keySt;        // the key in equal-tempered semitones from home, -6..+6: never drifts
    private int f;            // current note, frequency x100
    private int deg;          // scale degree of f in the current key
    private int sinceKey;     // steps since the last key change
    private String move = "start";
    private int prime;        // the prime of this step: the walk climbs the endless list of primes
    private int gap;          // distance to the previous prime (1, 2, 2, 4, 2, 4, 2, 4, 6, 2, 6...)
    private final int[] recent = new int[3]; // last notes: the walk avoids going straight back

    public Gen(int keyF100, long seed) {
        rnd = new Random(seed);
        home = Synth.clampF(keyF100);
        key = home;
        f = home;
        // each walk enters the list of primes somewhere between 1 and 10 million: there the gaps are
        // bigger and more varied (on average ~15) than among the small primes, and still quick to find
        prime = nextPrime(1000000 + (int) ((seed >>> 1) % 9000000));
    }

    /** The first prime above n (trial division: a few dozen steps, nothing for the CPU). */
    private static int nextPrime(int n) {
        int x = n + 1;
        while (!isPrime(x)) {
            x++;
        }
        return x;
    }

    private static boolean isPrime(int x) {
        if (x < 2) {
            return false;
        }
        if (x % 2 == 0) {
            return x == 2;
        }
        for (int d = 3; d <= x / d; d += 2) {
            if (x % d == 0) {
                return false;
            }
        }
        return true;
    }

    /** Gap between the last two primes of the walk: the orchestrina changes instrument on multiples of 6. */
    public int primeGap() {
        return gap;
    }

    /** About 2.5 x ln(p): a prime gap this big (some 1 in 16, never periodic) moves the key. */
    private static int voices(int[] p) {
        int v = p[Synth.P_VOICE];
        return v < 0 ? 0 : (v > 2 ? 2 : v);
    }

    private static int bigGap(int p) {
        int bits = 0;
        while ((p >>> bits) > 1) {
            bits++;
        }
        return (bits * 693 * 5 + 1999) / 2000; // log2(p) x 0.693 = ln(p), x 2.5
    }

    /** Frequency x100 of the current note. */
    public int current() {
        return f;
    }

    /** Key frequency x100 the walk is in now (starts as the pressed key). */
    public int key() {
        return key;
    }


    /** What the last roll did (for the desktop test, not shown on the phone). */
    public String move() {
        return move;
    }

    /** A roll for something else that must follow the same seed (the DICE progression). */
    public int roll(int n) {
        return dice(n);
    }

    private int dice(int n) {
        return (rnd.nextInt() >>> 1) % n;
    }

    private int pick(int[] w) {
        int sum = 0;
        for (int k = 0; k < w.length; k++) {
            sum += w[k];
        }
        int r = dice(sum);
        int k = 0;
        while (r >= w[k]) {
            r -= w[k];
            k++;
        }
        return k;
    }

    /** Nearest note of the scale (equal temperament) to frequency x; sets deg. */
    private int snap(int x, int[] p) {
        int best = key;
        int bd = Integer.MAX_VALUE;
        for (int d = -8; d <= 15; d++) {
            int fs = Synth.tuned(key, Synth.degreeSemi(p, d), 0);
            int dd = Math.abs(x - fs);
            if (dd < bd) {
                bd = dd;
                best = fs;
                deg = d;
            }
        }
        return best;
    }

    /**
     * A note played while the sequencer runs: the key (root) stays, the walk jumps to that note
     * (snapped into the scale), so the next chord is built on it and the walk goes on from there.
     */
    public void steer(int x, int[] p) {
        f = fold(snap(fold(x), p));
        move = "YOU";
    }

    /** Scale degree of the current note in the current key (0 = the root you pressed). */
    public int degree(int[] p) {
        int n = Synth.scaleSize(p);
        return ((deg % n) + n) % n;
    }

    /** Rolls the dice and moves to the next note; returns its frequency x100 (always in scale). */
    public int next(int[] p) {
        int prev = f;
        int nf = f;
        int k = 0;
        boolean down = false;
        for (int t = 0; t < 4; t++) { // up to 4 rolls to find a note not heard in the last 3 steps
            k = pick(NOTE_W_BY_VOICES[voices(p)]);
            down = dice(2) == 0;
            int x = down ? (int) ((long) prev * 10000 / NOTE_MOVE[k]) : (int) ((long) prev * NOTE_MOVE[k] / 10000);
            nf = fold(snap(fold(x), p));
            if (nf != recent[0] && nf != recent[1] && nf != recent[2] && nf != prev) {
                break;
            }
        }
        recent[2] = recent[1];
        recent[1] = recent[0];
        recent[0] = prev;
        f = nf;
        move = (down ? "/ " : "x ") + NOTE_TEXT[k];
        // the next prime: its gap, not a dice, decides when the key moves (irregular, never periodic)
        int np = nextPrime(prime);
        gap = np - prime;
        prime = np;
        sinceKey++;
        // a key change only after a phrase of at least 4 steps in the same key
        if (sinceKey >= 4 && gap * 10 >= bigGap(prime) * KEY_GAP_X10[voices(p)]) {
            sinceKey = 0;
            // modulation, but only to a close key: a fifth up or down
            // counted in whole semitones from the pressed key, so even after thousands of
            // modulations the key stays exactly on the tuning grid (no comma drift)
            keySt += (dice(2) == 0) ? 7 : -7;
            while (keySt > 6) {
                keySt -= 12;
            }
            while (keySt < -6) {
                keySt += 12;
            }
            key = Synth.tuned(home, keySt, 0);
            f = fold(snap(f, p));
            move = move + " KEY";
        }
        return f;
    }

    /**
     * MOVE (SEQ page, optional): the filter of the next step moves by sqrt2 / sqrt3 / phi around
     * the CUTOFF you set; LIGHT = a third of the way, MORE = the whole proportion. Only this
     * step's copy changes: your CUTOFF on the SYNTH page stays as it is.
     */
    public void moveFilter(int[] base, int[] q) {
        int amt = base[Synth.P_MOVE];
        if (amt <= 0) {
            return;
        }
        int c = FORM[pick(FORM_W)];
        if (amt == 1) {
            c = 10000 + (c - 10000) / 3;
        }
        q[Synth.P_CUTOFF] = clamp((int) ((long) base[Synth.P_CUTOFF] * c / 10000), 15, 100);
        move = move + " cut x" + c;
    }

    /**
     * How long the next ARM step holds, in half beats: 8 (two bars of 2/4... one bar of 4/4)
     * stretched by 1, sqrt2, sqrt3 or phi, so 8 to 14 half beats (2.8 to 4.9 s at 85 BPM).
     * The step's loop repeats until then.
     */
    public int holdHalves() {
        int k = pick(HOLD_W);
        return (8 * FORM[k] + 5000) / 10000;
    }

    private static final int[] HOLD_W = {5, 5, 4, 5, 0, 0, 0};

    private static int clamp(int v, int lo, int hi) {
        return v < lo ? lo : (v > hi ? hi : v);
    }

    /** Folds by octaves into home/2 .. home*2. */
    private int fold(int x) {
        while (x > home * 2) {
            x /= 2;
        }
        while (x < home / 2) {
            x *= 2;
        }
        return Synth.clampF(x);
    }
}
