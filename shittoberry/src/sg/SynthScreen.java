package sg;

import java.util.Random;
import net.rim.device.api.system.Application;
import net.rim.device.api.ui.Font;
import net.rim.device.api.ui.Graphics;
import net.rim.device.api.ui.container.FullScreen;

/**
 * ShittoBerry main screen: parameter list + waveform scope, driven by the QWERTY keyboard.
 * The trackwheel is optional (only fine value change + replay), because the wheel may skip.
 * Rendering and Player start run on a background thread, so the keyboard never freezes.
 */
public final class SynthScreen extends FullScreen {

    // high contrast: black background, white text, light grey hints (readable in daylight)
    private static final int BG = 0x000000;
    private static final int PANEL = 0x12161B;
    private static final int SEL = 0x24300A;      // selected row: a dark lime band
    // SEQ page has its own look: mint instead of lime, a keyboard instead of the waves
    private static final int SEQ_SEL = 0x0F2E26;  // selected row on SEQ: a dark green band
    private static final int MINT = 0x5CF2B0;     // SEQ accent: selected row, bar, keys that play
    private static final int KEY_WHITE = 0xB9C0C8; // keyboard: soft white keys (no glare on black)
    private static final int KEY_BLACK = 0x2B3138;
    private static final int LIME = 0xB6FF1A;     // hallucinated lime: selected row and waveform peaks
    private static final int WAVE_DIM = LIME;
    private static final int TRACK = 0x4A5562; // slider track: 3:1 on black, visible on a dim screen
    private static final int FG = 0xFFFFFF;
    private static final int DIM = 0xB4BCC6;
    private static final int ACC = 0xB388FF; // light violet: readable on black
    private static final int ACC2 = 0x6FA894;  // soft, less saturated green: end of the list, group name

    // Ableton-style piano: white keys on A..L, black keys on W E T Y U O P
    private static final String WHITE = "asdfghjkl";
    private static final int[] WHITE_OFF = {0, 2, 4, 5, 7, 9, 11, 12, 14};
    private static final String BLACK = "wetyuop";
    private static final int[] BLACK_OFF = {1, 3, 6, 8, 10, 13, 15};

    // the phone's system font can be changed by the user (family and size): rows, help lines and
    // the bar column are measured from the fonts at start-up, nothing assumes a font
    private int ROW_H = 14;
    private int TOP = 20; // top of the list: under the status bar (from the font)

    private final int[] p = Synth.defaults();
    private final AudioOut audio = new AudioOut();
    private final Random rnd = new Random();
    // 8700 series screen; updated from the screen's own size in paint(). Not read from
    // net.rim.device.api.system.Display: on OS 4.1 that class needs a RIM signature (RRT).
    private int w = 320;
    private int h = 240;
    private final int[] scope;
    private Font small;
    private Font keyFont;
    private Font labelFont;
    private Font bigFont;

    private static final int VISIBLE = 6;

    // ---- two pages, SPACE switches: SYNTH (the timbre) and SEQ (the generative sequencer)
    private static final int PRESET_ROW = -1; // first row of the list: the preset, chosen with B / N or the wheel
    // SYNTH page: SOUND + FX, the timbre (what a preset sets)
    private static final int[] SYNTH_ORDER = {
        // fewer rows (v2.0): LENGTH comes from the preset (SEQ sets its own), the LFO is one row
        PRESET_ROW, Synth.P_ENGINE, Synth.P_TIMBRE, Synth.P_CUTOFF, Synth.P_RESO,
        Synth.P_ATTACK, Synth.P_RELEASE, Synth.P_LFO_DEPTH,
        // FX: in the queue, after the synth, on the whole sound (chords and sequence too)
        Synth.P_SPACE, Synth.P_CHORUS, Synth.P_DRIVE, Synth.P_CRUSH
    };
    private static final int[] SYNTH_GROUPS = {0, 5, 8};
    private static final String[] SYNTH_GROUP_NAMES = {"SOUND", "SHAPE", "FX"};
    // SEQ page: how the sequencer plays from the note you press (presets never touch it)
    private static final int[] SEQ_ORDER = {Synth.P_PLAY, Synth.P_SCALE, Synth.P_VOICE, Synth.P_BPM, Synth.P_MOVE};
    private static final int[] SEQ_GROUPS = {0};
    private static final String[] SEQ_GROUP_NAMES = {"SEQ"};

    /** One-line hint shown when a parameter is selected (indexed by Synth.P_*). */
    private static final String[] HINT = {
        "ENGINE: SINE TRI SQUARE SUPER",
        "TONE: 0 = pure, 100 = rich / nasal",
        "COLOR: detune, FM ratio, brightness",
        "LENGTH: note length (SEQ sets its own)",
        "ATTACK: fade-in, up to 2 s (swell)",
        "SUSTAIN: level it holds, 0 = fades away",
        "CUTOFF: lowpass, closes as the note fades",
        "CRUSH: AKAI 12bit, SB 8bit 22/11k, FT, MOD",
        "DRIVE: soft saturation",
        "LFO RATE: speed of the slow sweep",
        "LFO: slow wobble (speed from the preset)",
        "LFO DEST: what wobbles",
        "PLAY: NOTE CHORD PROG ARP",
        "SCALE: notes the chords use",
        "STEP: arp speed",
        "BITS: output resolution",
        "PROG",
        "VOICES: notes in a chord (3, 4, 5)",
        "TUNE",
        "RELEASE: fade at the end (pads)",
        "SPACE: reverb + delay (wheel click)",
        "SEED",
        "DEG",
        "SHAPE",
        "CHORUS: off, 80s chorus, vibrato",
        "DECAY: time to fall to SUSTAIN",
        "MOVE: filter moves by itself (off/light/more)",
        "BPM: tempo, 85 (reference) to 95",
        "RESO: filter resonance (with CUTOFF < 100)"
    };

    // bottom help, always visible (most used first: a big font shows only the first lines): main keys on the left, extra functions on the right
    private static final String[][] KEYS_LEFT = {
        {"SPACE  Q", "seq page / stop"},
        {"C  V", "list up / down"},
        {"B  N", "value - / +"},
        {"Z  X", "octave"},
        {"ENTER", "next preset / INT"}
    };
    // the same column on the SEQ page: what the keys do while the sequence plays
    private static final String[][] KEYS_LEFT_SEQ = {
        {"SPACE  Q", "synth page / stop"},
        {"C  V", "list up / down"},
        {"B  N", "value - / +"},
        {"A-L", "next chord there"},
        {"Q, key", "new root"}
    };
    // functions on ALT, kept apart in their own column and colour
    private static final String[][] KEYS_RIGHT = {
        {"ALT+L", "loop to sample"},
        {"ALT+1-9", "LOAD INT n"},
        {"CAP+1-9", "SAVE INT n"},
        {"R", "play again"},
        {"ALT+I O", "volume - / +"}
    };
    private int HELP_LH = 11; // line height of the bottom help (from the font)
    private int barX = 78;    // where the value bars start: after the longest row name
    private static final int HELP_KEY = 0xC8CDD3;   // greys for the help: keys light, labels darker
    private static final int HELP_LABEL = 0x8A929C;
    private static final int PAD = 8;

    private int sel = 0;
    private int topRow = 0;
    private boolean seqPage = false;       // SPACE: the SEQ page (and the sequencer starts), again: SYNTH
    private int otherSel = 0;              // the selection of the page not shown, kept for coming back
    private volatile int[] seqNotes = null; // MIDI notes the sequencer plays now: lit on the SEQ keyboard
    private volatile String seqNow = null; // what the sequencer plays now, e.g. "Dm7  IV", for the SEQ page
    private volatile int seqKey = 60;      // the sequencer's key (it moves now and then)
    private volatile int steerNote = -1;
    private int steerRoot = 60;            // the root SEQ started from (what lastNote was then)   // a key played while SEQ runs: the next chord goes there, root stays
    private int lastMove = 1;
    private int preset = Synth.INIT_PRESET;
    private int octave = 4;
    private int lastNote = 60;
    private boolean hold = false;
    private boolean genOn = false;
    private boolean noteFresh = true;      // a key was pressed: show the big note until its sound starts
    private long noteShownAt = 0;          // ...then for NOTE_MS more, and the waveform is left alone
    private boolean noteWasVisible = true;
    private static final int NOTE_MS = 3000;
    // micro animations: a playhead over the waveform and a dot that beats at 85 BPM (ARM / loop)
    private long playStart = 0;            // when the sound on screen started
    private int loopMs = 0;                // its length
    private boolean looping = false;
    private int volume = 80;               // ALT+I / ALT+O, the player's VolumeControl (WAV output)
    private volatile int genSeed = 1;      // seed of the GEN walk: same seed + same key = same walk
    private boolean diceLock = false;      // after a recall: keys transpose the stored roll
    private String flash = null;           // SAVE / LOAD feedback: a short lime sweep
    private int flashFrame = 0;
    private java.util.TimerTask flashTask;
    private String armedTag = null;        // CAP held / pressed: "SAVE", ALT: "LOAD" (waits for the number)
    private int pendingSeed = 0;           // ARM walk of a loaded INT slot: the next SPACE replays it
    private Memory mem;
    private volatile boolean busy = false; // a render is running: show the loader
    private final java.util.Timer ticker = new java.util.Timer();
    private String msg = "PLAY: keys A-L, sharps W E T Y U O P";
    private int lastWheelTime = -1;
    private volatile String status = "";  // top bar centre: clock and battery, e.g. "20:14  87%"
    private Runnable light;                // sg.Light if the build has it: backlight stays on
    private Object battery;                // sg.Battery if the build has it (no signature needed)
    private int ticks;

