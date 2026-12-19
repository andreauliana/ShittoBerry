package sg;

import java.util.Random;

/**
 * Integer-only sound engine for BlackBerry 8700 series (PXA901 312 MHz, 16 MB RAM, BBOS 4.x).
 *
 * - No floats in the render loop (soft-float is very slow on this CPU).
 * - One shared 256-point sine table; every wavetable is derived from it at start-up.
 * - No net.rim / javax.microedition dependencies: runs unchanged on a desktop JVM for tests.
 * - Output: complete WAV file (mono, 16 bit, RATE Hz) in one byte[].
 * - Java 1.3-style syntax only (no generics, autoboxing, foreach).
 */
public final class Synth {

    /** Full quality: 16 kHz is in the documented WAV rate list (8/16/22.05/32/44.1/48); 11.025 is not. */
    public static final int RATE_HQ = 16000;
    /** Fast: 8 kHz, half the CPU work (lo-fi, darker): the screen plays with it, HQ only for sampling loops. */
    public static final int RATE_FAST = 8000;
    /** Sample rate of the next render (set by the caller with setRate; the desktop tests keep 16 kHz). */
    public static int RATE = RATE_HQ;

    public static void setRate(int r) {
        RATE = (r == RATE_FAST) ? RATE_FAST : RATE_HQ;
    }

    // ---- engines ----
    public static final int E_SINE = 0;
    public static final int E_SQUARE = 1;
    public static final int E_SAW = 2;
    public static final int E_TRI = 3;
    public static final int E_NOISE = 4;
    public static final int E_FM = 5;
    public static final int E_SUPER = 6;
    public static final int E_PLUCK = 7;
    public static final int E_ORGAN = 8;
    public static final int E_WTAB = 9;
    public static final int E_BELL = 10;
    public static final int E_DRONE = 11;
    public static final int E_ZAP = 12;
    public static final int E_STACK = 13;
    public static final int ENGINES = 14;
    public static final String[] ENGINE_NAMES = {
        "SINE", "SQUARE", "SAW", "TRI", "NOISE", "FM", "SUPER", "PLUCK",
        "ORGAN", "WTAB", "BELL", "DRONE", "ZAP", "STACK"
    };

    // ---- parameters ----
    public static final int P_ENGINE = 0;
    public static final int P_TIMBRE = 1;   // sine/tri: wavefold | pulse: width | saw: sub osc | noise: pitch hold
                                            // fm/bell: mod index | super: unison mix | pluck: brightness
                                            // organ: harmonic spread | wtab: table morph | drone: fold | zap: sweep depth
                                            // stack: level of the stacked interval
    public static final int P_COLOR = 2;    // fm: ratio 1-8 | bell: inharmonic ratio | super/organ/wtab/drone: detune
                                            // pluck: sustain | noise: >=50 periodic | zap: <50 down, >=50 up
                                            // stack: <25 fifth below, <50 fourth below, <75 octave up, else
                                            // 'castle' (fourth below + fifth + octave above)
    public static final int P_LENGTH = 3;   // 100 ms .. 4.1 s
    public static final int P_ATTACK = 4;   // 0 .. 500 ms (quadratic)
    public static final int P_DECAY = 5;    // SUSTAIN on screen since v2.0: the level the sound decays to, 0 = nothing, 100 = holds
    public static final int P_CUTOFF = 6;   // 2-pole lowpass, closes along the envelope; 100 = bypass
    public static final int P_CRUSH = 7;    // lo-fi in steps, like old samplers: see CRUSH_NAMES
    public static final int P_DRIVE = 8;    // soft saturation
    public static final int P_LFO_RATE = 9; // 0.05 .. 12.5 Hz
    public static final int P_LFO_DEPTH = 10;
    public static final int P_LFO_DEST = 11;
    public static final int P_PLAY = 12;    // NOTE / CHORD / ARP x4
    public static final int P_SCALE = 13;
    public static final int P_STEP = 14;    // arp step 60 .. 500 ms
    public static final int P_BITS = 15;    // output resolution: 16 / 14 / 12 / 10 / 8 bit
    public static final int P_PROG = 16;    // hidden since v2.0: inversion of the open 5-voice chord (0 root, 1, 2), set by SEQ
    public static final int P_VOICE = 17;   // 3 / 4 / 5 voices
    public static final int P_TUNE = 18;    // EQUAL / JUST / PRIME / ROOTS / GOLDEN
    public static final int P_RELEASE = 19; // fade-out at the end: 0 = cut, 100 = last 60% of the note
    public static final int P_SPACE = 20;   // small reverb + dotted-1/8 delay in one knob (mono: no ping-pong)
    public static final int P_SEED = 21;    // hidden: which roll PROG uses (a new one on every key)
    public static final int P_DEG = 22;     // hidden: chords start on scale degree P_DEG - 7 (GEN walks it)
    public static final int P_SHAPE = 23;   // hidden: colour of a CHORD (ARM walks it), 0 = plain
    public static final int P_DTIME = 25;   // DECAY on screen: how fast it falls to SUSTAIN, 20 ms .. 2 s; 100 = over the whole note (the old shape)
    public static final int P_CHORUS = 24;
    public static final int P_MOVE = 26;
    public static final int P_BPM = 27;
    public static final int P_RESO = 28;    // filter resonance, 0 .. 100 (light: never self-oscillates)     // SEQ page: tempo 85 + n, 85 .. 95 BPM (85 = the reference)    // SEQ page: light automatic filter moves per step, OFF / LIGHT / MORE  // OFF / CHORUS / VIBRATO: a short modulated delay on the mix
    public static final int NPARAMS = 29;

    /** Base tempo: PROG chords snap to half beats, ECHO is a dotted eighth, GEN keeps the grid. */
    public static int BPM = 85;
    /** The tempo row (SEQ page): 85 BPM + p[P_BPM], 85 .. 95. Call before a render. */
    public static void useTempo(int[] p) {
        BPM = 85 + Math.max(0, Math.min(10, p[P_BPM]));
    }
    /** Echo time: dotted eighth = 3/4 beat, in samples. */
    public static int echoSamples() {
        return RATE * 60 * 3 / (4 * BPM);
    }

    public static final String[] PARAM_NAMES = {
        "ENGINE", "TONE", "COLOR", "LENGTH", "ATTACK", "SUSTAIN", "CUTOFF", "CRUSH", "DRIVE",
        "LFO RATE", "LFO", "LFO DEST", "PLAY", "SCALE", "STEP", "BITS",
        "PROG", "VOICES", "TUNE", "RELEASE", "SPACE", "SEED", "DEG", "SHAPE", "CHORUS", "DECAY", "MOVE", "BPM", "RESO"
    };
    public static final int[] PARAM_MAX = {
        ENGINES - 1, 100, 100, 100, 100, 100, 100, 5, 100, 100, 100, 4, 4, 3, 100, 4, 4, 2, 4, 100, 100, 9999, 20, 3, 2, 100, 2, 10, 100
    };

    /** The engines offered on screen (the others stay for the probe): simple sources only. */
    public static final int[] ENGINE_CHOICES = {E_SINE, E_TRI, E_SQUARE, E_SUPER, E_STACK};
    // CRUSH steps: bit depth and sample rate of classic samplers / trackers / sound cards
    public static final String[] CRUSH_NAMES = {"CLEAN", "AKAI 12", "SB 22k", "SB 11k", "FT 8363", "MOD 4k"};
    private static final int[] CRUSH_BITS = {16, 12, 8, 8, 8, 8};
    private static final int[] CRUSH_HZ = {0, 0, 22050, 11025, 8363, 4181};
    public static final String[] CHORUS_NAMES = {"OFF", "CHORUS", "VIBRATO"};
    public static final String[] MOVE_NAMES = {"OFF", "LIGHT", "MORE"};
    public static final String[] LFO_DEST_NAMES = {"OFF", "PITCH", "CUTOFF", "AMP", "TIMBRE"};
    public static final int PLAY_NOTE = 0;
    public static final int PLAY_CHORD = 1;
    public static final int PLAY_PROG = 2;
    public static final int PLAY_ARP = 3;
    public static final int PLAY_ARP_RND = 4;
    public static final String[] PLAY_NAMES = {"NOTE", "CHORD", "PROG", "ARP", "ARP RND"};
    public static final String[] SCALE_NAMES = {"MINOR", "DORIAN", "PENTA", "LYDIAN"};
    private static final int[][] SCALES = {
        {0, 2, 3, 5, 7, 8, 10},
        {0, 2, 3, 5, 7, 9, 10},
        {0, 3, 5, 7, 10},
        {0, 2, 4, 6, 7, 9, 11}
    };

    // ---- progressions: rolled, never a fixed formula (see progRoll). Kept only for old slots.
    public static final int PROG_DICE = 4;
    private static final String[] ROMAN = {"I", "II", "III", "IV", "V", "VI", "VII"};
    public static final String[] VOICE_NAMES = {"3", "4", "5"};
    // chord shapes as scale-degree steps above the chord root, by number of voices; the first is
    // the plain one (CHORD, and the first chord of a PROG), the others colour a rolled PROG.
    // 3: triad, sus2, sus4 | 4: 7th, add9, 6th, 7sus4 | 5: soul (1 5 7 9 3 open), 9th, 6/9
    private static final int[][][] SHAPES = {
        {{0, 2, 4}, {0, 1, 4}, {0, 3, 4}},
        {{0, 2, 4, 6}, {0, 2, 4, 8}, {0, 2, 4, 5}, {0, 3, 4, 6}},
        {{0, 4, 6, 8, 9}, {0, 2, 4, 6, 8}, {0, 4, 5, 8, 9}}
    };
    // how likely each shape is, by VOICES: 3 voices mostly plain triads (a sus now and then),
    // 4 a mix, 5 mostly the rich colours (9th, 6/9), the soul voicing still the most common
    private static final int[][] SHAPE_W = {{11, 2, 2}, {7, 5, 3, 2}, {7, 6, 5}};
    private static final String[][] SHAPE_TEXT = {{"", "sus2", "sus4"}, {"7", "add9", "6", "7sus4"}, {"9", "9", "6/9"}};
    // "small orchestra": each voice a few cents off, chosen by its pitch (so reused tones match)
    private static final int[] DETUNE = {0, 21, -17, 13, -26};
    // strum: a voice starts this many ms later (primes), like hands on a keyboard; picked by
    // pitch like the detune, so a tone held across two chords is rendered once
    private static final int[] STRUM_MS = {0, 7, 13, 19, 23};
    public static final String[] TUNE_NAMES = {"EQUAL", "JUST", "PRIME", "ROOTS", "GOLDEN"};
    public static final int TUNE_ROOTS = 3;
    public static final int TUNE_GOLDEN = 4;
    // ratio of each semitone above the key, x10000. JUST: 5-limit. PRIME: harmonic series (7, 11, 13, 17).
    private static final int[][] TUNE_RATIO = {
        null,
        {10000, 10667, 11250, 12000, 12500, 13333, 14063, 15000, 16000, 16667, 18000, 18750},
        {10000, 10625, 11250, 11667, 12500, 13333, 13750, 15000, 16250, 16667, 17500, 18750}
    };
    // ROOTS: chord = 1 : sqrt2 : sqrt3 : 2 (sqrt1..sqrt4), x10000
    private static final int[] ROOTS = {10000, 14142, 17321, 20000};
    // GOLDEN: chord = 1 : sqrt(phi) : phi : 2 (phi = 1.618, the golden section), x10000
    private static final int[] GOLDEN = {10000, 12720, 16180, 20000};

