package sg;

import java.util.Random;

/**
 * GEN mode: a dice walk that picks the next note by itself.
 *
 * Every roll looks at moves from four families at once: square roots (sqrt2, sqrt3, the
 * proportions of Winchester), the golden section (phi, sqrt phi), pi (pi/2, 4/pi) and prime
 * harmonics (3/2, 5/4, 7/4, 11/8, 13/8...), plus plain steps along the scale. Each move is
 * weighted by how close it lands to a note of the scale, so the families meet where they agree
 * and the walk drifts through those common points. The move also colours the chord tuning.
 * None of this is named on screen. A six on the dice moves the key (a modulation).
 * Pure Java and integer only; also used by the desktop test.
 */
public final class Gen {

    // moves as ratios x10000, with the chord tuning each family suggests
    private static final int[] MOVE = {
        14142, 17321, 7071, 5774, 12247, 8165,          // square roots
        16180, 6180, 12720, 7862,                       // golden section
        15708, 6366, 12732, 7854,                       // pi
        15000, 12500, 17500, 13750, 16250, 6667, 8000   // primes 3 5 7 11 13, and back down
    };
    private static final int[] FAMILY = {
        0, 0, 0, 0, 0, 0,
        1, 1, 1, 1,
        1, 1, 1, 1,
        2, 2, 2, 2, 2, 2, 2
    };
    // chord tuning per family: square roots -> ROOTS, golden / pi -> GOLDEN, primes -> PRIME
    private static final int[] FAMILY_TUNE = {Synth.TUNE_ROOTS, Synth.TUNE_GOLDEN, 2};
    private static final int STEP_WEIGHT = 12; // weight of each plain scale step (-3..+3)

    private final Random rnd;
    private final int home;   // the pressed key, frequency x100: the walk stays within home/2 .. home*2
    private int key;          // current key (moves on a six)
    private int f;            // current note, frequency x100
    private int tune;         // chord tuning suggested by the last move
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

    /** Chord tuning for the current note (hidden: chosen by the walk, not on screen). */
    public int tune() {
        return tune;
    }

    /** What the last roll did (for the desktop test, not shown on the phone). */
    public String move() {
        return move;
    }

    private int dice(int n) {
        return (rnd.nextInt() >>> 1) % n;
    }

    /** Distance x10000 from frequency x to the nearest scale note of the current key. */
    private int offScale(int x, int[] p) {
        int best = Integer.MAX_VALUE;
        for (int d = -8; d <= 15; d++) {
            int fs = Synth.tuned(key, Synth.degreeSemi(p, d), 0);
            int dd = (int) ((long) Math.abs(x - fs) * 10000 / fs);
            if (dd < best) {
                best = dd;
            }
        }
        return best;
    }

    /** Rolls the dice and moves to the next note; returns its frequency x100. */
    public int next(int[] p) {
        int nm = MOVE.length;
        int[] cand = new int[nm + 6];
        int[] w = new int[nm + 6];
        int sum = 0;
        for (int k = 0; k < nm; k++) {
            cand[k] = fold((int) ((long) f * MOVE[k] / 10000));
            int d = offScale(cand[k], p); // 58 = about 1 cent; 300 = half a semitone
            w[k] = 1 + (d < 300 ? (300 - d) * (300 - d) / 3000 : 0);
            sum += w[k];
        }
        // plain scale steps from the nearest scale degree
        int deg0 = nearestDegree(f, p);
        for (int s = 0; s < 6; s++) {
            int step = (s < 3) ? s - 3 : s - 2; // -3 -2 -1 1 2 3
            cand[nm + s] = fold(Synth.tuned(key, Synth.degreeSemi(p, deg0 + step), 0));
            w[nm + s] = STEP_WEIGHT;
            sum += STEP_WEIGHT;
        }
        int roll = dice(sum);
        int pick = 0;
        while (roll >= w[pick]) {
            roll -= w[pick];
            pick++;
        }
        f = cand[pick];
        if (pick < nm) {
            int fam = FAMILY[pick];
            tune = (dice(2) == 0) ? FAMILY_TUNE[fam] : (dice(2) == 0 ? 1 : 0); // half the time just / equal
            move = "f" + fam + " " + MOVE[pick];
        } else {
            tune = dice(3) == 0 ? 1 : 0;
            move = "step";
        }
        if (dice(6) == 5) {
            key = fold(f); // modulate: the new note becomes the key
            move = move + " KEY";
        }
        return f;
    }

    private int nearestDegree(int x, int[] p) {
        int best = 0;
        int bd = Integer.MAX_VALUE;
        for (int d = -8; d <= 15; d++) {
            int fs = Synth.tuned(key, Synth.degreeSemi(p, d), 0);
            int dd = Math.abs(x - fs);
            if (dd < bd) {
                bd = dd;
                best = d;
            }
        }
        return best;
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