    private final Worker worker = new Worker();
    private final Application app;

    public SynthScreen() {
        app = Application.getApplication(); // constructed on the event thread
        scope = new int[w];
        try {
            small = Font.getDefault().derive(Font.PLAIN, 11);
        } catch (Throwable t) {
            small = Font.getDefault();
        }
        try {
            bigFont = Font.getDefault().derive(Font.BOLD, 24);
            keyFont = Font.getDefault().derive(Font.BOLD, 11);
            labelFont = Font.getDefault().derive(Font.PLAIN, 11);
        } catch (Throwable t) {
            keyFont = small;
            labelFont = small;
        }
        if (bigFont == null) {
            bigFont = small;
        }
        ROW_H = Math.max(14, Math.max(small.getHeight(), keyFont.getHeight()) + 3);
        HELP_LH = Math.max(11, Math.max(keyFont.getHeight(), labelFont.getHeight()));
        TOP = Math.max(20, small.getHeight() + 8);
        int nameW = keyFont.getAdvance("PRESET");
        for (int k = 0; k < SYNTH_ORDER.length; k++) {
            if (SYNTH_ORDER[k] >= 0) {
                nameW = Math.max(nameW, keyFont.getAdvance(Synth.PARAM_NAMES[SYNTH_ORDER[k]]));
            }
        }
        for (int k = 0; k < SEQ_ORDER.length; k++) {
            nameW = Math.max(nameW, keyFont.getAdvance(Synth.PARAM_NAMES[SEQ_ORDER[k]]));
        }
        barX = 8 + nameW + 10;
        try {
            mem = new Memory();
        } catch (Throwable t) {
            mem = null; // no RecordStore: no memory slots
        }
        try {
            battery = Class.forName("sg.Battery").newInstance(); // left out of the build if it needs a signature
        } catch (Throwable t) {
            battery = null;
        }
        try {
            light = (Runnable) Class.forName("sg.Light").newInstance(); // keeps the screen lit while playing
        } catch (Throwable t) {
            light = null;
        }
        status = readStatus();
        worker.start();
        // repaints the loader while a render runs (the worker thread is busy computing),
        // and the clock / battery every 6 s if they changed
        ticker.schedule(new java.util.TimerTask() {
            public void run() {
                if (light != null && ticks % 10 == 0 && playing()) {
                    light.run(); // every 3 s while it plays: in STOP the phone's own timeout applies
                }
                if (++ticks % 20 == 0) {
                    String st = readStatus();
                    if (!st.equals(status)) {
                        status = st;
                        if (!busy) {
                            app.invokeLater(new Runnable() {
                                public void run() {
                                    invalidate();
                                }
                            });
                        }
                    }
                }
                if (busy || noteWasVisible != noteVisible()) {
                    app.invokeLater(new Runnable() {
                        public void run() {
                            invalidate();
                        }
                    });
                }
            }
        }, 300, 300);
        // animation frames, a sixteenth at 85 BPM (176 ms): only while a sound plays and no render
        // runs, so the 8707's CPU stays free for the next sound
        ticker.schedule(new java.util.TimerTask() {
            public void run() {
                long el = System.currentTimeMillis() - playStart;
                if (!busy && playStart > 0 && loopMs > 0 && (looping || el < loopMs + 400)) {
                    app.invokeLater(new Runnable() {
                        public void run() {
                            invalidate();
                        }
                    });
                }
            }
        }, 176, 15000 / Synth.BPM);
    }

    /** For the play / stop sign: sound on screen right now (or being computed). */
    private boolean soundOn() {
        if (busy || genOn || hold) {
            return true;
        }
        return playStart > 0 && System.currentTimeMillis() - playStart < loopMs;
    }

    /** Sound going on (or being computed): ARM, a loop, or a sound that has not ended yet. */
    private boolean playing() {
        if (busy || genOn || hold) {
            return true;
        }
        return playStart > 0 && System.currentTimeMillis() - playStart < loopMs + 1000;
    }

    /** Length in ms of a WAV (rate and size from its header). */
    private static int wavMs(byte[] w) {
        if (w == null || w.length < 44) {
            return 0;
        }
        int rate = (w[24] & 255) | ((w[25] & 255) << 8) | ((w[26] & 255) << 16);
        int n = (w.length - 44) / 2;
        return rate > 0 ? (int) ((long) n * 1000 / rate) : 0;
    }

    private boolean noteVisible() {
        return noteFresh || System.currentTimeMillis() - noteShownAt < NOTE_MS;
    }

    /** "HH:MM" and, if the build has it, the battery level. */
    private String readStatus() {
        java.util.Calendar c = java.util.Calendar.getInstance();
        int hh = c.get(java.util.Calendar.HOUR_OF_DAY);
        int mm = c.get(java.util.Calendar.MINUTE);
        String t = (hh < 10 ? "0" : "") + hh + ":" + (mm < 10 ? "0" : "") + mm;
        String b = (battery == null) ? "" : battery.toString();
        return b.length() == 0 ? t : t + "   " + b;
    }

    // ------------------------------------------------------------------ drawing