    // ---- presets: ENG TIMB COLOR LEN ATK DEC CUT CRUSH DRIVE LFOR LFOD LFOT PLAY SCALE STEP ----
    // TIMBRE: the sounds. The first ten are the legacy base, rebuilt from Andrea's own WAV
    // recordings and SunVox/XM multisamples; after them only three additions (FOG, CHOIR, and
    // BASIC: the light start-up sound, a note in well under a second on the 8707).
    public static final String[] PRESET_NAMES = {
        "TAPE",
        "WARP",
        "DRIFT",
        "HALO",
        "CASTLE",
        "SHIMMER",
        "EPIANO",
        "FALLDANCE",
        "7LEAD",
        "ALBINO",
        "FOG",
        "CHOIR",
        "BASIC"
    };
    /** How many presets come from Andrea's own sounds (the legacy base, first in the list). */
    public static final int LEGACY = 10;
    public static final int PRESET_MAX = PRESET_NAMES.length - 1;
    /** The sound at start-up and on INIT: BASIC, the quickest to render. */
    public static final int INIT_PRESET = PRESET_MAX;
    // ENG TIMB COLOR LEN ATK DEC CUT CRUSH DRIVE LFOR LFOD LFOT PLAY SCALE STEP BITS PROG VOICE TUNE REL SPACE SEED
    // lengths are kept so that a chord renders in a few seconds on the 8707 (see test/CpuDemo)
    private static final int[][] PRESETS = {
        {0,0,0,45,24,55,100,0,0,35,8,1,1,0,30,0,0,1,0,50,45,0}, // TAPE - from Andrea's 2021 recording: clean sine, slow tape wow (1.6 Hz, +-5 cents), soft fade, room
        {0,0,0,28,12,10,100,0,0,56,25,1,1,0,30,0,0,1,0,30,35,0}, // WARP - from Andrea's recording '0001 1-Audio': dark sine mallet, 4 Hz warped-tape vibrato, 1.2 s
        {8,0,40,45,63,100,100,0,0,9,20,2,1,0,30,0,0,1,0,60,50,0}, // DRIFT - from Andrea's recording '0009 21': soft sine drone, a detuned partner beating slowly, slow swell
        {0,0,0,45,56,90,100,0,0,66,30,1,1,0,30,0,0,1,0,50,40,0}, // HALO - from Andrea's recording '0001 15': clean sine pad, deep 5.5 Hz vibrato (sidebands -12 dB)
        {13,70,80,45,15,30,100,0,0,0,0,0,1,0,30,0,0,1,0,50,40,0}, // CASTLE - Andrea's pad: sine + fourth below + fifth and octave above, slow fade
        {13,100,60,45,30,15,100,0,0,0,0,0,1,0,30,0,0,1,0,40,50,0}, // SHIMMER - Andrea's shimmer: sine + octave at the same level, settles low
        {0,0,0,45,3,10,100,0,0,72,6,3,1,1,30,0,0,2,0,30,25,0}, // EPIANO - Andrea's e-piano: clean sine, soft hit, ~12 dB/s fade, faint tremolo
        {13,35,10,23,8,5,100,0,0,76,12,1,1,0,30,0,0,1,0,40,30,0}, // FALLDANCE - Andrea's pluck: sine + fifth below, 7 Hz vibrato, 1 s
        {13,32,10,45,61,100,100,0,0,72,6,1,1,0,30,0,0,1,0,20,25,0}, // 7LEAD - Andrea's lead: sine + soft fifth below, slow swell, held, vibrato
        {2,55,0,33,3,12,55,0,25,72,8,1,1,0,30,0,0,1,0,30,15,0}, // ALBINO - Andrea's bass: saw + sub, quick decay, a little wobble
        {6,80,55,35,50,100,45,0,5,9,30,2,1,0,30,0,0,2,0,60,40,0}, // FOG - ambient: soft super, slow filter drift
        {9,95,30,35,59,100,70,0,0,10,30,4,1,1,30,0,0,1,0,70,55,0}, // CHOIR - ambient: digital glass / choir table that morphs (late-80s workstation pad)
        {6,60,40,15,2,60,70,0,5,0,0,0,0,0,30,0,0,0,0,30,5,0} // BASIC - super, one note (start-up sound: quick to render)
    };

    public static final int MIN_NOTE = 12;
    public static final int MAX_NOTE = 108;

    private static final int[] SIN = new int[256];
    private static final int[][] WT = new int[8][256];
    // C4..B4 in 1/100 Hz
    private static final int[] BASE = {
        26163, 27718, 29366, 31113, 32963, 34923,
        36999, 39200, 41530, 44000, 46616, 49388
    };
    // bell modulator ratios, Q8: 1, 1.41, 2, 2.76, 3.5, 4.07, 5.4, 7
    private static final int[] BELL_RATIO = {256, 362, 512, 707, 896, 1042, 1382, 1792};
    private static final String[] NOTE_NAMES = {
        "C", "C#", "D", "D#", "E", "F", "F#", "G", "G#", "A", "A#", "B"
    };

    static {
        for (int i = 0; i < 256; i++) {
            SIN[i] = (int) (Math.sin(i * 2.0 * Math.PI / 256.0) * 32767.0);
        }
        // wavetables: sine, hollow, saw, square, vowel AH, vowel OO, bell-ish, glass/choir
        int[][] rec = {
            {1, 100},
            {1, 100, 3, 60, 5, 40, 7, 25},
            {1, 100, 2, 50, 3, 33, 4, 25, 5, 20, 6, 16, 7, 14, 8, 12, 9, 11, 10, 10},
            {1, 100, 3, 33, 5, 20, 7, 14, 9, 11, 11, 9},
            {1, 60, 2, 45, 3, 30, 4, 40, 5, 80, 6, 90, 7, 60, 8, 35, 9, 15, 10, 10},
            {1, 100, 2, 70, 3, 25, 4, 8, 5, 3},
            {1, 100, 3, 70, 5, 55, 6, 20, 7, 45, 9, 30},
            {1, 40, 2, 30, 4, 100, 5, 80, 7, 60, 9, 45, 11, 25}
        };
        for (int t = 0; t < 8; t++) {
            int[] tab = WT[t];
            for (int k = 0; k < rec[t].length; k += 2) {
                int h = rec[t][k];
                int amp = rec[t][k + 1];
                for (int i = 0; i < 256; i++) {
                    tab[i] += SIN[(i * h) & 255] / 100 * amp;
                }
            }
            int pk = 1;
            for (int i = 0; i < 256; i++) {
                int a = (tab[i] < 0) ? -tab[i] : tab[i];
                if (a > pk) {
                    pk = a;
                }
            }
            for (int i = 0; i < 256; i++) {
                tab[i] = (int) ((long) tab[i] * 30000L / pk);
            }
        }
    }

    private Synth() {
    }

    // ------------------------------------------------------------------ helpers

    public static int[] defaults() {
        int[] p = new int[NPARAMS];
        loadPreset(p, INIT_PRESET);
        initCompose(p);
        return p;
    }

    /**
     * The SEQUENCER side back to its start: one note (to hear the sound), minor, 4 voices, the
     * chord on the key you press. The sound in p is not touched.
     */
    public static void initCompose(int[] p) {
        p[P_PLAY] = PLAY_NOTE;
        p[P_SCALE] = 0;
        p[P_VOICE] = 1;
        p[P_PROG] = 0;
        p[P_DEG] = 7;
        p[P_SHAPE] = 0;
    }

    public static void loadPreset(int[] p, int idx) {
        int n = PRESETS[idx].length;
        System.arraycopy(PRESETS[idx], 0, p, 0, n);
        if (n <= P_PROG) { // older 15-value presets
            p[P_PROG] = 0;
            p[P_VOICE] = 0;
            p[P_TUNE] = 0;
        }
        if (n <= P_RELEASE) {
            // older rows: sustained sounds get a slow tail, short ones a quick one
            p[P_RELEASE] = (p[P_DECAY] >= 60) ? 40 : 15;
        }
        if (n <= P_DEG) {
            p[P_DEG] = 7; // chords on the root you press
        }
        if (n <= P_SHAPE) {
            p[P_SHAPE] = 0; // plain chord
        }
        if (n <= P_SPACE) {
            p[P_SPACE] = 5; // always a little air
        }
        if (n <= P_CHORUS) {
            String k = "|" + PRESET_NAMES[idx] + "|";
            p[P_CHORUS] = CHORUS_ON.indexOf(k) >= 0 ? 1 : (VIBRATO_ON.indexOf(k) >= 0 ? 2 : 0);
        }
        if (n <= P_RESO) {
            p[P_RESO] = 0; // presets: no resonance (they sound as they always did)
        }
        if (n <= P_DTIME) {
            p[P_DTIME] = 100; // decay over the whole note: every preset sounds as it always did
        }
        if (n <= P_BITS) {
            // retro-futuro presets get the 12-bit sampler grit, everything else stays 16-bit
            p[P_BITS] = PRESET_NAMES[idx].startsWith("VHS") ? 2 : 0;
        }
    }

    // CHORUS of each preset, by name (rows predate the column): pads get the 80s chorus, the tape one wobbles
    private static final String CHORUS_ON = "|FOG|CHOIR|";
    private static final String VIBRATO_ON = "|";

    // the sound part of a preset, for naming an INT slot after the preset it is closest to
    private static final int[] SOUND = {P_TIMBRE, P_ATTACK, P_LENGTH, P_RELEASE, P_CUTOFF, P_DRIVE, P_SPACE, P_LFO_DEPTH};

    /** The built-in preset whose sound is closest to p (same engine first), for INT names. */
    public static int nearestPreset(int[] p) {
        int best = 0;
        int bestD = Integer.MAX_VALUE;
        int[] q = new int[NPARAMS];
        for (int i = 0; i <= PRESET_MAX; i++) {
            loadPreset(q, i);
            int d = (q[P_ENGINE] == p[P_ENGINE]) ? 0 : 1000;
            for (int k = 0; k < SOUND.length; k++) {
                int x = q[SOUND[k]] - p[SOUND[k]];
                d += x < 0 ? -x : x;
            }
            d += (q[P_CRUSH] == p[P_CRUSH] ? 0 : 30) + (q[P_CHORUS] == p[P_CHORUS] ? 0 : 20);
            if (d < bestD) {
                bestD = d;
                best = i;
            }
        }
        return best;
    }

    // what a preset does NOT change: the harmony stays the one you chose
    private static final int[] HARMONY = {P_PLAY, P_SCALE, P_VOICE, P_PROG, P_SEED, P_DEG, P_SHAPE, P_MOVE, P_BPM};

    /**
     * Loads only the sound of preset idx (engine, tone, envelope, filter, FX, tuning colour):
     * PLAY, SCALE, VOICES and the chords stay as they are, so presets are pure timbres.
     */
    public static void loadSound(int[] p, int idx) {
        int[] q = new int[NPARAMS];
        loadPreset(q, idx);
        for (int k = 0; k < HARMONY.length; k++) {
            q[HARMONY[k]] = p[HARMONY[k]];
        }
        System.arraycopy(q, 0, p, 0, NPARAMS);
    }

    private static int rnd(Random r, int lo, int hi) {
        int v = (r.nextInt() >>> 1) % (hi - lo + 1);
        return lo + v;
    }

