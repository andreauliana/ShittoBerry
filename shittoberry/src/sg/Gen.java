package sg;

import java.util.Random;

/**
 * GEN mode: a dice walk that picks the next key frequency by itself. What the dice choose from
 * depends on TUNE:
 * EQUAL / JUST: steps along the scale (-3 .. +3 degrees);
 * PRIME: a prime harmonic above the key (3/2, 5/4, 7/4, 11/8, 13/8, 17/16, 19/16, 23/16);
 * ROOTS: multiply or divide by sqrt2 or sqrt3, the proportions of Winchester.
 * A six on the dice moves the key itself to the new note (a modulation), so the walk drifts.
 * Pure Java and integer only; also used by the desktop test.
 */
public final class Gen {

    private static final int[] PRIMES = {3, 5, 7, 11, 13, 17, 19, 23};
    // prime / nearest power of two below it, x10000
    private static final int[] PRIME_RATIO = {15000, 12500, 17500, 13750, 16250, 10625, 11875, 14375};
    private static final String[] PRIME_TEXT = {"3/2", "5/4", "7/4", "11/8", "13/8", "17/16", "19/16", "23/16"};
    // x10000: sqrt2, sqrt3, 1/sqrt2, 1/sqrt3, sqrt3/sqrt2, sqrt2/sqrt3
    private static final int[] ROOT_MOVE = {14142, 17321, 7071, 5774, 12247, 8165};
    // ASCII only: the 8700 fonts may not have the root sign
    private static final String[] ROOT_TEXT = {"x sqrt2", "x sqrt3", "/ sqrt2", "/ sqrt3", "x sqrt3/sqrt2", "x sqrt2/sqrt3"};

    private final Random rnd;
    private final int home;   // the pressed key, frequency x100: the walk never leaves home +- 1 octave
    private int key;          // current key (moves on a six)
    private int deg;          // scale degree for EQUAL / JUST
    private int f;            // current note, frequency x100
    private String move = "start";

    public Gen(int keyF100, long seed) {
        rnd = new Random(seed);
        home = Synth.clampF(keyF100);
        key = home;
        f = home;
    }

    /** Frequency x100 of the current note. */
    public int current() {
        return f;
    }

    /** What the last roll did, for the status line. */
    public String move() {
        return move;
    }

    private int dice(int n) {
        return (rnd.nextInt() >>> 1) % n;
    }

    /** Rolls the dice and moves to the next note; returns its frequency x100. */
    public int next(int[] p) {
        int tune = p[Synth.P_TUNE];
        boolean six = dice(6) == 5;
        if (tune == 3) {
            int k = dice(ROOT_MOVE.length);
            f = fold((int) ((long) f * ROOT_MOVE[k] / 10000));
            move = ROOT_TEXT[k];
        } else if (tune == 2) {
            int k = dice(PRIMES.length);
            f = fold((int) ((long) key * PRIME_RATIO[k] / 10000));
            move = PRIME_TEXT[k] + " (" + PRIMES[k] + ")";
        } else {
            int step = dice(6) - 3; // -3 .. 2
            if (step >= 0) {
                step++;             // -3 .. -1, 1 .. 3
            }
            deg += step;
            if (deg > 9 || deg < -5) {
                deg -= 2 * step;     // bounce back towards the key
            }
            f = fold(Synth.tuned(key, Synth.degreeSemi(p, deg), tune));
            move = "deg " + (deg >= 0 ? "+" : "") + deg;
        }
        if (six) {
            key = fold(f);          // modulate: the new note becomes the key
            deg = 0;
            move = move + " KEY";
        }
        return f;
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
