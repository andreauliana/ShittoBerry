package sg;

import java.util.Random;
import javax.microedition.media.Manager;
import net.rim.device.api.system.Display;
import net.rim.device.api.ui.Font;
import net.rim.device.api.ui.Graphics;
import net.rim.device.api.ui.container.FullScreen;

/**
 * ShittoBerry main screen: parameter list + waveform scope, driven by the QWERTY keyboard.
 * The trackwheel is optional (only fine value change + replay), because the wheel may skip.
 */
public final class SynthScreen extends FullScreen {

    private static final int BG = 0x0D0F12;
    private static final int PANEL = 0x1B2027;
    private static final int TRACK = 0x2A313A;
    private static final int FG = 0xE8EAED;
    private static final int DIM = 0x6B7480;
    private static final int ACC = 0xFF5A36;
    private static final int ACC2 = 0x36D1A8;

    // Ableton-style piano: white keys on A..L, black keys on W E T Y U O P
    private static final String WHITE = "asdfghjkl";
    private static final int[] WHITE_OFF = {0, 2, 4, 5, 7, 9, 11, 12, 14};
    private static final String BLACK = "wetyuop";
    private static final int[] BLACK_OFF = {1, 3, 6, 8, 10, 13, 15};

    private static final int ROW_H = 15;
    private static final int TOP = 20;

    private final int[] p = Synth.defaults();
    private final AudioOut audio = new AudioOut();
    private final Random rnd = new Random();
    private final int w;
    private final int h;
    private final int[] scope;
    private Font small;

    private static final int VISIBLE = 8;

    private int sel = 0;
    private int topRow = 0;
    private int preset = 0;
    private int octave = 4;
    private int lastNote = 60;
    private boolean hold = false;
    private byte[] wav = null;
    private String msg = "PLAY: A-L / W E T Y U O P";

    public SynthScreen() {
        w = Display.getWidth();
        h = Display.getHeight();
        scope = new int[w];
        try {
            small = Font.getDefault().derive(Font.PLAIN, 11);
        } catch (Throwable t) {
            small = Font.getDefault();
        }
    }

    // ------------------------------------------------------------------ drawing

    protected void paint(Graphics g) {
        g.setColor(BG);
        g.fillRect(0, 0, w, h);
        g.setFont(small);

        g.setColor(ACC);
        g.drawText("SHITTOBERRY", 6, 3);
        g.setColor(DIM);
        g.drawText(Synth.PRESET_NAMES[preset], 84, 3);
        String nn = Synth.noteName(lastNote) + (hold ? " HOLD" : "");
        g.setColor(FG);
        g.drawText(nn, w - 6 - small.getAdvance(nn), 3);

        int y = TOP;
        if (sel < topRow) {
            topRow = sel;
        }
        if (sel >= topRow + VISIBLE) {
            topRow = sel - VISIBLE + 1;
        }
        for (int i = topRow; i < topRow + VISIBLE; i++) {
            boolean on = (i == sel);
            if (on) {
                g.setColor(PANEL);
                g.fillRect(0, y, w, ROW_H);
                g.setColor(ACC);
                g.fillRect(0, y, 3, ROW_H);
            }
            g.setColor(on ? FG : DIM);
            g.drawText(Synth.PARAM_NAMES[i], 8, y + 2);
            int bx = 78;
            int bw = 130;
            g.setColor(TRACK);
            g.fillRect(bx, y + 5, bw, 5);
            g.setColor(on ? ACC : DIM);
            g.fillRect(bx, y + 5, bw * p[i] / Synth.PARAM_MAX[i], 5);
            g.setColor(FG);
            g.drawText(Synth.valueText(p, i), bx + bw + 8, y + 2);
            y += ROW_H;
        }

        int sy = y + 3;
        int sh = h - 32 - sy;
        int mid = sy + sh / 2;
        g.setColor(PANEL);
        g.fillRect(0, sy, w, sh);
        g.setColor(ACC2);
        int half = sh / 2 - 1;
        for (int x = 0; x < w; x++) {
            int a = scope[x] * half / 32768;
            g.drawLine(x, mid - a, x, mid + a);
        }

        g.setColor(DIM);
        g.drawText(msg, 6, h - 30);
        g.drawText("C/V sel B/N val Z/X oct M preset R rnd P probe", 6, h - 15);
        if (topRow > 0) {
            g.drawText("^", w - 10, TOP);
        }
        if (topRow + VISIBLE < Synth.NPARAMS) {
            g.drawText("v", w - 10, TOP + (VISIBLE - 1) * ROW_H);
        }
    }