    protected void paint(Graphics g) {
        if (getWidth() > 0 && getHeight() > 0) {
            w = getWidth();
            h = getHeight();
        }
        g.setColor(BG);
        g.fillRect(0, 0, w, h);
        g.setFont(small);

        int logoW = drawLogo(g, 4, 1);
        g.setColor(ACC);
        g.drawText("BERRY", 4 + logoW + 2, 6);
        // the audio output is named only when it is not the normal WAV (DEL switches to MIDI / TONE)
        String out = audio.name();
        String nn = (seqPage ? "SEQ PAGE " : (genOn ? "SEQ ON " : "")) + ("WAV".equals(out) ? "" : out + " ") + "OCT " + octave + " " + Synth.noteName(lastNote)
                + (hold ? " HOLD" : "");
        g.setColor(FG);
        int nx = w - 6 - small.getAdvance(nn);
        g.drawText(nn, nx, 3);
        // play / stop sign before the right-hand text: a lime triangle while it sounds (it beats on
        // every half beat at 85 BPM in ARM and loops), a grey square and STOP when it is quiet
        if (soundOn()) {
            boolean beat = true;
            if ((genOn || hold) && playStart > 0) {
                long el = System.currentTimeMillis() - playStart;
                beat = (el * Synth.BPM * 2 / 60000) % 2 == 0;
            }
            g.setColor(beat ? LIME : SEL);
            for (int k = 0; k < 4; k++) {
                g.fillRect(nx - 10 + k, 5 + k, 1, 8 - 2 * k); // small triangle, column by column
            }
        } else {
            g.setColor(HELP_LABEL);
            int stw = small.getAdvance("STOP");
            g.drawText("STOP", nx - 8 - stw, 3);
            g.fillRect(nx - 8 - stw - 9, 6, 6, 6);
        }
        // clock and battery, small and grey, in the middle (only if it fits between the two)
        String st = status;
        int sw = small.getAdvance(st);
        int sx = (w - sw) / 2;
        if (sx > 4 + LOGO[0].length() + 3 + small.getAdvance("BERRY") + 8 && sx + sw < nx - (soundOn() ? 14 : small.getAdvance("STOP") + 22)) {
            g.setColor(HELP_LABEL);
            g.drawText(st, sx, 3);
        }

        int y = TOP;
        // the list goes round (C / V wrap): the window follows the selection in that circle
        final int nRows = order().length;
        int wrapY = -1;
        // everything is measured from the system font (it can be changed on the phone):
        // help at the bottom, the message line over it, then as many rows as leave room for the waves
        // a big font keeps 3 rows and the waves, and the help shows its first (most used) lines
        // SYNTH: the waveform is the main thing, so at least ~40% of the screen goes to it;
        // SEQ: the chord, the key and the keyboard
        int minInfo = seqPage ? bigFont.getHeight() + 40
                : bigFont.getHeight() + 10 + ROW_H;
        int helpN = Math.max(KEYS_LEFT.length, KEYS_RIGHT.length);
        helpN = Math.max(1, Math.min(helpN, (h - 4 - TOP - 3 * ROW_H - small.getHeight() - 6 - minInfo) / HELP_LH));
        int helpTop = h - helpN * HELP_LH - 4;
        int msgY = helpTop - small.getHeight() - 6;
        final int vis = Math.min(nRows, Math.min(VISIBLE, Math.max(3, (msgY - minInfo - TOP) / ROW_H)));
        if ((sel - topRow + nRows) % nRows >= vis) {
            topRow = lastMove > 0 ? (sel - vis + 1 + nRows) % nRows : sel;
        }
        for (int j = 0; j < vis; j++) {
            int row = (topRow + j) % nRows;
            int i = order()[row];
            boolean on = (row == sel);
            if (row == 0 && j > 0) {
                wrapY = y; // end of the list, start again: violet band drawn after the rows
            }
            if (on) {
                g.setColor(seqPage ? SEQ_SEL : SEL); // dark band: the selected row stands out
                g.fillRect(0, y, w, ROW_H);
                g.setColor(seqPage ? MINT : LIME);
                g.fillRect(0, y, 4, ROW_H);
                g.setFont(keyFont); // name in bold
            }
            // SEQ rows (the generative engine) have their names in soft green, the timbre in grey
            g.setColor(on ? FG : (seqPage ? ACC2 : DIM));
            g.drawText(i == PRESET_ROW ? "PRESET" : Synth.PARAM_NAMES[i], 8, y + 2);
            int bx = barX;
            int bw = Math.max(30, w - bx - small.getAdvance("INT 9 FALLDANCE") - 16);
            int by = y + (ROW_H - 5) / 2;
            g.setColor(TRACK);
            g.fillRect(bx, by, bw, 5);
            g.setColor(on ? (seqPage ? MINT : LIME) : DIM);
            int num = (i == PRESET_ROW) ? preset : p[i];
            int den = (i == PRESET_ROW) ? Math.max(1, presetCount() - 1) : Synth.PARAM_MAX[i];
            if (i == Synth.P_PLAY) {
                num = uiPlay(p);
                den = UI_PLAY.length - 1;
            }
            if (i == Synth.P_ENGINE) { // the bar walks the four sources, not all engines
                den = Synth.ENGINE_CHOICES.length - 1;
                num = 0;
                for (int k = 0; k < Synth.ENGINE_CHOICES.length; k++) {
                    if (Synth.ENGINE_CHOICES[k] == p[i]) {
                        num = k;
                    }
                }
            }
            g.fillRect(bx, by, bw * num / den, 5);
            g.setColor(FG);
            String val = (i == PRESET_ROW) ? presetName(preset)
                    : (i == Synth.P_PLAY ? UI_PLAY[uiPlay(p)] : Synth.valueText(p, i));
            g.drawText(val, bx + bw + 8, y + 2);
            g.setFont(small);
            y += ROW_H;
        }

        if (wrapY >= 0) {
            g.setColor(ACC2);
            g.fillRect(0, wrapY, w, 2);
        }

        int sy = y + 4;
        final int infoY = sy;
        if (seqPage) {
            sy += bigFont.getHeight() + 6; // SEQ: the chord and the key on top, the keyboard under them
        }
        int sh = msgY - 4 - sy;
        int mid = sy + sh / 2;
        // waveform, no frame: thin bars (every other pixel, half the drawing work), the peaks in
        // violet and the body (average level) in lime green, like a sampler display
        int half = sh / 2 - 1;
        int top = 4096; // auto-zoom: quiet pads fill the display too (never more than 8x)
        for (int x = 0; x < scope.length; x++) {
            top = Math.max(top, scope[x] & 0xFFFF);
        }
        for (int x = 0; !seqPage && x < w && x < scope.length; x += 2) {
            int pk = (scope[x] & 0xFFFF) * half / top;
            int av = ((scope[x] >>> 16) << 1) * half / top;
            g.setColor(ACC); // peaks violet
            g.drawLine(x, mid - pk, x, mid + pk);
            g.setColor(WAVE_DIM); // body lime
            g.drawLine(x, mid - av, x, mid + av);
        }
        // the note you played, large, over the waveform (with what it plays: chord, prog, arp...)
        // shown when a key is pressed, gone a few seconds after the sound starts: then only the waves
        noteWasVisible = noteVisible();
        if (seqPage) {
            // SEQ page, a small tutorial: what plays now, the key and the notes of its scale
            g.setFont(bigFont);
            String big = seqNow != null && genOn ? seqNow : Synth.noteName(lastNote);
            g.setColor(FG);
            g.drawText(big, PAD, infoY + 2);
            g.setFont(small);
            int k = genOn ? seqKey : lastNote;
            g.setColor(ACC2);
            // the key and its notes on two small lines beside the chord
            int tx = PAD + bigFont.getAdvance(big) + 14;
            int ty = infoY + 2 + Math.max(0, (bigFont.getHeight() - 2 * small.getHeight()) / 2);
            g.drawText("KEY " + Synth.keyName(k) + " " + Synth.SCALE_NAMES[p[Synth.P_SCALE]], tx, ty, 0, w - tx - 2);
            g.drawText(Synth.scaleText(k, p), tx, ty + small.getHeight(), 0, w - tx - 2);
            if (!genOn) {
                g.setColor(HELP_LABEL); // over the keyboard's place: nothing plays
                g.drawText("stopped: a key starts it again", PAD, infoY + bigFont.getHeight() + 10, 0, w - 2 * PAD);
            }
        } else if (noteWasVisible) {
            g.setFont(bigFont);
            String nt = Synth.noteName(lastNote);
            g.setColor(FG); // plain white, no edge (Andrea's choice)
            g.drawText(nt, PAD, sy + 2);
            g.setFont(small);
            String what = UI_PLAY[uiPlay(p)] + "  " + Synth.SCALE_NAMES[p[Synth.P_SCALE]];
            g.drawText(what, PAD + bigFont.getAdvance(nt) + 8, sy + 4);
        }
        g.setFont(small);
        if (seqPage && genOn) {
            int kh = Math.min(sh, 64);
            drawKeyboard(g, 0, sy + (sh - kh) / 2, w, kh, p);
        }
        if (!seqPage && playStart > 0 && loopMs > 0 && !busy) {
            // playhead: a thin white line that runs over the waveform as the sound plays
            long el = System.currentTimeMillis() - playStart;
            if (looping) {
                el %= loopMs;
            }
            if (el < loopMs) {
                int px = (int) (el * w / loopMs);
                g.setColor(FG);
                g.fillRect(px, mid - half, 1, 2 * half);
            }
        }
        if (busy) {
            // loader: how much of the render is done
            int pc = Synth.progress();
            int bw2 = w - 40;
            g.setColor(BG);
            g.fillRect(14, mid - 12, bw2 + 12, 24);
            g.setColor(TRACK);
            g.fillRect(20, mid - 3, bw2, 6);
            g.setColor(ACC);
            g.fillRect(20, mid - 3, bw2 * pc / 100, 6);
            g.setColor(FG);
            g.drawText("RENDER " + pc + "%", 20, mid - 12 - 1);
        }

        String gn = (seqPage ? SEQ_GROUP_NAMES : SYNTH_GROUP_NAMES)[groupOf(sel)];
        int gw = small.getAdvance(gn);
        if (flash == null && armedTag != null) {
            // CAP / ALT is down: the tag waits, outlined, for the number
            int tw = small.getAdvance(armedTag) + 8;
            int tx = w - PAD - tw;
            g.setColor(LIME);
            g.drawRect(tx, msgY - 1, tw, small.getHeight() + 3);
            g.drawText(armedTag, tx + 4, msgY);
            gw = tw;
        } else if (flash != null) {
            // SAVE / LOAD: a small lime tag where the group name sits; it fills in, then blinks off
            int tw = small.getAdvance(flash) + 8;
            int th = small.getHeight() + 3;
            int tx = w - PAD - tw;
            int f = flashFrame;
            g.setColor(LIME);
            if (f < 3) {
                g.drawRect(tx, msgY - 1, tw, th); // outline first
                g.drawText(flash, tx + 4, msgY);
            } else if (f < FLASH_FRAMES - 2 || (f & 1) == 0) {
                g.fillRect(tx, msgY - 1, tw, th);
                g.setColor(BG);
                g.drawText(flash, tx + 4, msgY);
            }
            gw = tw;
        } else {
            g.setColor(ACC2);
            g.drawText(gn, w - PAD - gw, msgY);
        }
        g.setColor(FG);
        g.drawText(msg, PAD, msgY, 0, w - 3 * PAD - gw); // clipped before the group name

        // bottom help: two columns, keys bold in orange, what they do in white
        drawKeys(g, seqPage ? KEYS_LEFT_SEQ : KEYS_LEFT, helpN, PAD, helpTop, w / 2 - PAD, HELP_KEY);
        drawKeys(g, KEYS_RIGHT, helpN, w / 2 + PAD, helpTop, w / 2 - 2 * PAD, ACC);
        g.setFont(small);
        // END on the last row of the list, wherever it is on screen
        for (int j = 0; j < vis; j++) {
            if ((topRow + j) % nRows == nRows - 1) {
                g.setColor(ACC2);
                g.drawText("END", w - 6 - small.getAdvance("END"), TOP + j * ROW_H + 2);
            }
        }
    }