    public static void randomize(int[] p, Random r) {
        p[P_ENGINE] = ENGINE_CHOICES[rnd(r, 0, ENGINE_CHOICES.length - 1)];
        p[P_TIMBRE] = rnd(r, 0, 100);
        p[P_COLOR] = rnd(r, 0, 100);
        p[P_LENGTH] = rnd(r, 6, 40);
        p[P_ATTACK] = rnd(r, 0, 30);
        p[P_DECAY] = rnd(r, 0, 100);
        p[P_DTIME] = rnd(r, 20, 100);
        p[P_RESO] = (rnd(r, 0, 2) == 0) ? rnd(r, 0, 100) : 0;
        p[P_CUTOFF] = rnd(r, 25, 100);
        p[P_CRUSH] = (rnd(r, 0, 3) == 0) ? rnd(r, 1, 5) : 0;
        p[P_DRIVE] = (rnd(r, 0, 2) == 0) ? rnd(r, 10, 100) : 0;
        p[P_LFO_RATE] = rnd(r, 0, 60);
        p[P_LFO_DEPTH] = rnd(r, 0, 60);
        p[P_LFO_DEST] = rnd(r, 0, 4);
        p[P_PLAY] = (rnd(r, 0, 2) == 0) ? rnd(r, 1, 4) : 0;
        p[P_SCALE] = rnd(r, 0, SCALES.length - 1);
        p[P_PROG] = 0;
        p[P_VOICE] = rnd(r, 0, 2);
        p[P_TUNE] = (rnd(r, 0, 3) == 0) ? 1 : 0; // random stays musical: equal or just, never the odd ratios
        p[P_STEP] = rnd(r, 10, 60);
        p[P_BITS] = (rnd(r, 0, 3) == 0) ? rnd(r, 1, 3) : 0;
        p[P_RELEASE] = rnd(r, 10, 80);
        p[P_SPACE] = rnd(r, 5, 60);
        p[P_SEED] = rnd(r, 0, 9999);
        p[P_DEG] = 7;
        p[P_SHAPE] = 0;
        p[P_CHORUS] = rnd(r, 0, 2);
    }


    /** Most voice-milliseconds one event may cost: about 20 s of rendering and ~2 MB on the 8707. */
    public static final int MAX_VOICE_MS = 20000;

    public static int lengthMs(int[] p) {
        int ms = 100 + p[P_LENGTH] * 40;
        int mode = p[P_PLAY];
        if (mode == PLAY_CHORD) {
            // long chords x many voices would freeze the phone: cap the length
            int cost = chordVoices(p);
            if (ms * cost > MAX_VOICE_MS) {
                ms = MAX_VOICE_MS / cost;
            }
        }
        if (mode == PLAY_CHORD) {
            // on the grid too (whole half beats at 85 BPM, nearest one that keeps the cap):
            // a looped chord repeats in time, in ARM and when sampled
            int h = halves(ms);
            while (h > 1 && h * 30000 / BPM * chordVoices(p) > MAX_VOICE_MS) {
                h--;
            }
            ms = h * 30000 / BPM;
        } else if (mode != PLAY_ARP && mode != PLAY_ARP_RND) {
            // NOTE and PROG sit on the BPM grid (half beats), so a sampled loop is in time;
            // for PROG this is the base length, each chord stretches it (see progLens)
            ms = halves(ms) * 30000 / BPM;
        }
        return ms;
    }

    /** Milliseconds -> whole half beats at BPM (at least 1). */
    private static int halves(int ms) {
        int h = (ms * BPM * 2 + 30000) / 60000;
        return h < 1 ? 1 : h;
    }

    /** DECAY time in ms; 100 means over the whole note (-1). */
    public static int decayMs(int[] p) {
        int d = p[P_DTIME];
        return d >= 100 ? -1 : 20 + d * d / 5;
    }

    /** ATTACK in ms: fine steps up to 125 ms (at 50), then up to 2 s at 100 for slow swells. */
    public static int attackMs(int[] p) {
        int a = p[P_ATTACK];
        return a <= 50 ? a * a / 20 : 125 + (a - 50) * (a - 50) * 3 / 4;
    }

    /** Arp step: a sixteenth at BPM (176 ms at 85), fixed so the arp is always in time. */
    public static int stepMs(int[] p) {
        return 15000 / BPM;
    }

    public static String valueText(int[] p, int i) {
        switch (i) {
            case P_ENGINE:
                return ENGINE_NAMES[p[i]];
            case P_DTIME:
                return p[i] >= 100 ? "WHOLE NOTE" : decayMs(p) + "ms";
            case P_DECAY:
                return p[i] + "%";
            case P_LENGTH:
                if (p[P_PLAY] == PLAY_PROG) {
                    int h = halves(lengthMs(p));
                    return (h / 2) + (h % 2 == 1 ? ".5" : "") + " beat";
                }
                return lengthMs(p) + "ms";
            case P_SPACE:
                return p[i] == 0 ? "DRY" : p[i] + "%";
            case P_PROG:
                return progText(p);
            case P_ATTACK:
                return attackMs(p) + "ms";
            case P_CRUSH:
                return CRUSH_NAMES[p[i]];
            case P_CHORUS:
                return CHORUS_NAMES[p[i]];
            case P_MOVE:
                return MOVE_NAMES[p[i]];
            case P_BPM:
                return (85 + p[i]) + " BPM";
            case P_LFO_DEST:
                return LFO_DEST_NAMES[p[i]];
            case P_PLAY:
                return PLAY_NAMES[p[i]];
            case P_SCALE:
                return SCALE_NAMES[p[i]];
            case P_VOICE:
                return VOICE_NAMES[p[i]];
            case P_TUNE:
                return TUNE_NAMES[p[i]];
            case P_BITS:
                return (16 - 2 * p[i]) + " bit";
            default:
                return String.valueOf(p[i]);
        }
    }

    /** Note name without octave, e.g. "F#". */
    public static String keyName(int note) {
        return NOTE_NAMES[((note % 12) + 12) % 12];
    }

    /** Semitones (from the note it is built on) of what p plays: {0} for NOTE, the chord or arp tones. */
    public static int[] playSemis(int[] p) {
        return plan0(0, p, false)[0];
    }

    /** Pitch classes (bit 0 = C) of the scale in p from key note k, for the SEQ keyboard. */
    public static int scaleMask(int k, int[] p) {
        int[] sc = SCALES[p[P_SCALE]];
        int m = 0;
        for (int i = 0; i < sc.length; i++) {
            m |= 1 << (((k + sc[i]) % 12 + 12) % 12);
        }
        return m;
    }

    /** The notes of the scale in p from key note k, e.g. "A B C D E F# G" (for the SEQ page). */
    public static String scaleText(int k, int[] p) {
        int[] sc = SCALES[p[P_SCALE]];
        StringBuffer b = new StringBuffer();
        for (int i = 0; i < sc.length; i++) {
            if (i > 0) {
                b.append(' ');
            }
            b.append(keyName(k + sc[i]));
        }
        return b.toString();
    }

    public static String noteName(int note) {
        return NOTE_NAMES[note % 12] + (note / 12 - 1);
    }

    /** MIDI note -> frequency in 1/100 Hz (integer). */
    public static int freq100(int note) {
        int o = note / 12 - 5;
        int f = BASE[note % 12];
        return (o >= 0) ? (f << o) : (f >> (-o));
    }

    private static int clampNote(int n) {
        if (n < MIN_NOTE) {
            return MIN_NOTE;
        }
        if (n > MAX_NOTE) {
            return MAX_NOTE;
        }
        return n;
    }

    private static int semi(int scale, int degree) {
        int[] sc = SCALES[scale];
        int n = sc.length;
        int oct = (degree >= 0) ? degree / n : -((n - 1 - degree) / n);
        return sc[degree - oct * n] + 12 * oct;
    }

    private static int sine(int ph) {
        int i = ph >>> 24;
        int f = (ph >>> 16) & 255;
        int a = SIN[i];
        int b = SIN[(i + 1) & 255];
        return a + (((b - a) * f) >> 8);
    }

    private static int wt(int[] t, int ph) {
        int i = ph >>> 24;
        int f = (ph >>> 16) & 255;
        int a = t[i];
        int b = t[(i + 1) & 255];
        return a + (((b - a) * f) >> 8);
    }

    /** Wavetable morph: pos 0..100 crosses the 8 tables. */
    private static int morph(int ph, int pos) {
        int m = pos * 1791 / 100;
        int ti = m >> 8;
        int mf = m & 255;
        int a = wt(WT[ti], ph);
        int b = wt(WT[ti + 1], ph);
        return a + (((b - a) * mf) >> 8);
    }

    /** Triangle-style wavefolder, v in +-32768, gain 1x..4x. */
    private static int fold(int v, int timbre) {
        if (timbre == 0) {
            return v;
        }
        v = v * (100 + timbre * 3) / 100;
        int m = (v + 32768) & 0x1FFFF;
        if (m > 65535) {
            m = 131071 - m;
        }
        return m - 32768;
    }

    /** Phase increment with LFO vibrato (vq = lfo * depth, 0 = off). */
    private static int adj(int inc, int vq) {
        return (vq == 0) ? inc : inc + (int) (((long) inc * vq) >> 26);
    }

    private static int xorshift(int x) {
        x ^= x << 13;
        x ^= x >>> 17;
        x ^= x << 5;
        return x;
    }

    private static void put32(byte[] b, int off, int v) {
        b[off] = (byte) v;
        b[off + 1] = (byte) (v >> 8);
        b[off + 2] = (byte) (v >> 16);
        b[off + 3] = (byte) (v >> 24);
    }

    private static void put16(byte[] b, int off, int v) {
        b[off] = (byte) v;
        b[off + 1] = (byte) (v >> 8);
    }

    private static void putTag(byte[] b, int off, String s) {
        for (int i = 0; i < 4; i++) {
            b[off + i] = (byte) s.charAt(i);
        }
    }

    private static int sat(int s) {
        if (s > 32767) {
            return 32767;
        }
        if (s < -32767) {
            return -32767;
        }
        return s;
    }

    // ------------------------------------------------------------------ layout / cost

    private static int arpNoteLen(int[] p) {
        int len = RATE * lengthMs(p) / 1000;
        int step = RATE * stepMs(p) / 1000;
        int nl = len;
        if (nl > 3 * step) {
            nl = 3 * step;
        }
        if (nl < RATE * 69 / 1000) {
            nl = RATE * 69 / 1000;
        }
        return nl;
    }

    /** Voices per chord: 3, 4 or 5. */
    public static int chordVoices(int[] p) {
        return 3 + p[P_VOICE];
    }

    /** Number of chords (PROG) or 1. */
    public static int progLength(int[] p) {
        return (p[P_PLAY] == PLAY_PROG) ? progRoll(p).deg.length : 1;
    }

    /** A rolled progression: scale degree, chord shape and length (half beats) of each chord. */
    public static final class Prog {
        public int[] deg;
        public int[] shape;
        public int[] half;
    }

    // how many chords: 2, 3 or 4 (prime weights, 4 most often)
    private static final int[] COUNT_W = {3, 5, 7};
    // root motion by interval in scale steps (index 1..n-1, up). 7-note scales: up a fourth 13,
    // down a third 11, up a fifth 7, steps 5, up a third 3. 5-note scale (penta) the same idea.
    private static final int[] MOVE_W7 = {0, 5, 3, 13, 7, 11, 5};
    private static final int[] MOVE_W5 = {0, 5, 11, 13, 5};
    // the chord that gives each mode its colour gets a bonus (MINOR bVI, DORIAN IV, LYDIAN II)
    private static final int[] MODE_CHORD = {5, 3, -1, 1};
    // chord length: the base, stretched by sqrt2, phi, or shrunk by 1/sqrt2, 1/phi (x10000)
    private static final int[] STRETCH = {10000, 14142, 16180, 7071, 6180};
    private static final int[] STRETCH_W = {5, 3, 2, 2, 2};