    private void buildScope() {
        if (wav == null) {
            return;
        }
        int n = (wav.length - 44) / 2;
        for (int x = 0; x < w; x++) {
            int i0 = x * n / w;
            int i1 = (x + 1) * n / w;
            int step = (i1 - i0) / 6;
            if (step < 1) {
                step = 1;
            }
            int peak = 0;
            for (int i = i0; i < i1; i += step) {
                int b = 44 + i * 2;
                int v = (wav[b + 1] << 8) | (wav[b] & 0xFF);
                if (v < 0) {
                    v = -v;
                }
                if (v > peak) {
                    peak = v;
                }
            }
            scope[x] = peak;
        }
    }

    // ------------------------------------------------------------------ audio

    private void trigger() {
        try {
            long t0 = System.currentTimeMillis();
            wav = Synth.play(lastNote, p, hold);
            int renderMs = (int) (System.currentTimeMillis() - t0);
            buildScope();
            long t1 = System.currentTimeMillis();
            audio.play(wav, hold);
            int startMs = (int) (System.currentTimeMillis() - t1);
            msg = "render " + renderMs + "ms  start " + startMs + "ms  " + (wav.length / 1024) + "KB w" + Synth.workSamples(p, hold) / 1000 + "k";
            if (audio.error() != null) {
                msg = "AUDIO ERR " + audio.error();
            }
        } catch (Throwable t) {
            wav = null;
            msg = "ERR " + t;
        }
        invalidate();
    }

    // ------------------------------------------------------------------ input

    private void change(int delta) {
        int max = Synth.PARAM_MAX[sel];
        int v = p[sel] + delta;
        if (v < 0) {
            v = 0;
        }
        if (v > max) {
            v = max;
        }
        p[sel] = v;
    }

    private static boolean PARAM_FINE(int i) {
        return i == Synth.P_BITS || i == Synth.P_ENGINE || i == Synth.P_LFO_DEST || i == Synth.P_PLAY || i == Synth.P_SCALE;
    }

    /** On-device probe: free RAM, MIDI support, and render time of every engine (note C4, 700 ms). */
    private void probe() {
        try {
            String[] ct = Manager.getSupportedContentTypes(null);
            boolean midi = false;
            for (int i = 0; ct != null && i < ct.length; i++) {
                if (ct[i].indexOf("midi") >= 0) {
                    midi = true;
                }
            }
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
            msg = "ram " + (Runtime.getRuntime().freeMemory() / 1024) + "K midi " + (midi ? "Y" : "N")
                    + " all " + tot + "ms max " + Synth.ENGINE_NAMES[worstE] + " " + worst;
        } catch (Throwable t) {
            msg = "PROBE ERR " + t;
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

    protected boolean keyChar(char key, int st, int time) {
        char c = Character.toLowerCase(key);
        int off = noteOffset(c);
        if (off >= 0) {
            lastNote = 12 * (octave + 1) + off;
            if (lastNote > Synth.MAX_NOTE) {
                lastNote = Synth.MAX_NOTE;
            }
            trigger();
            return true;
        }
        int step = (PARAM_FINE(sel)) ? 1 : 5;
        switch (c) {
            case 'z':
                if (octave > 1) {
                    octave--;
                }
                break;
            case 'x':
                if (octave < 7) {
                    octave++;
                }
                break;
            case 'c':
                sel = (sel + Synth.NPARAMS - 1) % Synth.NPARAMS;
                break;
            case 'v':
                sel = (sel + 1) % Synth.NPARAMS;
                break;
            case 'b':
                change(-step);
                break;
            case 'n':
                change(step);
                break;
            case 'r':
                Synth.randomize(p, rnd);
                msg = "RANDOM";
                break;
            case 'i':
                preset = 0;
                Synth.loadPreset(p, 0);
                msg = "INIT";
                break;
            case 'm':
                preset = (preset + (key == 'M' ? Synth.PRESET_MAX : 1)) % (Synth.PRESET_MAX + 1);
                Synth.loadPreset(p, preset);
                msg = Synth.PRESET_NAMES[preset];
                break;
            case 'p':
                probe();
                break;
            case 'q':
                audio.stop();
                hold = false;
                msg = "STOP";
                break;
            case ' ':
                hold = !hold;
                if (hold) {
                    trigger();
                } else {
                    audio.stop();
                }
                break;
            case '\n':
                trigger();
                return true;
            case (char) 27:
                onClose();
                return true;
            default:
                return super.keyChar(key, st, time);
        }
        invalidate();
        return true;
    }

    /** Trackwheel: roll = fine value change. */
    protected boolean navigationMovement(int dx, int dy, int st, int time) {
        if (dy < 0) {
            change(1);
            invalidate();
        } else if (dy > 0) {
            change(-1);
            invalidate();
        }
        return true;
    }

    /** Wheel click: play last note again. */
    protected boolean navigationClick(int st, int time) {
        trigger();
        return true;
    }

    public boolean onClose() {
        audio.stop();
        System.exit(0);
        return true;
    }
}