    // the hand-drawn "shitto" logo, 34 x 19 px: 0 = empty, 3 = ink (1, 2 = softer shades, unused) (drawn with fillRect only,
    // no bitmap resource: works on every OS 4.x)
    private static final String[] LOGO = {
        "0000003330000000000000000000000000",
        "0000033333000000000000000000000000",
        "0000033333000000000000000000000000",
        "0000300330330000330000000000000000",
        "0000300003300033300000000000000000",
        "0000300033003330033003330000000000",
        "0000300333333003330333033330000000",
        "0000303300300033003300333003330000",
        "3003303003003300330033300000003330",
        "3333030030030033000330333333333033",
        "0000000000000330033003000000033300",
        "0000000000003000300030000000033330",
        "0000000000000003000300000000033330",
        "0000000000000000003300000003333330",
        "0000000000000000003330000033333300",
        "0000000000000000003333333333333000",
        "0000000000000000000333333333330000",
        "0000000000000000000333333333000000",
        "0000000000000000000003333300000000"
    };
    // violet at 1/3, 2/3 and full strength over the black background
    private static final int[] LOGO_INK = {0, 0x3B2D55, 0x775BAA, ACC};

    /** Draws the logo at x, y in the accent violet; returns its width. Runs of a shade are one fillRect. */
    private static int drawLogo(Graphics g, int x, int y) {
        for (int r = 0; r < LOGO.length; r++) {
            String row = LOGO[r];
            int c = 0;
            while (c < row.length()) {
                int v = row.charAt(c) - '0';
                int e = c + 1;
                while (e < row.length() && row.charAt(e) - '0' == v) {
                    e++;
                }
                if (v > 0) {
                    g.setColor(LOGO_INK[v]);
                    g.fillRect(x + c, y + r, e - c, 1);
                }
                c = e;
            }
        }
        return LOGO[0].length();
    }

    /**
     * SEQ page: a three-octave keyboard. The notes that play now are lit in mint, the notes of the
     * scale have a small green dot, the key note a violet one: you see the chord inside its scale.
     */
    private void drawKeyboard(Graphics g, int x0, int y0, int w, int kh, int[] q) {
        int[] lit = genOn ? seqNotes : null;
        int key = genOn ? seqKey : lastNote;
        int lo = key;
        if (lit != null) {
            for (int k = 0; k < lit.length; k++) {
                lo = Math.min(lo, lit[k]);
            }
        }
        int start = (lo / 12) * 12; // from the C under the lowest note
        int mask = Synth.scaleMask(key, q);
        int nw = 21; // white keys in 3 octaves
        int ww = w / nw;
        int left = x0 + (w - ww * nw) / 2;
        int dot = Math.max(3, ww / 4);
        // white keys first, then the black ones over them
        for (int pass = 0; pass < 2; pass++) {
            int wi = 0;
            for (int n = start; n < start + 36; n++) {
                int pc = n % 12;
                boolean black = pc == 1 || pc == 3 || pc == 6 || pc == 8 || pc == 10;
                boolean on = false;
                if (lit != null) {
                    for (int k = 0; k < lit.length; k++) {
                        on |= lit[k] == n;
                    }
                }
                if (!black && pass == 0) {
                    int x = left + wi * ww;
                    g.setColor(on ? MINT : KEY_WHITE);
                    g.fillRect(x, y0, ww - 1, kh);
                    markKey(g, x + (ww - 1 - dot) / 2, y0 + kh - dot - 4, dot, pc, key, mask, on);
                } else if (black && pass == 1) {
                    int bw = ww * 3 / 5;
                    int x = left + wi * ww - bw / 2 - 1;
                    int bh = kh * 3 / 5;
                    g.setColor(BG);
                    g.fillRect(x - 1, y0, bw + 2, bh + 1);
                    g.setColor(on ? MINT : KEY_BLACK);
                    g.fillRect(x, y0, bw, bh);
                    markKey(g, x + (bw - dot) / 2, y0 + bh - dot - 3, dot, pc, key, mask, on);
                }
                if (!black) {
                    wi++;
                }
            }
        }
    }

    private void markKey(Graphics g, int x, int y, int d, int pc, int key, int mask, boolean on) {
        if ((mask & (1 << pc)) == 0) {
            return;
        }
        g.setColor(pc == key % 12 ? ACC : (on ? BG : ACC2));
        g.fillRect(x, y, d, d);
    }

    private void drawKeys(Graphics g, String[][] keys, int n, int x, int y, int colW, int keyColor) {
        int kw = 0;
        g.setFont(keyFont);
        for (int k = 0; k < keys.length; k++) {
            kw = Math.max(kw, keyFont.getAdvance(keys[k][0]));
        }
        for (int k = 0; k < keys.length && k < n; k++) {
            int ly = y + k * HELP_LH;
            g.setFont(keyFont);
            g.setColor(keyColor);
            g.drawText(keys[k][0], x, ly);
            g.setFont(labelFont);
            g.setColor(HELP_LABEL);
            g.drawText(keys[k][1], x + kw + 6, ly, 0, Math.max(0, colW - kw - 6)); // clipped to its column
        }
    }

    private int[] order() {
        return seqPage ? SEQ_ORDER : SYNTH_ORDER;
    }

    private int groupOf(int row) {
        int[] gs = seqPage ? SEQ_GROUPS : SYNTH_GROUPS;
        int gIdx = 0;
        for (int k = 0; k < gs.length; k++) {
            if (row >= gs[k]) {
                gIdx = k;
            }
        }
        return gIdx;
    }

    private static void buildScope(byte[] wav, int[] scope) {
        int w = scope.length;
        int n = (wav.length - 44) / 2;
        for (int x = 0; x < w; x++) {
            int i0 = x * n / w;
            int i1 = (x + 1) * n / w;
            int step = (i1 - i0) / 6;
            if (step < 1) {
                step = 1;
            }
            int peak = 0;
            int sum = 0;
            int cnt = 0;
            for (int i = i0; i < i1; i += step) {
                int b = 44 + i * 2;
                int v = (wav[b + 1] << 8) | (wav[b] & 0xFF);
                if (v < 0) {
                    v = -v;
                }
                if (v > peak) {
                    peak = v;
                }
                sum += v;
                cnt++;
            }
            if (peak > 0xFFFF) {
                peak = 0xFFFF;
            }
            int avg = (cnt > 0) ? sum / cnt : 0;
            scope[x] = peak | ((avg >> 1) << 16); // low 16 bits: peak, high: average / 2
        }
    }

    // ------------------------------------------------------------------ audio