    private static int rollPick(int[] x, int[] w) {
        int sum = 0;
        for (int k = 0; k < w.length; k++) {
            sum += w[k];
        }
        if (sum <= 0) {
            return 0;
        }
        x[0] = xorshift(x[0]);
        int r = (x[0] >>> 1) % sum;
        int k = 0;
        while (r >= w[k]) {
            r -= w[k];
            k++;
        }
        return k;
    }

    /**
     * Rolls the progression of P_SEED: always starts on I (the key you press), then the root moves
     * by the dice (fourths and thirds most, like real songs), the mode's own chord comes up more,
     * no diminished chords, no back-and-forth, and the last chord leads back to I for the loop.
     * Chords get a colour (sus, add9, 6th...) and their own length on the half-beat grid.
     */
    public static Prog progRoll(int[] p) {
        int[] x = {0x9E3779B9 ^ (p[P_SEED] * 7919 + 1)};
        x[0] = xorshift(x[0]);
        int n = scaleSize(p);
        rollPick(x, COUNT_W); // (kept: same rolls as before for the chords)
        int count = 4; // always four chords: ALT+G / SEQ play them one bar each
        Prog g = new Prog();
        g.deg = new int[count];
        g.shape = new int[count];
        g.half = new int[count];
        int v = p[P_VOICE];
        int baseH = halves(100 + p[P_LENGTH] * 40);
        int[] w = new int[n];
        for (int c = 0; c < count; c++) {
            if (c > 0) {
                int prev = g.deg[c - 1];
                for (int d = 0; d < n; d++) {
                    int iv = (d - prev + n) % n;
                    int wt = (n == 7) ? MOVE_W7[iv] : (iv < MOVE_W5.length ? MOVE_W5[iv] : 0);
                    if (d == MODE_CHORD[p[P_SCALE]] && wt > 0) {
                        wt += 11;
                    }
                    if (degreeSemi(p, d + 4) - degreeSemi(p, d) == 6) {
                        wt = 0; // diminished: not for pop / R&B
                    }
                    if (c >= 2 && d == g.deg[c - 2]) {
                        wt /= 3; // no ping-pong
                    }
                    if (c == count - 1 && d == 0) {
                        wt = 0; // the loop goes back to I by itself
                    }
                    w[d] = wt;
                }
                g.deg[c] = rollPick(x, w);
                g.shape[c] = rollPick(x, SHAPE_W[v]);
                g.half[c] = Math.max(1, (baseH * STRETCH[rollPick(x, STRETCH_W)] + 5000) / 10000);
            } else {
                g.half[c] = baseH;
            }
        }
        // CPU cap: shorten the longest chords until the whole thing renders in reasonable time
        int halfMs = 30000 / BPM;
        while (true) {
            int tot = 0;
            int big = 0;
            for (int c = 0; c < count; c++) {
                tot += g.half[c];
                if (g.half[c] > g.half[big]) {
                    big = c;
                }
            }
            if (tot * halfMs * chordVoices(p) <= MAX_VOICE_MS || g.half[big] <= 1) {
                break;
            }
            g.half[big]--;
        }
        return g;
    }

    /** How many chord colours there are for v voices (0 = 3 voices). */
    public static int shapeCount(int v) {
        return SHAPES[v].length;
    }

    /** A weighted chord colour for v voices from a roll r in 0..999 (ARM uses it chord by chord). */
    public static int shapeOf(int v, int r) {
        int[] w = SHAPE_W[v];
        int sum = 0;
        for (int k = 0; k < w.length; k++) {
            sum += w[k];
        }
        int x = r * sum / 1000;
        int k = 0;
        while (k < w.length - 1 && x >= w[k]) {
            x -= w[k];
            k++;
        }
        return k;
    }

    /** True if the triad on scale degree d is diminished (left out: not for pop / R&B). */
    public static boolean diminished(int[] p, int d) {
        return degreeSemi(p, d + 4) - degreeSemi(p, d) == 6;
    }

    /** Samples of each chord of the rolled progression. */
    private static int[] progLens(int[] p) {
        int[] h = progRoll(p).half;
        int[] l = new int[h.length];
        for (int c = 0; c < h.length; c++) {
            l[c] = h[c] * RATE * 30 / BPM;
        }
        return l;
    }

    /** Roman numeral of a scale degree (0 = I). */
    public static String roman(int d) {
        return ROMAN[((d % 7) + 7) % 7];
    }

    // roman numeral of each semitone above the key (flats are implied by the scale)
    private static final int[] SEMI_DEG = {0, 1, 1, 2, 2, 3, 3, 4, 5, 5, 6, 6};

    /** Roman numeral with the chord's colour: lower case = minor, e.g. "i7", "VIadd9". */
    public static String chordName(int[] p, int d, int shape) {
        int root = degreeSemi(p, d);
        String r = ROMAN[SEMI_DEG[((root % 12) + 12) % 12]];
        // minor if the plain chord has a minor third and no major third above its root
        boolean m3 = false;
        boolean M3 = false;
        int[] v = SHAPES[p[P_VOICE]][0];
        for (int k = 1; k < v.length; k++) {
            int iv = (((degreeSemi(p, d + v[k]) - root) % 12) + 12) % 12;
            m3 |= iv == 3;
            M3 |= iv == 4;
        }
        if (m3 && !M3 && SHAPE_TEXT[p[P_VOICE]][shape].indexOf("sus") < 0) {
            r = r.toLowerCase();
        }
        return r + SHAPE_TEXT[p[P_VOICE]][shape];
    }

    /** The rolled progression for the screen, e.g. "i7-VIadd9-iv7-VII7". */
    public static String progText(int[] p) {
        Prog g = progRoll(p);
        StringBuffer b = new StringBuffer();
        int shift = p[P_DEG] - 7;
        for (int k = 0; k < g.deg.length; k++) {
            if (k > 0) {
                b.append('-');
            }
            b.append(chordName(p, g.deg[k] + shift, g.shape[k]));
        }
        return b.toString();
    }

    public static boolean isArp(int[] p) {
        return p[P_PLAY] >= PLAY_ARP;
    }

    /** Number of samples in the finished sound. */
    public static int totalSamples(int[] p, boolean loop) {
        return drySamples(p, loop) + spaceTail(p, loop);
    }

    /** Extra samples after a one-shot sound for the echo repeats to die out. */
    public static int spaceTail(int[] p, boolean loop) {
        if (loop || p[P_SPACE] == 0) {
            return 0;
        }
        return echoSamples() * (1 + p[P_SPACE] / 30);
    }

    private static int drySamples(int[] p, boolean loop) {
        int len = RATE * lengthMs(p) / 1000;
        if (p[P_PLAY] == PLAY_PROG) {
            return sum(progLens(p));
        }
        if (!isArp(p)) {
            return len;
        }
        int step = RATE * stepMs(p) / 1000;
        return loop ? 8 * step : 7 * step + arpNoteLen(p);
    }

    private static int sum(int[] a) {
        int t = 0;
        for (int i = 0; i < a.length; i++) {
            t += a[i];
        }
        return t;
    }

    /** Samples actually synthesised (voices x length, incl. loop crossfade): the CPU cost. */
    public static int workSamples(int[] p, boolean loop) {
        int len = RATE * lengthMs(p) / 1000;
        int one = loop ? len + len / 4 : len;
        switch (p[P_PLAY]) {
            case PLAY_NOTE:
                return one;
            case PLAY_CHORD:
                return chordVoices(p) * one;
            case PLAY_PROG:
                return chordVoices(p) * sum(progLens(p));
            default:
                return chordVoices(p) * arpNoteLen(p); // each chord tone rendered once
        }
    }

    // ------------------------------------------------------------------ public render API

    /** Set by the screen to stop a background (prefetch) render at once; checked every 2048 samples. */
    public static volatile boolean abort;

    // render progress for the loader bar: samples synthesised so far / expected
    private static volatile int progDone;
    private static volatile int progTotal = 1;

    /** Progress of the running render, 0 .. 99 percent. */
    public static int progress() {
        int v = (int) ((long) progDone * 100 / progTotal);
        return v > 99 ? 99 : v;
    }

    private static void startProgress(int[] p, boolean loop) {
        progDone = 0;
        progTotal = Math.max(1, workSamples(p, loop));
    }

    /** Renders one event (note, chord or arp pattern) as a complete WAV file. */
    public static byte[] play(int note, int[] p, boolean loop) {
        startProgress(p, loop);
        return toWav(renderPcm(freq100(clampNote(note)), p, loop));
    }

    /** Same as play, but the key is a frequency x100 (GEN mode walks on exact ratios). */
    public static byte[] playF(int f100, int[] p, boolean loop) {
        startProgress(p, loop);
        return toWav(renderPcm(clampF(f100), p, loop));
    }

    /** Single non-looped render. */
    public static byte[] render(int note, int[] p) {
        return play(note, p, false);
    }

    private static byte[] toWav(short[] pcm) {
        int n = pcm.length;
        byte[] out = new byte[44 + n * 2];
        putTag(out, 0, "RIFF");
        put32(out, 4, 36 + n * 2);
        putTag(out, 8, "WAVE");
        putTag(out, 12, "fmt ");
        put32(out, 16, 16);
        put16(out, 20, 1);
        put16(out, 22, 1);
        put32(out, 24, RATE);
        put32(out, 28, RATE * 2);
        put16(out, 32, 2);
        put16(out, 34, 16);
        putTag(out, 36, "data");
        put32(out, 40, n * 2);
        for (int i = 0; i < n; i++) {
            int o = 44 + i * 2;
            out[o] = (byte) pcm[i];
            out[o + 1] = (byte) (pcm[i] >> 8);
        }
        return out;
    }

    private static short[] renderPcm(int base, int[] p, boolean loop) {
        return level(space(chorus(dryPcm(base, p, loop), p, loop), p, loop));
    }

    /**
     * CHORUS (mono, like an 80s poly's chorus summed to one jack): the dry sound plus TWO copies,
     * delayed 10 +-3 ms and 14 +-3 ms by slow triangles in opposite phase (0.7 Hz), so one copy
     * goes sharp while the other goes flat: a wide, lush shimmer instead of a single beating.
     * VIBRATO: only one copy, 5 +-2 ms at 5.5 Hz, so the pitch wobbles. One cheap pass; the LFO
     * makes a whole number of cycles over the sound and loops read round, so loops stay seamless.
     */
    private static short[] chorus(short[] x, int[] p, boolean loop) {
        int m = p[P_CHORUS];
        if (m == 0) {
            return x;
        }
        boolean vib = (m == 2);
        int n = x.length;
        if (n < 64) {
            return x;
        }
        int hz100 = vib ? 550 : 70;
        int base = (RATE * (vib ? 5 : 10) / 1000) << 8;  // Q8 samples
        int base2 = (RATE * 14 / 1000) << 8;
        int dep = (RATE * (vib ? 2 : 3) / 1000) << 8;
        long cycles = ((long) n * hz100 + RATE * 50L) / (RATE * 100L);
        if (cycles < 1) {
            cycles = 1;
        }
        int inc = (int) ((cycles << 32) / n);
        int ph = 0;
        short[] y = new short[n];
        for (int i = 0; i < n; i++) {
            int t = ph >>> 16;
            int lfo = (t < 32768) ? (t * 2 - 32768) : (98303 - t * 2); // +-32767
            ph += inc;
            int wet = delayTap(x, i, base + (int) (((long) dep * lfo) >> 15), loop);
            int o;
            if (vib) {
                o = wet;
            } else {
                // second copy, opposite phase: dry 0.5 + two copies at 0.375 each
                int wet2 = delayTap(x, i, base2 - (int) (((long) dep * lfo) >> 15), loop);
                o = (x[i] * 4 + wet * 3 + wet2 * 3) >> 3;
            }
            if (o > 32767) {
                o = 32767;
            } else if (o < -32767) {
                o = -32767;
            }
            y[i] = (short) o;
        }
        return y;
    }