    /** Queue the last note with a snapshot of the current parameters. Returns at once. */
    private void trigger() {
        int[] q = new int[Synth.NPARAMS];
        System.arraycopy(p, 0, q, 0, Synth.NPARAMS);
        Synth.useTempo(q);
        if (genOn) {
            steerRoot = lastNote;
            steerNote = -1;
        }
        worker.request(genOn ? Worker.GEN : Worker.PLAY, lastNote, q, hold);
        noteFresh = true;
        msg = genOn ? "SEQ start..." : "render...";
        invalidate();
    }

    /** Stop the sound and drop any render that is queued or running. */
    private void stopSound() {
        worker.cancel();
        audio.stop();
        playStart = 0; // the playhead and the beat dot stop with the sound
    }

    /** Called from the worker thread: hand results to the UI thread. */
    private void publish(final byte[] newWav, final int[] newScope, final String newMsg) {
        app.invokeLater(new Runnable() {
            public void run() {
                if (newWav != null) {
                    System.arraycopy(newScope, 0, scope, 0, scope.length);
                    playStart = System.currentTimeMillis();
                    loopMs = wavMs(newWav);
                    looping = hold || genOn;
                }
                if (noteFresh) { // the sound has started (or MIDI / TONE played it): count from now
                    noteFresh = false;
                    noteShownAt = System.currentTimeMillis();
                }
                msg = newMsg;
                invalidate();
            }
        });
    }

    /**
     * Background renderer. Holds only the latest request: notes pressed while a render
     * is running replace each other, so the queue never grows and the newest note wins.
     */
    private final class Worker extends Thread {
        static final int PLAY = 1;
        static final int PROBE = 2;
        static final int GEN = 3;

        private int kind;
        private int note;
        private int[] params;
        private boolean loop;
        private int gen;
        private boolean quit;

        synchronized void request(int k, int n, int[] q, boolean l) {
            if (prefetching) {
                Synth.abort = true; // the key wins over a background render
            }
            kind = k;
            note = n;
            params = q;
            loop = l;
            gen++;
            notify();
        }

        synchronized void cancel() {
            if (prefetching) {
                Synth.abort = true;
            }
            pfQueue = null;
            kind = 0;
            gen++;
        }

        synchronized void shutdown() {
            Synth.abort = true;
            quit = true;
            gen++;
            notify();
        }

        /** True if no newer request or cancel arrived since generation g. */
        private synchronized boolean current(int g) {
            return g == gen && !quit;
        }

        public void run() {
            while (true) {
                int k;
                int n;
                int[] q;
                boolean l;
                int g;
                synchronized (this) {
                    while (kind == 0 && !quit && !prefetchPending()) {
                        try {
                            wait();
                        } catch (InterruptedException e) {
                            // keep waiting
                        }
                    }
                    if (quit) {
                        return;
                    }
                    if (kind == 0) {
                        prefetching = true; // idle: render a neighbouring note in the background
                    }
                    k = kind;
                    n = note;
                    q = params;
                    l = loop;
                    g = gen;
                    kind = 0;
                }
                if (k == 0) {
                    prefetchOne();
                } else if (k == PROBE) {
                    String r = probe();
                    if (current(g)) {
                        publish(null, null, r);
                    }
                } else if (k == GEN) {
                    gen(n, g);
                } else {
                    play(n, q, l, g);
                }
            }
        }

        // rendered sounds for the current settings, by note: a key whose sound is here plays at once.
        // Filled by every play and, while the worker is idle, by prefetching the neighbouring keys.
        private final java.util.Hashtable wavs = new java.util.Hashtable();
        private int cacheBytes;
        private boolean cacheLoop;
        private int[] cacheParams;
        private int[] pfQueue;      // notes to prefetch, nearest first
        private int pfIndex;
        private int[] pfParams;
        private boolean pfLoop;
        private boolean prefetching;
        private static final int CACHE_MAX = 1536 * 1024; // keep the heap safe on the 8707
        private static final int FREE_MIN = 1024 * 1024;

        /** Drops the cache if the settings changed; true if wavs now belong to (q, l). */
        private void cacheFor(int[] q, boolean l) {
            if (cacheParams == null || l != cacheLoop || !same(q, cacheParams)) {
                wavs.clear();
                cacheBytes = 0;
                cacheParams = q;
                cacheLoop = l;
            }
        }

        private void store(int n, byte[] w) {
            // keep at least FREE_MIN of heap for the next render, whatever the phone has
            if (cacheBytes + w.length <= CACHE_MAX && Runtime.getRuntime().freeMemory() > FREE_MIN + w.length) {
                wavs.put(new Integer(n), w);
                cacheBytes += w.length;
            }
        }

        private boolean prefetchPending() {
            return pfQueue != null && pfIndex < pfQueue.length && cacheBytes < CACHE_MAX;
        }

        /** After a key: queue the 12 notes around it (nearest first) for the background. */
        private void queuePrefetch(int n, int[] q, boolean l) {
            if (isProg(q) || !audio.needsWav()) {
                pfQueue = null; // every DICE key is a new roll: nothing to guess
                return;
            }
            int[] order = new int[12];
            int c = 0;
            for (int d = 1; c < 12 && d <= 12; d++) {
                if (n + d <= Synth.MAX_NOTE) {
                    order[c++] = n + d;
                }
                if (c < 12 && n - d >= Synth.MIN_NOTE) {
                    order[c++] = n - d;
                }
            }
            synchronized (this) {
                pfQueue = order;
                pfIndex = 0;
                pfParams = q;
                pfLoop = l;
            }
        }

        private void prefetchOne() {
            int n;
            int[] q;
            boolean l;
            synchronized (this) {
                if (!prefetchPending()) {
                    prefetching = false;
                    return;
                }
                n = pfQueue[pfIndex++];
                q = pfParams;
                l = pfLoop;
            }
            try {
                if (cacheParams != null && l == cacheLoop && same(q, cacheParams) && wavs.get(new Integer(n)) == null
                        && Runtime.getRuntime().freeMemory() > FREE_MIN) {
                    Synth.abort = false;
                    Synth.setRate(l ? Synth.RATE_HQ : Synth.RATE_FAST);
                    store(n, Synth.play(n, q, l));
                }
            } catch (IllegalStateException e) {
                synchronized (this) {
                    pfIndex--; // interrupted by a key: try this note again later
                }
            } catch (Throwable t) {
                synchronized (this) {
                    pfQueue = null; // out of memory or similar: stop guessing
                }
            } finally {
                synchronized (this) {
                    prefetching = false;
                    Synth.abort = false;
                }
            }
        }
        // measured render speed: ms per 1000 work samples (8707: about 63)
        private int msPerK = 65;

        private boolean same(int[] a, int[] b) {
            for (int i = 0; i < a.length; i++) {
                if (a[i] != b[i]) {
                    return false;
                }
            }
            return true;
        }

        /** Sleeps until time t (ms), in short slices; false if a stop or a new note came. */
        private boolean waitUntil(long t, int g) {
            while (current(g)) {
                long d = t - System.currentTimeMillis();
                if (d <= 0) {
                    return true;
                }
                try {
                    Thread.sleep(d < 50 ? d : 50);
                } catch (InterruptedException e) {
                    // keep waiting
                }
            }
            return false;
        }