    /** x read d (Q8 samples) before i, linearly interpolated. */
    private static int delayTap(short[] x, int i, int d, boolean loop) {
        int j = i - (d >> 8);
        int fr = d & 255;
        int a = tap(x, j, loop);
        int b = tap(x, j - 1, loop);
        return a + (((b - a) * fr) >> 8);
    }

    private static int tap(short[] x, int j, boolean loop) {
        if (j >= 0) {
            return x[j];
        }
        return loop ? x[j + x.length] : 0;
    }

    /**
     * Evens out the level of every render with ONE clean gain (no limiter, no clipping: a knee on
     * every peak bent pure sines into a buzzy, "crushed" sound): quiet renders come up to about
     * -3 dB (at most 3x), loud, dense ones (high average level) go down, so no sound jumps out.
     */
    private static final int TARGET_PEAK = 23000;
    private static final int MAX_RMS = 6500;

    private static short[] level(short[] pcm) {
        int n = pcm.length;
        int pk = 0;
        long sq = 0;
        for (int i = 0; i < n; i++) {
            int a = pcm[i];
            if (a < 0) {
                a = -a;
            }
            if (a > pk) {
                pk = a;
            }
            sq += ((long) a * a) >> 8;
        }
        if (pk < 64 || n == 0) {
            return pcm; // silence stays silence
        }
        int g = TARGET_PEAK * 256 / pk; // Q8
        if (g > 768) {
            g = 768;
        }
        // dense sounds (organ, square chords) sound louder at the same peak: cap the average level
        int rms = isqrt((int) Math.min(Integer.MAX_VALUE, (sq / n) << 8));
        if (rms > 0 && (long) rms * g / 256 > MAX_RMS) {
            g = MAX_RMS * 256 / rms;
        }
        if (g == 256) {
            return pcm;
        }
        for (int i = 0; i < n; i++) {
            int v = (pcm[i] * g) >> 8;
            pcm[i] = (short) (v > 32767 ? 32767 : (v < -32767 ? -32767 : v));
        }
        return pcm;
    }

    private static int isqrt(int x) {
        int r = 0;
        int bit = 1 << 30;
        while (bit > x) {
            bit >>= 2;
        }
        while (bit != 0) {
            if (x >= r + bit) {
                x -= r + bit;
                r = (r >> 1) + bit;
            } else {
                r >>= 1;
            }
            bit >>= 2;
        }
        return r;
    }

    // reverb: 4 parallel combs (70-85 ms: a hall, not a box) and 2 allpasses, all prime lengths
    // (no common echoes), in samples at 16 kHz
    private static final int[] COMB = {1117, 1187, 1277, 1361};
    private static final int[] ALLPASS = {347, 113};

    /**
     * SPACE: a reverb plus a darker and darker dotted-1/8 delay at BPM, one knob for both:
     * 0 = dry, 50 = a clear room and echo, 100 = mostly wet (the dry sound at under half).
     * One pass over the finished mono mix, so it costs little next to the oscillators.
     * HOLD loops run it three times round, so the tail wraps into the loop without a gap.
     */
    private static short[] space(short[] x, int[] p, boolean loop) {
        int s = p[P_SPACE];
        if (s == 0) {
            return x;
        }
        // a curve that opens up early: 10 -> 32, 30 -> 55, 60 -> 77, 100 -> 100, so the low
        // and middle of the knob are already a clear room (they were barely audible before)
        s = isqrt(s * 100);
        // the delay comes forward in the upper half: more level and more repeats above 50%
        final int hi = s > 50 ? s - 50 : 0;
        final int dFb = 8000 + s * 120 + hi * 70;  // delay feedback x/32768: 0.24 .. 0.61, 0.71 at 100
        final int dWet = s * 150 + hi * 130;       // delay level: 5 -> 2%, 50 -> 23%, 95 -> 61%
        final int cFb = 23000 + s * 58;    // comb feedback: 0.70 .. 0.88 (decay ~1 s .. ~4 s)
        final int rWet = s * 260;          // reverb level: 5 -> 4%, 50 -> 40%, 100 -> 79%
        final int dry = 32767 - s * 150 - hi * 60; // the dry sound steps back as the space grows: 100 -> 45%
        int n = x.length;
        int total = loop ? n : n + spaceTail(p, false);
        int[] dl = new int[echoSamples()];
        int dp = 0;
        int dLp = 0;
        // the reverb runs at half the sample rate (every other sample, then interpolated): half
        // the cost, and the room only loses the top octave, which the comb lowpass dims anyway
        int[][] cb = new int[COMB.length][];
        for (int k = 0; k < COMB.length; k++) {
            cb[k] = new int[COMB[k] * RATE / RATE_HQ / 2]; // same room size in time at any rate
        }
        int[] cp = new int[COMB.length];
        int[] cLp = new int[COMB.length];
        int[][] ab = new int[ALLPASS.length][];
        for (int k = 0; k < ALLPASS.length; k++) {
            ab[k] = new int[Math.max(1, ALLPASS[k] * RATE / RATE_HQ / 2)];
        }
        int[] ap = new int[ALLPASS.length];
        int[] acc32 = new int[total];
        // a loop first runs over its own end (1.5 s, or twice round a short loop) so the
        // echoes and the room are already ringing when the real pass starts: the tail wraps
        // into the head and the loop is seamless, for the price of 1 s instead of whole passes
        int warm = loop ? (n >= 2 * RATE ? 3 * RATE / 2 : 2 * n) : 0; // the bigger room needs a longer run-in
        int wrap = loop ? n : total;
        int i = loop ? (n - warm % n) % n : 0;
        int steps = warm + total;
        int prevIn = 0;
        int wLp = 0;
        int rPrev = 0;
        int rCur = 0;
        for (int t = 0; t < steps; t++) {
            int in = (i < n) ? x[i] : 0;
            // delay with a lowpass in the feedback: every repeat is darker
            int del = dl[dp];
            dLp += (del - dLp) >> 2;
            dl[dp] = in + ((dLp * dFb) >> 15);
            if (++dp == dl.length) {
                dp = 0;
            }
            int wet;
            if ((t & 1) == 0) {
                prevIn = in;
                wet = (rPrev + rCur) >> 1;
            } else {
                // reverb, one step for two samples
                int rin = (prevIn + in) >> 2;
                int acc = 0;
                for (int k = 0; k < 4; k++) {
                    int[] b = cb[k];
                    int y = b[cp[k]];
                    cLp[k] += (y - cLp[k]) >> 1;
                    b[cp[k]] = rin + ((cLp[k] * cFb) >> 15);
                    if (++cp[k] == b.length) {
                        cp[k] = 0;
                    }
                    acc += y;
                }
                for (int k = 0; k < 2; k++) {
                    int[] b = ab[k];
                    int bo = b[ap[k]];
                    int y = bo - (acc >> 1);
                    b[ap[k]] = acc + (y >> 1);
                    if (++ap[k] == b.length) {
                        ap[k] = 0;
                    }
                    acc = y;
                }
                rPrev = rCur;
                rCur = acc;
                // half rate back to full: the samples in time order (rPrev, then the midpoint to
                // rCur). Before v2.0 the order zig-zagged back in time, which mirrored every note
                // to (rate/2 - f): a faint high whistle in every sound with SPACE on.
                wet = rPrev;
            }
            // a gentle lowpass on the room: what is left of the mirror images goes too
            wLp += (wet - wLp) >> 1;
            wet = wLp;
            if (t >= warm) {
                acc32[i] = ((in * dry) >> 15) + ((del * dWet) >> 15) + ((wet * rWet) >> 15);
            }
            if (++i == wrap) {
                i = 0;
            }
        }
        // back to 16 bit with one gain if the sum went over (never clipped: no grit)
        int pk = 1;
        for (int k = 0; k < total; k++) {
            int a = acc32[k] < 0 ? -acc32[k] : acc32[k];
            if (a > pk) {
                pk = a;
            }
        }
        int g = pk > 32000 ? (int) (32000L * 65536 / pk) : 65536;
        // a one-shot tail fades out over its last quarter, so a long room never stops dead
        int fadeFrom = loop ? total : total - (total - n) / 4;
        int fadeLen = total - fadeFrom;
        short[] out = new short[total];
        for (int k = 0; k < total; k++) {
            int v = (int) (((long) acc32[k] * g) >> 16);
            if (k >= fadeFrom && fadeLen > 0) {
                v = (int) ((long) v * (total - k) / fadeLen);
            }
            out[k] = (short) v;
        }
        return out;
    }

    private static short[] dryPcm(int base, int[] p, boolean loop) {
        int len = RATE * lengthMs(p) / 1000;
        int mode = p[P_PLAY];
        int[][] f = plan(base, p, true);
        if (mode == PLAY_NOTE) {
            return voice(f[0][0], p, len, loop);
        }
        if (mode == PLAY_CHORD) {
            int[] mix = new int[len];
            for (int k = 0; k < f[0].length; k++) {
                int off = strum(f[0][k], len);
                // one-shot: a late voice is shorter, so it still ends (and fades) with the others
                add(mix, voice(detune(f[0][k]), p, loop ? len : len - off, loop), off, loop);
            }
            return level(mix, f[0].length);
        }
        if (mode == PLAY_PROG) {
            // one chord after the other; each has its own envelope, so a HOLD loop restarts cleanly
            int[] lens = progLens(p);
            int[] mix = new int[sum(lens)];
            // common tones (voice leading keeps them) are rendered once and reused:
            // a voice depends only on its frequency, so this saves CPU without changing the sound
            // each chord ends exactly where the next begins: the voices never overlap
            int[] doneF = new int[f.length * 5];
            int[] doneL = new int[doneF.length];
            short[][] doneV = new short[doneF.length][];
            int nDone = 0;
            int at = 0;
            for (int c = 0; c < f.length; c++) {
                len = lens[c];
                for (int k = 0; k < f[c].length; k++) {
                    int off = strum(f[c][k], len);
                    int vl = len - off;
                    short[] v = null;
                    for (int j = 0; j < nDone; j++) {
                        if (doneF[j] == f[c][k] && doneL[j] == vl) {
                            v = doneV[j];
                            break;
                        }
                    }
                    if (v == null) {
                        v = voice(detune(f[c][k]), p, vl, false);
                        if (nDone < doneF.length) {
                            doneF[nDone] = f[c][k];
                            doneL[nDone] = vl;
                            doneV[nDone++] = v;
                        }
                    } else {
                        progDone += vl; // reused: count it as done for the loader
                    }
                    add(mix, v, at + off, false);
                }
                at += len;
            }
            return level(mix, f[0].length);
        }
        // arpeggio of 8 steps; note tails overlap and (in loop mode) wrap around
        int step = RATE * stepMs(p) / 1000;
        int nl = arpNoteLen(p);
        int[] mix = new int[drySamples(p, loop)];
        // the arp repeats the few chord tones: render each one once and reuse it
        short[][] tone = new short[8][];
        for (int k = 0; k < 8; k++) {
            for (int j = 0; j < k && tone[k] == null; j++) {
                if (f[j][0] == f[k][0]) {
                    tone[k] = tone[j];
                }
            }
            if (tone[k] == null) {
                tone[k] = voice(f[k][0], p, nl, false);
            }
            add(mix, tone[k], k * step, loop);
        }
        short[] out = new short[mix.length];
        for (int i = 0; i < mix.length; i++) {
            out[i] = (short) sat((mix[i] * 3) >> 2);
        }
        return out;
    }

    /** Strum offset of a voice in samples (never more than a quarter of the chord). */
    private static int strum(int f100, int len) {
        int o = RATE * STRUM_MS[(f100 / 11) % STRUM_MS.length] / 1000;
        return o < len / 4 ? o : len / 4;
    }

    /** A few cents up or down, picked by the pitch itself. */
    private static int detune(int f100) {
        return f100 + (int) ((long) f100 * DETUNE[(f100 / 7) % DETUNE.length] / 10000);
    }

    /** Adds v into mix at off; past the end it wraps (loop) or is dropped. */
    private static void add(int[] mix, short[] v, int off, boolean wrap) {
        int total = mix.length;
        for (int i = 0; i < v.length; i++) {
            int pos = off + i;
            if (pos >= total) {
                if (!wrap) {
                    break;
                }
                pos %= total;
            }
            mix[pos] += v[i];
        }
    }

    /** Mix of n voices back to 16 bit (about 1/n, a little hotter). */
    private static short[] level(int[] mix, int n) {
        short[] out = new short[mix.length];
        final int g = 103 * 65536 / (100 * n); // multiply + shift: no division per sample
        for (int i = 0; i < mix.length; i++) {
            out[i] = (short) sat((int) (((long) mix[i] * g) >> 16));
        }
        return out;
    }

    /**
     * The notes of one event as semitone offsets from the pressed key (equal temperament):
     * NOTE {{0}}, CHORD {one chord}, PROG {one chord per step}, ARP {8 single notes}.
     * Used by the MIDI and TONE outputs; ROOTS is rounded to the nearest semitone there.
     */
    public static int[][] chords(int note, int[] p) {
        return plan(freq100(clampNote(note)), p, false);
    }

    /** Key frequency x100 -> semitones (freq false) or frequencies x100 (freq true) of every step. */
    /** Only a floor against mud: chord / arp voices under 60 Hz (kick range) go up an octave; nothing is filtered. */
    public static final int LOW_F100 = 6000;

    private static int[][] plan(int base, int[] p, boolean freq) {
        int[][] o = plan0(base, p, freq);
        if (freq && p[P_PLAY] != PLAY_NOTE) {
            for (int c = 0; c < o.length; c++) {
                for (int k = 0; k < o[c].length; k++) {
                    while (o[c][k] < LOW_F100) {
                        o[c][k] *= 2;
                    }
                }
            }
        }
        return o;
    }

    private static int[][] plan0(int base, int[] p, boolean freq) {
        int mode = p[P_PLAY];
        if (mode == PLAY_NOTE) {
            return new int[][] {{freq ? base : 0}};
        }
        int shift = p[P_DEG] - 7; // GEN: the chord on another degree of the same key (diatonic)
        int v = p[P_VOICE];
        int[] degs = {0};
        int[] shapes = {Math.min(p[P_SHAPE], SHAPES[v].length - 1)};
        if (mode == PLAY_PROG) {
            Prog g = progRoll(p);
            degs = g.deg;
            shapes = g.shape;
        }
        int[][] out = new int[degs.length][];
        for (int c = 0; c < degs.length; c++) {
            out[c] = chordTones(base, p, degs[c] + shift, SHAPES[v][shapes[c]], freq);
        }
        if (mode >= PLAY_ARP) {
            // the arp plays the notes of the chord, in the same register as CHORD (not above it)
            int[] ch = out[0];
            for (int i = 1; i < ch.length; i++) { // sort low to high
                for (int j = i; j > 0 && ch[j] < ch[j - 1]; j--) {
                    int t = ch[j];
                    ch[j] = ch[j - 1];
                    ch[j - 1] = t;
                }
            }
            int[] seq = arpSeq(mode, base / 100, ch.length);
            int[][] a = new int[8][1];
            for (int k = 0; k < 8; k++) {
                a[k][0] = ch[seq[k]];
            }
            return a;
        }
        return out;
    }

    /** The tones of the chord on scale degree d with the given shape (semitones or frequencies x100). */
    private static int[] chordTones(int base, int[] p, int d, int[] voicing, boolean freq) {
        int scale = p[P_SCALE];
        int tune = p[P_TUNE];
        int[] out = new int[voicing.length];
        if (tune >= TUNE_ROOTS) {
            // ROOTS / GOLDEN: the chord root from the scale, then the ratio chord above it
            int r = wrap(semi(scale, d), 0);
            int fr = tuned(base, r, 0);
            int[] rc = ratioChord(tune);
            for (int k = 0; k < voicing.length; k++) {
                int ratio = (k < rc.length) ? rc[k] : rc[k - 3] * 2; // 5th voice: an octave up
                int rs = (k < rc.length) ? ratioSemi(tune)[k] : ratioSemi(tune)[k - 3] + 12;
                out[k] = freq ? clampF((int) ((long) fr * ratio / 10000)) : r + rs;
            }
            return out;
        }
        boolean open = voicing.length == 5;
        int r0 = wrap(semi(scale, d), 0);
        for (int k = 0; k < voicing.length; k++) {
            int st;
            if (open) {
                // open voicing: root near the key, the rest spread above it (up to a tenth)
                st = r0 + semi(scale, d + voicing[k]) - semi(scale, d);
            } else {
                // keep every chord tone close to the key note: smooth voice leading between chords
                st = wrap(semi(scale, d + voicing[k]), 4);
            }
            out[k] = st;
        }
        if (open && p[P_PLAY] != PLAY_PROG) {
            // inversion (SEQ, 5 voices): the lowest 1 or 2 tones go up an octave, so another chord
            // tone is in the bass (the octave centring below keeps it around the key)
            for (int t = 0; t < p[P_PROG] && t < 2; t++) {
                int lo = 0;
                for (int k = 1; k < out.length; k++) {
                    if (out[k] < out[lo]) {
                        lo = k;
                    }
                }
                out[lo] += 12;
            }
        }
        if (open) {
            // the open 5-voice chord spans up to a tenth and a half: move it by whole octaves so it
            // sits around the key like the 3 and 4 voice chords (average 3 semitones above the key),
            // otherwise VOICES 5 sounds an octave higher than the key you pressed
            int sum = 0;
            for (int k = 0; k < out.length; k++) {
                sum += out[k];
            }
            int n = out.length;
            int sh = 0;
            while (sum + sh * n > 9 * n) {
                sh -= 12;
            }
            while (sum + sh * n <= -3 * n) {
                sh += 12;
            }
            for (int k = 0; k < n; k++) {
                out[k] += sh;
            }
        }
        if (freq) {
            for (int k = 0; k < out.length; k++) {
                out[k] = tuned(base, out[k], tune);
            }
        }
        return out;
    }

    /** ROOTS rounded to semitones (sqrt2 = 600 cents, sqrt3 = 951 cents ~ 10, 2 = 12). */
    private static final int[] ROOT_SEMI = {0, 6, 10, 12};
    /** GOLDEN rounded to semitones (sqrt phi = 417 cents ~ 4, phi = 833 cents ~ 8). */
    private static final int[] GOLDEN_SEMI = {0, 4, 8, 12};

    private static int[] ratioChord(int tune) {
        return tune == TUNE_GOLDEN ? GOLDEN : ROOTS;
    }

    private static int[] ratioSemi(int tune) {
        return tune == TUNE_GOLDEN ? GOLDEN_SEMI : ROOT_SEMI;
    }

    /** Moves st by octaves into center-6 .. center+5. */
    private static int wrap(int st, int center) {
        while (st - center > 5) {
            st -= 12;
        }
        while (st - center < -6) {
            st += 12;
        }
        return st;
    }

    // equal temperament, x10000
    private static final int[] EQUAL_RATIO = {10000, 10595, 11225, 11892, 12599, 13348, 14142, 14983, 15874, 16818, 17818, 18877};

    /** Frequency x100 of the note st semitones above the key frequency base, in tuning tune. */
    public static int tuned(int base, int st, int tune) {
        int[] tab = (tune == 1 || tune == 2) ? TUNE_RATIO[tune] : EQUAL_RATIO;
        int oct = (st >= 0) ? st / 12 : -((11 - st) / 12);
        int r = st - 12 * oct;
        long f = (long) base * tab[r] / 10000;
        f = (oct >= 0) ? (f << oct) : (f >> (-oct));
        return clampF((int) f);
    }

    /** Keeps a frequency x100 inside the playable range (C0 .. C8). */
    public static int clampF(int f) {
        int lo = freq100(MIN_NOTE);
        int hi = freq100(MAX_NOTE);
        return (f < lo) ? lo : (f > hi ? hi : f);
    }

    /** Semitones of scale degree d (any integer, octaves wrap). */
    public static int scaleSize(int[] p) {
        return SCALES[p[P_SCALE]].length;
    }

    public static int degreeSemi(int[] p, int d) {
        int n = SCALES[p[P_SCALE]].length;
        int oct = (d >= 0) ? d / n : -((n - 1 - d) / n);
        return semi(p[P_SCALE], d - oct * n) + 12 * oct;
    }

    /** Nearest MIDI note to a frequency x100 (for the MIDI / TONE outputs in GEN mode). */
    public static int noteOf(int f100) {
        int best = MIN_NOTE;
        int bd = Integer.MAX_VALUE;
        for (int n = MIN_NOTE; n <= MAX_NOTE; n++) {
            int d = Math.abs(freq100(n) - f100);
            if (d < bd) {
                bd = d;
                best = n;
            }
        }
        return best;
    }

    /** 8 arp steps as indexes into the n chord tones (low to high): up and down, or random. */
    private static int[] arpSeq(int mode, int seed, int n) {
        int[] s = new int[8];
        int rng = 0x2545F491 + seed * 7919;
        int period = 2 * n - 2;
        for (int k = 0; k < 8; k++) {
            if (mode == PLAY_ARP) {
                int i = k % period;
                s[k] = (i < n) ? i : period - i;
            } else {
                rng = xorshift(rng);
                s[k] = (rng >>> 16) % n;
            }
        }
        return s;
    }

    /** One voice; in loop mode the tail is crossfaded into the head so HOLD loops seamlessly. */
    private static short[] voice(int f100, int[] p, int len, boolean loop) {
        if (!loop) {
            short[] o = new short[len];
            synth(f100, p, len, false, o);
            return o;
        }
        int xf = len / 4;
        short[] raw = new short[len + xf];
        synth(f100, p, len + xf, true, raw);
        for (int i = 0; i < xf; i++) {
            int w = i * 32767 / xf;
            raw[i] = (short) ((raw[len + i] * (32767 - w) + raw[i] * w) >> 15);
        }
        short[] o = new short[len];
        System.arraycopy(raw, 0, o, 0, len);
        return o;
    }

    // ------------------------------------------------------------------ ARM: long loops from short tiles

    /** Set only while a tile renders: the length every oscillator must fit whole cycles into. */
    private static int tileN;

    /** inc (32-bit phase step) rounded so it makes a whole number of cycles (even if asked) in n samples. */
    private static int whole(int inc, int n, boolean even) {
        long c = ((long) inc & 0xFFFFFFFFL) * n;
        long cyc = even ? (((c + (1L << 32)) >> 33) << 1) : ((c + (1L << 31)) >> 32);
        if (cyc < 1) {
            cyc = even ? 2 : 1;
        }
        return (int) ((cyc << 32) / n);
    }

    /** Samples per half beat at BPM (the ARM grid). */
    public static int halfSamples() {
        return RATE * 30 / BPM;
    }