        /**
         * GEN loop: plays a step as a seamless loop, rolls the dice for the next one and renders it
         * while the current one keeps sounding; switches on the half-beat grid once the next one is
         * ready, so it runs like a live drone without gaps. Runs until Q, GEN off or a new key.
         * Reads the live parameters at every step, so the sound can be changed while it runs.
         */
        private void gen(int n, int g) {
            Gen walk = new Gen(Synth.freq100(n), genSeed);
            // before the first render: the expected cost of a chord step at the measured speed,
            // so the opening root note lasts until the first chord is ready
            int[] est = new int[Synth.NPARAMS];
            System.arraycopy(p, 0, est, 0, Synth.NPARAMS);
            est[Synth.P_PLAY] = Synth.PLAY_CHORD;
            Synth.setRate(Synth.RATE_FAST);
            long lastRenderMs = (long) Synth.armWork(est) * msPerK / 1000;
            int f = walk.current();
            long endAt = 0;
            int count = 0;
            int lastDeg = 0; // starts on the root (I)
            try {
                while (current(g)) {
                    int[] q = new int[Synth.NPARAMS];
                    System.arraycopy(p, 0, q, 0, Synth.NPARAMS);
                    Synth.useTempo(q); // the BPM row is read live, step by step
                    boolean steered = false;
                    int st = steerNote;
                    if (st >= 0) {
                        steerNote = -1;
                        walk.steer(Synth.freq100(st), q); // your note: the next step goes there
                        f = walk.current();
                        steered = true;
                        if (count == 0) {
                            count = 1; // past the opening root drone: straight to the chords
                        }
                    }
                    int renderF = f;
                    int mode = q[Synth.P_PLAY];
                    String chordTxt = null;
                    if (count == 0) {
                        // starts at once: the root alone, a short drone (~1 s to render), then the chords
                        if (mode != Synth.PLAY_ARP && mode != Synth.PLAY_ARP_RND) {
                            q[Synth.P_PLAY] = Synth.PLAY_NOTE;
                            q[Synth.P_LENGTH] = Math.min(q[Synth.P_LENGTH], 15);
                        }
                    } else {
                        walk.moveFilter(p, q); // only if MOVE is on (SEQ page): the filter breathes
                        if (mode == Synth.PLAY_CHORD || mode == Synth.PLAY_PROG) {
                            // chord by chord: the walk IS the progression (diatonic, in the walk's key).
                            // PROG gives each chord a colour (sus, add9, 6...), CHORD keeps it plain.
                            int d = walk.degree(q);
                            // never the same chord twice (up a fourth, the strongest move) and never a
                            // diminished one (a third up instead); a few tries at most
                            int size = Synth.scaleSize(q);
                            d %= size;
                            for (int t = 0; t < size && ((d == lastDeg && !steered) || Synth.diminished(q, d)); t++) {
                                d = (d + (d == lastDeg ? 3 : 2)) % size;
                            }
                            lastDeg = d;
                            q[Synth.P_DEG] = 7 + d;
                            q[Synth.P_PLAY] = Synth.PLAY_CHORD;
                            // a colour now and then (sus, add9, 6...): the sequencer's progression
                            q[Synth.P_SHAPE] = Synth.shapeOf(q[Synth.P_VOICE], walk.roll(1000));
                            // 5 voices: now and then an inversion, another chord tone in the bass
                            // (3 and 4 voices already move by the nearest tones, close voice leading)
                            int inv = 0;
                            if (q[Synth.P_VOICE] == 2) {
                                int r = walk.roll(10);
                                inv = r < 5 ? 0 : (r < 8 ? 1 : 2);
                            }
                            q[Synth.P_PROG] = inv;
                            // a seamless loop of about 2 s of work on the 8707 whatever the voices (at the
                            // fast 8 kHz rate that is about 4 voice-seconds), ready well before the step ends
                            renderF = walk.key();
                            chordTxt = Synth.chordName(q, d, q[Synth.P_SHAPE]) + (inv > 0 ? " inv" + inv : "");
                        }
                    }
                    // how long this step holds, in half beats on the 85 BPM grid: the first (the root
                    // alone) one bar's half, then 8-14 (1, sqrt2, sqrt3, phi), and never shorter than
                    // the last render took, so the next step is ready before this one ends
                    int half = 30000 / Synth.BPM;
                    int halves = count == 0 ? 4 : walk.holdHalves();
                    halves = Math.max(halves, (int) ((lastRenderMs + half - 1) / half) + 1);
                    byte[] out = null;
                    if (audio.needsWav()) {
                        busy = endAt == 0; // loader only for the first note: later ones render while the previous plays
                        long r0 = System.currentTimeMillis();
                        try {
                            // the whole step in one clip: a bar-long seamless loop repeated to the step's
                            // length, soft 10 ms edges (no click); it loops by itself if the next is late
                            Synth.setRate(Synth.RATE_FAST); // ARM: quick answer first
                            out = Synth.playArm(renderF, q, halves);
                        } finally {
                            busy = false;
                        }
                        lastRenderMs = System.currentTimeMillis() - r0;
                    }
                    int[] sc = null;
                    if (out != null) {
                        sc = new int[scope.length];
                        buildScope(out, sc);
                    }
                    if (out != null) {
                        synchronized (audio) {
                            if (current(g)) {
                                audio.prepare(out, true); // ready now, started exactly on the beat
                            }
                        }
                    }
                    // wait for the change on the beat; a note you play meanwhile is taken at once
                    // (the clip playing now keeps going while the steered step renders)
                    boolean steerNow = false;
                    while (current(g) && System.currentTimeMillis() < endAt) {
                        if (steerNote >= 0) {
                            steerNow = true;
                            break;
                        }
                        long d = endAt - System.currentTimeMillis();
                        try {
                            Thread.sleep(d < 20 ? Math.max(1, d) : 20);
                        } catch (InterruptedException e) {
                            // keep waiting
                        }
                    }
                    if (!current(g)) {
                        return;
                    }
                    if (steerNow) {
                        endAt = 0; // play the steered step as soon as it is ready
                        continue;
                    }
                    int note = Synth.noteOf(f);
                    String err;
                    synchronized (audio) {
                        if (!current(g)) {
                            return;
                        }
                        audio.play(Synth.noteOf(renderF), q, true, out);
                        err = audio.error();
                    }
                    // keep counting from the previous change while on time, so the changes stay on one
                    // 85 BPM grid (the time a player takes to start is not added up step after step)
                    long now = System.currentTimeMillis();
                    long start = (endAt != 0 && now - endAt < half) ? endAt : now;
                    endAt = start + halves * half;
                    count++;
                    String deg = chordTxt != null ? chordTxt : (count > 1 ? Synth.roman(walk.degree(q)) : "I");
                    seqNow = Synth.noteName(note) + "  " + deg;
                    int[] semis = Synth.playSemis(q);
                    int[] lit = new int[semis.length];
                    for (int k = 0; k < semis.length; k++) {
                        lit[k] = Synth.noteOf(renderF) + semis[k];
                    }
                    seqNotes = lit;
                    seqKey = Synth.noteOf(walk.key());
                    publish(out, sc, err != null ? "SEQ ERR " + err
                            : "SEQ " + count + " " + Synth.noteName(note) + " " + deg);
                    f = walk.next(q);
                }
            } catch (Throwable t) {
                publish(null, null, "SEQ ERR " + t);
            }
        }

        private void play(int n, int[] q, boolean l, int g) {
            try {
                // the WAV is rendered only for the MMAPI output; MIDI/TONE play notes directly
                boolean needWav = audio.needsWav();
                byte[] out = null;
                int renderMs = -1;
                if (needWav) {
                    cacheFor(q, l);
                    out = (byte[]) wavs.get(new Integer(n)); // already rendered (played or prefetched)
                }
                if (out != null) {
                    // play at once
                } else if (needWav) {
                    int work = Synth.workSamples(q, l);
                    if (work > 40000) {
                        // long renders (progressions, 7th chords): say how long to wait
                        publish(null, null, "render ~" + ((work / 1000) * msPerK / 1000 + 1) + "s...");
                    }
                    long t0 = System.currentTimeMillis();
                    busy = true;
                    try {
                        Synth.abort = false;
                        // fast 8 kHz to play with; the ALT+L loop (for sampling) in full 16 kHz
                        Synth.setRate(l ? Synth.RATE_HQ : Synth.RATE_FAST);
                        out = Synth.play(n, q, l);
                    } finally {
                        busy = false;
                    }
                    renderMs = (int) (System.currentTimeMillis() - t0);
                    msPerK = Math.max(1, renderMs * 1000 / Math.max(work, 1));
                    store(n, out);
                }
                if (!current(g)) {
                    return; // a newer note or a stop arrived while rendering
                }
                int[] sc = null;
                if (out != null) {
                    sc = new int[scope.length];
                    buildScope(out, sc);
                }
                long t1 = System.currentTimeMillis();
                String err;
                String name;
                synchronized (audio) {
                    if (!current(g)) {
                        return;
                    }
                    audio.play(n, q, l, out);
                    err = audio.error();
                    name = audio.name();
                }
                int startMs = (int) (System.currentTimeMillis() - t1);
                String m;
                if (out == null) {
                    m = name + " start " + startMs + "ms";
                } else if (renderMs < 0) {
                    m = name + " ready (no wait) start " + startMs + "ms";
                } else {
                    m = name + " render " + renderMs + "ms start " + startMs + "ms " + (out.length / 1024) + "KB";
                }
                if (err != null) {
                    m = name + " ERR " + err;
                } else if (isProg(q)) {
                    m = Synth.progText(q) + "  " + m;
                }
                publish(out, sc, m);
                if (needWav) {
                    queuePrefetch(n, q, l);
                }
            } catch (Throwable t) {
                publish(null, null, "ERR " + t);
            }
        }
    }

    // ------------------------------------------------------------------ input