    /**
     * Tile length for one voice of a bar-long loop: 1/2, 1, 2 or 4 beats, the shortest where rounding
     * the pitch to whole cycles moves it by at most ~3 cents and the LFO by at most 25%.
     * 0 = this engine is not periodic (noise, pluck, zap): render it the old way.
     */
    private static int tileFor(int f100, int[] p, int beat) {
        int eng = p[P_ENGINE];
        if (eng == E_NOISE || eng == E_PLUCK || eng == E_ZAP) {
            return 0;
        }
        boolean even = (eng == E_SAW && p[P_TIMBRE] > 0) || eng == E_DRONE;
        boolean lfo = p[P_LFO_DEPTH] > 0 && p[P_LFO_DEST] != 0;
        int lfoHz100 = 5 + p[P_LFO_RATE] * p[P_LFO_RATE] / 8;
        int half = beat / 2;
        for (int m = 1; m < 8; m <<= 1) {
            int lv = m * half;
            // cycles x1000 of the note in lv samples, and the rounding error in 1/1000 cycle
            long c1000 = (long) f100 * lv * 10 / RATE;
            long unit = even ? 2000 : 1000;
            long err = c1000 % unit;
            if (err > unit / 2) {
                err = unit - err;
            }
            // cents ~ 1731 x relative error: keep it under 3 cents
            boolean pitchOk = err * 1731 <= 3 * c1000;
            boolean lfoOk = true;
            if (lfo) {
                long l1000 = (long) lfoHz100 * lv * 10 / RATE;
                long r = (l1000 + 500) / 1000 * 1000;
                if (r < 1000) {
                    r = 1000;
                }
                long d = r > l1000 ? r - l1000 : l1000 - r;
                // a slow drift (under one cycle in two beats) becomes one cycle per tile: the old
                // 1.3 s loops cut it about as often, and it keeps the cost down
                lfoOk = d * 4 <= l1000 || (m >= 4 && l1000 < 1000);
            }
            if (pitchOk && lfoOk) {
                return lv;
            }
        }
        return 4 * beat;
    }

    /** One exactly periodic voice of lv samples (the filter has settled before the tile starts). */
    private static short[] voiceTile(int f100, int[] p, int lv) {
        int warm = RATE / 20;
        short[] raw = new short[lv + warm];
        tileN = lv;
        try {
            synth(f100, p, lv + warm, true, raw);
        } finally {
            tileN = 0;
        }
        short[] o = new short[lv];
        System.arraycopy(raw, warm, o, 0, lv);
        return o;
    }

    /**
     * Dry bar-long loop of a NOTE or CHORD (ARM): each voice is a short exact tile (1-4 beats)
     * repeated over the bar, so the loop is a whole bar at the cost of about one beat per voice.
     */
    private static short[] barDry(int base, int[] p, int bar, int beat) {
        int mode = p[P_PLAY];
        int[][] f = plan(base, p, true);
        int[] tones = f[0];
        int[] mix = new int[bar];
        for (int k = 0; k < tones.length; k++) {
            int fz = (mode == PLAY_NOTE) ? tones[k] : detune(tones[k]);
            int off = (mode == PLAY_NOTE) ? 0 : strum(tones[k], beat);
            int lv = tileFor(fz, p, beat);
            short[] t = (lv > 0) ? voiceTile(fz, p, lv) : voice(fz, p, lv = beat, true);
            int j = 0;
            int pos = off;
            for (int i = 0; i < bar; i++) {
                mix[pos] += t[j];
                if (++j == lv) {
                    j = 0;
                }
                if (++pos == bar) {
                    pos = 0;
                }
            }
        }
        if (mode == PLAY_NOTE) {
            short[] o = new short[bar];
            for (int i = 0; i < bar; i++) {
                o[i] = (short) sat(mix[i]);
            }
            return o;
        }
        return level(mix, tones.length);
    }

    /** Synth samples one ARM step costs (for the loader and the CPU budget). */
    public static int armWork(int[] p) {
        int beat = 2 * halfSamples();
        int mode = p[P_PLAY];
        if (mode != PLAY_NOTE && mode != PLAY_CHORD) {
            return workSamples(p, true);
        }
        int v = (mode == PLAY_NOTE) ? 1 : chordVoices(p);
        // about one beat per voice on average, plus the bar (and 1 s) through chorus and space
        return v * (beat + RATE / 20) + 3 * beat;
    }

    /**
     * One ARM step as a WAV of exactly `halves` half beats: a bar-long seamless loop (or the arp
     * pattern) repeated to the length, with short fades at both ends so a change of player never
     * clicks. If the next step is late the player loops it and it still fades in and out.
     */
    public static byte[] playArm(int f100, int[] p, int halves) {
        int base = clampF(f100);
        int half = halfSamples();
        int beat = 2 * half;
        int bar = 4 * beat;
        int mode = p[P_PLAY];
        progDone = 0;
        progTotal = Math.max(1, armWork(p));
        short[] lp = null;
        if (mode != PLAY_NOTE && mode != PLAY_CHORD) {
            lp = renderPcm(base, p, true);
        }
        // exactly the step on the ms grid the screen counts (30000 / BPM ms per half beat)
        int n = (int) ((long) Math.max(1, halves) * (30000 / BPM) * RATE / 1000);
        short[] out = new short[n];
        if (mode == PLAY_NOTE || mode == PLAY_CHORD) {
            // the step is ONE note of the synth: the dry bar repeated to the step, shaped by
            // ATTACK and RELEASE (sustain always full), then the FX in
            // the queue (chorus, space): the sequencer gives the notes, the SYNTH page the sound
            short[] dry = barDry(base, p, bar, beat);
            short[] st = new short[n];
            int j = 0;
            for (int i = 0; i < n; i++) {
                st[i] = dry[j];
                if (++j == bar) {
                    j = 0;
                }
            }
            stepEnv(st, p);
            lp = level(space(chorus(st, p, true), p, true));
            System.arraycopy(lp, 0, out, 0, n);
        } else {
            int j = 0;
            for (int i = 0; i < n; i++) {
                out[i] = lp[j];
                if (++j == lp.length) {
                    j = 0;
                }
            }
        }
        // 8 ms in, 25 ms out: the next step starts within the fade-out, so the cut is silent
        int fin = Math.min(RATE / 125, n / 4);
        int fout = Math.min(RATE / 40, n / 4);
        for (int i = 0; i < fin; i++) {
            out[i] = (short) (out[i] * i / fin);
        }
        for (int i = 0; i < fout; i++) {
            out[n - 1 - i] = (short) (out[n - 1 - i] * i / fout);
        }
        return toWav(out);
    }

    /**
     * The envelope of one sequencer step, kept simple: attack (fade in) at the start, sustain
     * always full, release (squared) over the end of the step.
     * Control rate: one gain every 8 samples.
     */
    private static void stepEnv(short[] x, int[] p) {
        int n = x.length;
        int atk = Math.max(30, Math.min(n / 2, (int) ((long) RATE * attackMs(p) / 1000)));
        int rel = Math.max(RATE / 100, (int) ((long) n * p[P_RELEASE] * 60 / 10000));
        int env = 0;
        for (int i = 0; i < n; i++) {
            if ((i & 7) == 0) {
                int shape = 32767; // sustain always full: only attack and release shape the step
                int rem = n - i;
                if (rem < rel) {
                    int q = (int) ((long) rem * 32767 / rel);
                    shape = (int) (((long) shape * ((q * q) >> 15)) >> 15);
                }
                int att = (i < atk) ? (int) ((long) i * 32767 / atk) : 32767;
                env = (shape * att) >> 15;
            }
            x[i] = (short) ((x[i] * env) >> 15);
        }
    }

    // ------------------------------------------------------------------ the oscillator core