    // the keys that carry 1..9 with ALT on the 8700 QWERTY (CAP + the same key saves)
    private static final String NUM_KEYS = "WERSDFZXC";

    private static final int FLASH_FRAMES = 16; // x 45 ms, about 0.7 s

    /** Starts the short SAVE / LOAD animation (its own timer, so it runs even while a render is busy). */
    private void startFlash(String text) {
        if (flashTask != null) {
            flashTask.cancel();
        }
        flash = text;
        flashFrame = 0;
        flashTask = new java.util.TimerTask() {
            public void run() {
                if (++flashFrame >= FLASH_FRAMES) {
                    flash = null;
                    cancel();
                }
                app.invokeLater(new Runnable() {
                    public void run() {
                        invalidate();
                    }
                });
            }
        };
        ticker.schedule(flashTask, 45, 45);
    }

    /**
     * CAP + key of n: SAVE the current sound into INT n (always, over what was there).
     * ALT + n: LOAD INT n and play it.
     */
    private void memory(int s, boolean load) {
        if (mem == null) {
            msg = "MEMORY not available";
            return;
        }
        if (load && !mem.full(s)) {
            msg = "INT " + (s + 1) + " is empty: CAP+" + NUM_KEYS.charAt(s) + " saves there";
            return;
        }
        if (!load) {
            mem.put(s, p, lastNote, genOn ? genSeed : 0);
            preset = Synth.PRESET_MAX + 1 + mySlotsBefore(s);
            msg = "SAVED INT " + (s + 1) + (genOn ? " (with SEQ)" : "") + "  ALT+" + (s + 1) + " loads it";
            startFlash("SAVE");
            return;
        }
        boolean wasOn = genOn;
        setPreset(Synth.PRESET_MAX + 1 + mySlotsBefore(s)); // LOAD
        if (wasOn || pendingSeed != 0) {
            genOn = true; // saved with ARM: walks again from the saved note
            genSeed = pendingSeed != 0 ? pendingSeed : genSeed;
            pendingSeed = 0;
        }
        trigger();
        msg = "LOADED INT " + (s + 1) + (genOn ? " SEQ" : "") + "  keys play it";
        startFlash("LOAD");
    }

    /** Presets, then the INT slots that hold a sound. */
    private int presetCount() {
        return Synth.PRESET_MAX + 1 + mySlotsBefore(Memory.SLOTS);
    }

    /** How many full INT slots come before slot s. */
    private int mySlotsBefore(int s) {
        int c = 0;
        for (int k = 0; k < s && mem != null; k++) {
            if (mem.full(k)) {
                c++;
            }
        }
        return c;
    }

    /** The INT slot of list entry idx, or -1 for a built-in preset. */
    private int slotOf(int idx) {
        int c = idx - Synth.PRESET_MAX - 1;
        for (int k = 0; k < Memory.SLOTS && mem != null && c >= 0; k++) {
            if (mem.full(k)) {
                if (c == 0) {
                    return k;
                }
                c--;
            }
        }
        return -1;
    }

    private String presetName(int idx) {
        int s = slotOf(idx);
        if (s < 0) {
            return Synth.PRESET_NAMES[Math.min(idx, Synth.PRESET_MAX)];
        }
        int[] q = mem.peek(s);
        // INT n plus the built-in sound it is closest to, so the slot says what it is
        return "INT " + (s + 1) + (q == null ? "" : " " + Synth.PRESET_NAMES[Synth.nearestPreset(q)]);
    }

    // PLAY as one simple row: a melody of single notes, chords, or arpeggios. (PROG is gone:
    // in SEQ the chords are always a rolled progression; an old INT slot with PROG shows CHORD)
    private static final String[] UI_PLAY = {"NOTE", "CHORD", "ARP"};

    private static int uiPlay(int[] q) {
        int m = q[Synth.P_PLAY];
        if (m == Synth.PLAY_NOTE) {
            return 0;
        }
        if (m == Synth.PLAY_CHORD || m == Synth.PLAY_PROG) {
            return 1;
        }
        return 2;
    }

    private void setUiPlay(int v) {
        int n = UI_PLAY.length;
        v = ((v % n) + n) % n; // B / N go round: after ARP comes NOTE again
        if (v == 0) {
            p[Synth.P_PLAY] = Synth.PLAY_NOTE;
        } else if (v == 1) {
            p[Synth.P_PLAY] = Synth.PLAY_CHORD;
        } else if (p[Synth.P_PLAY] < Synth.PLAY_ARP) {
            p[Synth.P_PLAY] = Synth.PLAY_ARP;
        }
        diceLock = false;
    }

    private static boolean isProg(int[] q) {
        return q[Synth.P_PLAY] == Synth.PLAY_PROG;
    }

    private void change(int delta) {
        int i = order()[sel];
        if (i == PRESET_ROW) {
            setPreset(preset + (delta > 0 ? 1 : -1));
            return;
        }
        if (i == Synth.P_PLAY) {
            setUiPlay(uiPlay(p) + (delta > 0 ? 1 : -1));
            return;
        }
        if (i == Synth.P_ENGINE) {
            // only the simple sources: SINE TRI SQUARE SUPER
            int[] ch = Synth.ENGINE_CHOICES;
            int at = 0;
            for (int k = 0; k < ch.length; k++) {
                if (ch[k] == p[i]) {
                    at = k;
                }
            }
            at = (at + (delta > 0 ? 1 : -1) + ch.length) % ch.length; // goes round
            p[i] = ch[at];
            return;
        }
        int max = Synth.PARAM_MAX[i];
        if (i == Synth.P_SCALE || i == Synth.P_VOICE || i == Synth.P_CRUSH || i == Synth.P_CHORUS || i == Synth.P_MOVE) {
            // lists go round: after the last value comes the first again
            p[i] = (p[i] + (delta > 0 ? 1 : -1) + max + 1) % (max + 1);
            return;
        }
        int v = p[i] + delta;
        if (v < 0) {
            v = 0;
        }
        if (v > max) {
            v = max;
        }
        p[i] = v;
        if (i == Synth.P_TIMBRE) {
            p[Synth.P_COLOR] = v; // one TONE knob: also the SUPER detune
        }
        if (i == Synth.P_LFO_DEPTH && v > 0 && p[Synth.P_LFO_DEST] == 0) {
            p[Synth.P_LFO_DEST] = 2; // the sweep moves the filter
        }
        if (i == Synth.P_LFO_DEPTH && v > 0 && p[Synth.P_LFO_RATE] == 0) {
            p[Synth.P_LFO_RATE] = 20; // one row only: a slow wobble (about 0.5 Hz) if the preset has none
        }
    }

    /** Loads entry n of the list (built-in presets, then INT slots); the list goes round. */
    private void setPreset(int n) {
        int count = presetCount();
        preset = ((n % count) + count) % count;
        diceLock = false;
        pendingSeed = 0;
        int s = slotOf(preset);
        if (s < 0) {
            Synth.loadSound(p, preset); // only the timbre: PLAY, SCALE, VOICES stay yours
            msg = Synth.PRESET_NAMES[preset] + "  (sound only)";
            return;
        }
        lastNote = mem.get(s, p);
        octave = Math.max(2, Math.min(7, lastNote / 12 - 1));
        diceLock = p[Synth.P_PLAY] == Synth.PLAY_PROG; // the saved chords stay: keys transpose them
        pendingSeed = mem.genSeed(s);
        msg = "INT " + (s + 1) + ": play a key, R = " + Synth.noteName(lastNote)
                + (pendingSeed != 0 ? ", SPACE plays its SEQ" : "");
    }

    private String hint() {
        int i = order()[sel];
        return (i == PRESET_ROW) ? "PRESET: sound only (B / N); INT 1-9 at the end" : HINT[i];
    }

    private static boolean PARAM_FINE(int i) {
        return i == PRESET_ROW || i == Synth.P_BITS || i == Synth.P_ENGINE || i == Synth.P_LFO_DEST || i == Synth.P_PLAY || i == Synth.P_SCALE
                || i == Synth.P_VOICE || i == Synth.P_TUNE || i == Synth.P_CRUSH || i == Synth.P_CHORUS || i == Synth.P_MOVE;
    }