    private static void synth(int f100, int[] p, int n, boolean loop, short[] out) {
        final int eng = p[P_ENGINE];
        final int timbre = p[P_TIMBRE];
        final int color = p[P_COLOR];
        final int decay = p[P_DECAY];
        final int cutoff = p[P_CUTOFF];
        final int crush = p[P_CRUSH];
        final int drive = p[P_DRIVE];
        final int lfoDepth = p[P_LFO_DEPTH];
        final int lfoDest = (lfoDepth == 0) ? 0 : p[P_LFO_DEST];

        int atk = (int) ((long) RATE * attackMs(p) / 1000);
        if (atk < 30) {
            atk = 30;
        }
        if (atk > n / 2) {
            atk = n / 2;
        }

        int inc = (int) (((long) f100 << 32) / (RATE * 100L));
        final int tn = tileN;
        if (tn > 0) {
            // tile mode: every oscillator makes a whole number of cycles in tn samples, so the
            // voice repeats exactly every tn samples (a seamless loop with no crossfade)
            inc = whole(inc, tn, (eng == E_SAW && timbre > 0) || eng == E_DRONE);
        }

        final int lfoHz100 = 5 + p[P_LFO_RATE] * p[P_LFO_RATE] / 8;
        int lfoInc = (int) (((long) lfoHz100 << 32) / (RATE * 100L));
        if (tn > 0) {
            lfoInc = whole(lfoInc, tn, false);
        }
        int lfoPh = 0;

        // ---- per-engine setup
        int ph = 0;
        int ph2 = 0;
        int ph3 = 0;
        int ph4 = 0;
        int inc2 = 0;
        int inc3 = 0;
        int hi = 30000;
        int lo = -30000;
        int thr = 128;
        int rng = 0x1234567;
        int held = 0;
        int holdCnt = 0;
        int holdLen = 1;
        int[] buf = null;
        int bi = 0;
        int bn = 0;
        int ksGain = 0;
        boolean periodic = false;

        switch (eng) {
            case E_SQUARE:
                thr = 128 - timbre * 108 / 100;
                lo = -(30000 * thr) / (256 - thr);
                break;
            case E_NOISE:
                if (timbre > 0) {
                    holdLen = (RATE * 100 / f100) * timbre / 100;
                    if (holdLen < 1) {
                        holdLen = 1;
                    }
                }
                if (color >= 50) {
                    periodic = true;
                    buf = new int[127];
                    for (int j = 0; j < 127; j++) {
                        rng = xorshift(rng);
                        buf[j] = (rng >>> 16) - 32768;
                    }
                }
                break;
            case E_FM:
                inc2 = inc * (1 + color * 7 / 100);
                break;
            case E_BELL:
                inc2 = (int) (((long) inc * BELL_RATIO[color * 7 / 100]) >> 8);
                break;
            case E_SUPER: {
                int det = (int) (((long) inc * color * 29) / 100000L);
                inc2 = inc + det;
                inc3 = inc - det;
                ph2 = 0x55555555;
                ph3 = 0xAAAAAAAA;
                break;
            }
            case E_ORGAN:
            case E_WTAB:
                inc2 = inc + (int) (((long) inc * color * 17) / 100000L);
                ph2 = 0x40000000;
                break;
            case E_STACK:
                // clean sines with one interval held under / over the note (tracker one-finger
                // chord samples): the second sine is a few cents off, so the two beat slowly
                if (color < 25) {
                    inc2 = (int) (((long) inc * 2) / 3);
                } else if (color < 50 || color >= 75) {
                    inc2 = (int) (((long) inc * 3) >> 2);
                } else {
                    inc2 = inc << 1;
                }
                inc2 += (int) (((long) inc2 * 3) / 10000L);
                inc3 = (int) (((long) inc * 3) >> 1);
                break;
            case E_DRONE:
                inc2 = inc + (int) (((long) inc * color * 8) / 100000L);
                inc3 = (int) (((long) inc * 3) >> 1);
                ph2 = 0x30000000;
                break;
            case E_PLUCK: {
                // loop averages sample i with i+1, so the real period is bn - 0.5 samples
                bn = RATE * 100 / f100 + 1;
                if (bn < 2) {
                    bn = 2;
                }
                if (bn > 2048) {
                    bn = 2048;
                }
                buf = new int[bn];
                int k = 32 + timbre * 223 / 100;
                int y = 0;
                for (int j = 0; j < bn; j++) {
                    rng = xorshift(rng);
                    int x = (rng >>> 16) - 32768;
                    x = x * 3 / 4;
                    y += ((x - y) * k) >> 8;
                    buf[j] = y;
                }
                // zero-mean (the averaging loop passes DC forever) and normalise the level
                long sum = 0;
                for (int j = 0; j < bn; j++) {
                    sum += buf[j];
                }
                int mean = (int) (sum / bn);
                int pk = 1;
                for (int j = 0; j < bn; j++) {
                    buf[j] -= mean;
                    int av = (buf[j] < 0) ? -buf[j] : buf[j];
                    if (av > pk) {
                        pk = av;
                    }
                }
                for (int j = 0; j < bn; j++) {
                    buf[j] = buf[j] * 30000 / pk;
                }
                ksGain = 32400 + color * 3;
                break;
            }
            default:
                break;
        }
        if (tn > 0) {
            inc2 = (inc2 == 0) ? 0 : whole(inc2, tn, false);
            inc3 = (inc3 == 0) ? 0 : whole(inc3, tn, false);
        }

        // ---- filter / envelope setup
        final boolean useLp = cutoff < 100 || lfoDest == 2;
        final int kBase = 4 + cutoff * cutoff * 251 / 10000;
        final int kRate = 256 * RATE_HQ / RATE; // 256 at 16 kHz, 512 at 8 kHz
        // RESO: feedback of the band (y1 - y2) into the first pole, q up to 0.85 (a light peak)
        final int q8 = p[P_RESO] * 218 / 100;
        int y1 = 0;
        int y2 = 0;
        final int crushShift = 16 - CRUSH_BITS[crush];
        // sample-rate step: a new value every RATE / hz samples (fractional, 16.16), none above RATE
        int crushIncQ = (CRUSH_HZ[crush] == 0 || CRUSH_HZ[crush] >= RATE) ? 0
                : (int) (((long) CRUSH_HZ[crush] << 16) / RATE);
        if (tn > 0 && crushIncQ > 0) {
            crushIncQ = (int) ((((long) crushIncQ * tn + 32768) >> 16 << 16) / tn);
        }
        final int crushInc = crushIncQ;
        int cAcc = 0x10000;
        int cHeld = 0;
        final int driveGain = 256 + drive * 3; // at most 2.2x into the soft clip (was 4.7x: too hard)
        final int bitShift = p[P_BITS] * 2;
        final int bitHalf = (bitShift == 0) ? 0 : (1 << (bitShift - 1));

        // release: smooth (squared) fade over the last part of the note
        int rel = (int) ((long) n * p[P_RELEASE] * 60 / 10000);
        if (rel < 110) {
            rel = 110;
        }
        final int relLen = rel;

        // decay: from full to SUSTAIN over DECAY (or over the whole note, the old shape)
        int dMs = decayMs(p);
        int dLen = dMs < 0 ? n : Math.max(30, (int) ((long) RATE * dMs / 1000));
        int rAcc = 32768 << 8;
        final int rStep = rAcc / dLen;

        final int done0 = progDone;
        // tremolo depth as a shift-friendly factor (no division per sample: the 8707 CPU has no divider)
        final int tremK = lfoDepth * 32768 / 100;
        int env = 0;
        for (int i = 0; i < n; i++) {
            if ((i & 2047) == 0) {
                progDone = done0 + i;
                if (abort) {
                    throw new IllegalStateException("abort"); // a key was pressed during a background render
                }
            }
            // ---- envelope (constant in loop mode), computed every 8 samples (control rate)
            int r = rAcc >> 8;
            if (rAcc > rStep) {
                rAcc -= rStep;
            } else {
                rAcc = 0;
            }
            if (loop) {
                env = 32767;
            } else if ((i & 7) == 0 || n - i <= 8) {
                int r2 = (r * r) >> 15;
                int r3 = (r2 * r) >> 15;
                int shape = (r3 * (100 - decay) + 32767 * decay) / 100;
                int rem = n - i;
                if (rem < relLen) {
                    int q = (int) ((long) rem * 32767 / relLen);
                    shape = (int) (((long) shape * ((q * q) >> 15)) >> 15);
                }
                int att = (i < atk) ? (i * 32767 / atk) : 32767;
                env = (shape * att) >> 15;
            }

            // ---- LFO (triangle, +-32767)
            int lfo = 0;
            int vq = 0;
            int tim = timbre;
            if (lfoDest != 0) {
                lfoPh += lfoInc;
                int x = lfoPh >>> 16;
                lfo = (x < 32768) ? (x * 2 - 32768) : (98303 - x * 2);
                if (lfoDest == 1) {
                    vq = lfo * lfoDepth;
                } else if (lfoDest == 4) {
                    tim = timbre + ((lfo * lfoDepth) >> 16);
                    if (tim < 0) {
                        tim = 0;
                    } else if (tim > 100) {
                        tim = 100;
                    }
                }
            }

            // ---- oscillator
            int incNow = inc;
            int s;
            switch (eng) {
                case E_SINE:
                    s = fold(sine(ph), tim);
                    break;
                case E_SQUARE:
                    s = ((ph >>> 24) < thr) ? hi : lo;
                    break;
                case E_SAW: {
                    s = (ph >>> 16) - 32768;
                    if (tim > 0) {
                        int sub = (ph4 < 0) ? -22000 : 22000;
                        s = (s * 100 + sub * tim) / (100 + tim);
                        ph4 += adj(inc >> 1, vq);
                    }
                    break;
                }
                case E_TRI: {
                    int x = ph >>> 16;
                    int t = (x < 32768) ? (x * 2 - 32768) : (98303 - x * 2);
                    s = fold(t, tim);
                    break;
                }
                case E_NOISE:
                    if (holdCnt <= 0) {
                        if (periodic) {
                            held = buf[bi];
                            bi++;
                            if (bi >= 127) {
                                bi = 0;
                            }
                        } else {
                            rng = xorshift(rng);
                            held = (rng >>> 16) - 32768;
                        }
                        holdCnt = holdLen;
                    }
                    holdCnt--;
                    s = held;
                    break;
                case E_FM: {
                    int m = sine(ph2);
                    int beta = tim * 830;
                    beta = (int) (((long) beta * (16384 + (env >> 1))) >> 15);
                    int off = (int) ((long) m * beta * 2);
                    s = sine(ph + off);
                    ph2 += adj(inc2, vq);
                    break;
                }
                case E_BELL: {
                    int m = sine(ph2);
                    int beta = (int) (((long) tim * 830 * env) >> 15);
                    int off = (int) ((long) m * beta * 2);
                    s = sine(ph + off);
                    ph2 += adj(inc2, vq);
                    break;
                }
                case E_SUPER: {
                    int a = (ph >>> 16) - 32768;
                    int b = (ph2 >>> 16) - 32768;
                    int c = (ph3 >>> 16) - 32768;
                    s = (a * 100 + (b + c) * tim) / (100 + 2 * tim);
                    ph2 += adj(inc2, vq);
                    ph3 += adj(inc3, vq);
                    break;
                }
                case E_ORGAN: {
                    int w2 = tim;
                    int w3 = tim * tim / 100;
                    int w4 = w3 * tim / 100;
                    int w6 = w4 * tim / 100;
                    s = (sine(ph) * 100 + sine(ph << 1) * w2 + sine(ph * 3) * w3
                            + sine(ph << 2) * w4 + sine(ph * 6) * w6) / (100 + w2 + w3 + w4 + w6);
                    if (color > 0) {
                        int c2 = (sine(ph2) + sine(ph2 << 1)) >> 1;
                        s = (s * 100 + c2 * color) / (100 + color);
                        ph2 += adj(inc2, vq);
                    }
                    break;
                }
                case E_WTAB: {
                    s = morph(ph, tim);
                    if (color > 0) {
                        s = (s * 100 + morph(ph2, tim) * color) / (100 + color);
                        ph2 += adj(inc2, vq);
                    }
                    break;
                }
                case E_DRONE: {
                    int a = fold(sine(ph), tim);
                    int b = fold(sine(ph2), tim);
                    int fifth = sine(ph3);
                    int sub = sine(ph4);
                    s = (a * 80 + b * 80 + fifth * 44 + sub * 52) >> 8;
                    ph2 += adj(inc2, vq);
                    ph3 += adj(inc3, vq);
                    ph4 += adj(inc >> 1, vq);
                    break;
                }
                case E_PLUCK: {
                    int nx = bi + 1;
                    if (nx >= bn) {
                        nx = 0;
                    }
                    s = buf[bi];
                    buf[bi] = (int) (((long) (s + buf[nx]) * ksGain) >> 16);
                    bi = nx;
                    break;
                }
                case E_STACK: {
                    s = (sine(ph) * 100 + sine(ph2) * tim) / (100 + tim);
                    if (color >= 75) { // castle: also the fifth and the octave above, softer
                        s = (s * 6 + sine(ph3) + sine(ph << 1)) >> 3;
                        ph3 += adj(inc3, vq);
                    }
                    ph2 += adj(inc2, vq);
                    break;
                }
                case E_ZAP: {
                    int rr = (color < 50) ? r : (32768 - r);
                    int sweep = (tim * 8 * rr) >> 15;
                    incNow = inc + (int) (((long) inc * sweep) >> 8);
                    s = ((ph >>> 24) < 64) ? 30000 : -10000;
                    break;
                }
                default:
                    s = 0;
                    break;
            }
            ph += adj(incNow, vq);

            // ---- amplitude, tremolo, headroom
            s = (s * env) >> 15;
            if (lfoDest == 3) {
                int g = 32767 - ((((lfo + 32767) >> 1) * tremK) >> 15);
                s = (s * g) >> 15;
            }
            s = (s * 26000) >> 15;

            // ---- lowpass that closes with the envelope
            if (useLp) {
                int kk = kBase;
                if (lfoDest == 2) {
                    kk += (lfo * lfoDepth * 120) >> 22;
                }
                int k = 3 + (((kk - 3) * (16384 + (env >> 1))) >> 15);
                k = (k * kRate) >> 8; // same cutoff in Hz whatever the sample rate
                if (k < 2) {
                    k = 2;
                } else if (k > 255) {
                    k = 255;
                }
                if (q8 == 0) {
                    y1 += ((s - y1) * k) >> 8;
                    y2 += ((y1 - y2) * k) >> 8;
                    s = y2;
                } else {
                    if (k > 250) {
                        k = 250;
                    }
                    int fb = q8 + q8 * 256 / (256 - k); // fb = q + q / (1 - f): the peak stays steady
                    if (fb > 1024) {
                        fb = 1024;
                    }
                    y1 += (k * (s - y1 + ((fb * (y1 - y2)) >> 8))) >> 8;
                    y2 += ((y1 - y2) * k) >> 8;
                    s = sat(y2);
                }
            }

            // ---- drive (cubic soft clip)
            if (drive > 0) {
                s = sat((s * driveGain) >> 8);
                s = s - ((((s * s) >> 15) * s) >> 15) / 3;
                s = s * 3 / 2;
            }

            // ---- bit / rate crush
            if (crush > 0) {
                if (crushInc == 0) {
                    cHeld = s;
                } else {
                    cAcc += crushInc;
                    if (cAcc >= 0x10000) { // the old sampler takes a new value
                        cAcc -= 0x10000;
                        cHeld = s;
                    }
                }
                s = (cHeld >> crushShift) << crushShift;
            }

            if (bitShift > 0) {
                s = sat(s);
                s = ((s + bitHalf) >> bitShift) << bitShift;
            }

            out[i] = (short) sat(s);
        }
        progDone = done0 + n;
    }
}