    /** On-device probe: free RAM, audio outputs, and render time of every engine (note C4). */
    private String probe() {
        try {
            String outs = audio.info();
            int[] q = new int[Synth.NPARAMS];
            int worst = 0;
            int worstE = 0;
            long t0 = System.currentTimeMillis();
            for (int e = 0; e < Synth.ENGINES; e++) {
                Synth.loadPreset(q, 0);
                q[Synth.P_ENGINE] = e;
                long a = System.currentTimeMillis();
                Synth.render(60, q);
                int d = (int) (System.currentTimeMillis() - a);
                if (d > worst) {
                    worst = d;
                    worstE = e;
                }
            }
            int tot = (int) (System.currentTimeMillis() - t0);
            return "ram " + (Runtime.getRuntime().freeMemory() / 1024) + "K " + outs
                    + " all " + tot + "ms max " + Synth.ENGINE_NAMES[worstE] + " " + worst;
        } catch (Throwable t) {
            return "PROBE ERR " + t;
        }
    }

    private static int noteOffset(char c) {
        int i = WHITE.indexOf(c);
        if (i >= 0) {
            return WHITE_OFF[i];
        }
        i = BLACK.indexOf(c);
        if (i >= 0) {
            return BLACK_OFF[i];
        }
        return -1;
    }

    // KeypadListener status bits (low 16 bits of a keycode): written out, no extra class at run time
    private static final int ST_ALT = 0x0001;
    private static final int ST_SHIFT = 0x0002;

    /** CAP or ALT pressed (or let go): light the SAVE / LOAD tag before the number comes. */
    protected boolean keyStatus(int keycode, int time) {
        int st = keycode & 0xFFFF;
        String t = ((st & ST_ALT) != 0) ? "LOAD" : (((st & ST_SHIFT) != 0) ? "SAVE" : null);
        if (t == null ? armedTag != null : !t.equals(armedTag)) {
            armedTag = t;
            invalidate();
        }
        return false;
    }

    protected boolean keyChar(char key, int st, int time) {
        armedTag = null;
        if (key >= '1' && key <= '9') { // ALT + W E R S D F Z X C: LOAD
            memory(key - '1', true);
            invalidate();
            return true;
        }
        int cap = NUM_KEYS.indexOf(key); // CAP + the same key (upper case): SAVE
        if (cap >= 0) {
            memory(cap, false);
            invalidate();
            return true;
        }
        char c = Character.toLowerCase(key);
        int off = noteOffset(c);
        if (off >= 0) {
            lastNote = 12 * (octave + 1) + off;
            if (!diceLock && p[Synth.P_PLAY] == Synth.PLAY_PROG) {
                p[Synth.P_SEED] = (rnd.nextInt() >>> 1) % 10000; // every key = new chords; R replays them
            }
            if (lastNote > Synth.MAX_NOTE) {
                lastNote = Synth.MAX_NOTE;
            }
            if (genOn) {
                // SEQ is playing: the root stays, the note you play becomes the next chord (or note)
                // of the sequence, then it goes on by itself from there. Q, then a key = new root.
                steerNote = 12 * (octave + 1) + off;
                lastNote = steerRoot;
                msg = "SEQ: next on " + Synth.keyName(steerNote) + ", root stays " + Synth.keyName(steerRoot);
                invalidate();
                return true;
            }
            if (seqPage) {
                genOn = true; // on the SEQ page a key (re)starts the sequencer from that root
                hold = false;
                genSeed = 1 + ((rnd.nextInt() >>> 1) % 999999);
            }
            trigger();
            return true;
        }
        int step = (PARAM_FINE(order()[sel])) ? 1 : 5;
        switch (c) {
            case 'z':
                if (octave > 2) {
                    octave--;
                }
                break;
            case 'x':
                if (octave < 7) {
                    octave++;
                }
                break;
            case 'c':
                sel = (sel + order().length - 1) % order().length;
                lastMove = -1;
                msg = hint();
                break;
            case 'v':
                sel = (sel + 1) % order().length;
                lastMove = 1;
                msg = hint();
                break;
            case 'b':
                change(-step);
                break;
            case 'n':
                change(step);
                break;
            case 'r': // R = repeat: plays the last note again (top row, far from B / N)
                trigger();
                return true;
            case '-': // ALT+I: volume down
            case '+': // ALT+O: volume up
                volume = Math.max(0, Math.min(100, volume + (key == '+' ? 10 : -10)));
                audio.volume(volume);
                msg = "VOLUME " + volume + "%";
                break;
            case 'i':
                diceLock = false;
                preset = Synth.INIT_PRESET;
                System.arraycopy(Synth.defaults(), 0, p, 0, Synth.NPARAMS);
                msg = "INIT";
                break;
            case 'm': // next to B / N: does nothing, so a slip changes nothing
                return true;
            case '@': // ALT+P (P alone is a note)
                worker.request(Worker.PROBE, 0, null, false);
                msg = "probe...";
                break;
            case (char) 8: // DEL: next audio output (WAV / MIDI / TONE)
                stopSound();
                hold = false;
                genOn = false; // the sequence stops too (it would show SEQ ON with no sound)
                msg = "OUT " + audio.next();
                break;
            case ' ': // SPACE: SYNTH page <-> SEQ page; entering SEQ starts the sequencer
                seqPage = !seqPage;
                int keep = sel;
                sel = Math.min(otherSel, order().length - 1);
                otherSel = keep;
                topRow = 0;
                lastMove = 1;
                if (seqPage && !genOn) {
                    genOn = true;
                    // a new walk, or the one saved in the INT slot just loaded
                    genSeed = pendingSeed != 0 ? pendingSeed : 1 + ((rnd.nextInt() >>> 1) % 999999);
                    pendingSeed = 0;
                    hold = false;
                    trigger();
                    msg = "SEQ: plays by itself; keys = next chord, root stays";
                    return true;
                }
                msg = seqPage ? "SEQ: keys = next chord, Q then a key = new root" : (genOn ? "SYNTH: change the sound, SEQ keeps going" : "SYNTH");
                break;
            case 'q':
                stopSound();
                hold = false;
                genOn = false;
                    diceLock = false;
                msg = "STOP";
                break;
            case '/': // ALT+G: gone (one generative function: SPACE); does nothing
                return true;
            case '"': // ALT+L: loop the same sound (for sampling)
                if (genOn) {
                    msg = "SEQ is on: Q stops it first";
                    break;
                }
                hold = !hold;
                if (hold) {
                    trigger();
                } else {
                    stopSound();
                }
                break;
            case '\n': // ENTER, far from B / N: next preset (then your INT slots)
                setPreset(preset + 1);
                break;
            case (char) 27:
                onClose();
                return true;
            default:
                return super.keyChar(key, st, time);
        }
        invalidate();
        return true;
    }

    /**
     * Wheel roll = fine value change. BBOS 4.1 (8700 series) only delivers trackwheelRoll /
     * trackwheelClick; navigationMovement / navigationClick exist from API 4.2.0. Both pairs are
     * handled; declared public so they compile whether the JDE declares them public or protected.
     */
    public boolean trackwheelRoll(int amount, int st, int time) {
        wheel(-amount, time);
        return true;
    }

    public boolean trackwheelClick(int st, int time) {
        wheelClick(time);
        return true;
    }

    protected boolean navigationMovement(int dx, int dy, int st, int time) {
        wheel(-dy, time);
        return true;
    }

    protected boolean navigationClick(int st, int time) {
        wheelClick(time);
        return true;
    }

    /** Some OS versions may deliver the same event through both APIs: skip the duplicate. */
    private boolean duplicate(int time) {
        if (time != 0 && time == lastWheelTime) {
            return true;
        }
        lastWheelTime = time;
        return false;
    }

    private void wheel(int delta, int time) {
        if (delta == 0 || duplicate(time)) {
            return;
        }
        change(delta > 0 ? 1 : -1);
        invalidate();
    }

    /** Wheel click: SPACE in three steps (5% air, 50% ambient, 95% extreme), then play again. */
    private void wheelClick(int time) {
        if (!duplicate(time)) {
            int sp = p[Synth.P_SPACE];
            sp = (sp < 25) ? 50 : (sp < 75 ? 95 : 5); // 5% air -> 50% ambient -> 95% extreme -> 5%
            p[Synth.P_SPACE] = sp;
            if (!genOn) {
                trigger(); // SEQ playing: it takes the new SPACE at its next step, no restart
            }
            msg = "SPACE " + sp + "%" + (sp == 5 ? " air" : (sp == 50 ? " ambient" : " extreme"));
        }
    }

    public boolean onClose() {
        ticker.cancel();
        worker.shutdown();
        audio.stop();
        System.exit(0);
        return true;
    }
}
