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
    // 8700 series screen; updated from the screen's own size in paint(). Not read from
    // net.rim.device.api.system.Display: on OS 4.1 that class needs a RIM signature (RRT).
    private int w = 320;
    private int h = 240;
    private final int[] scope;
    private Font small;

    private static final int VISIBLE = 8;

    private int sel = 0;
    private int topRow = 0;
    private int preset = 0;
    private int octave = 4;
    private int lastNote = 60;
    private boolean hold = false;
    private String msg = "PLAY: A-L / W E T Y U O P";
    private int lastWheelTime = -1;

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
        worker.start();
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

        g.setColor(ACC);
        g.drawText("SHITTOBERRY", 6, 3);
        g.setColor(DIM);
        g.drawText(Synth.PRESET_NAMES[preset], 84, 3);
        String nn = audio.name() + " " + Synth.noteName(lastNote) + (hold ? " HOLD" : "");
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
        for (int x = 0; x < w && x < scope.length; x++) {
            int a = scope[x] * half / 32768;
            g.drawLine(x, mid - a, x, mid + a);
        }

        g.setColor(DIM);
        g.drawText(msg, 6, h - 30);
        g.drawText("C/V sel B/N val Z/X oct M pre DEL out", 6, h - 15);
        if (topRow > 0) {
            g.drawText("^", w - 10, TOP);
        }
        if (topRow + VISIBLE < Synth.NPARAMS) {
            g.drawText("v", w - 10, TOP + (VISIBLE - 1) * ROW_H);
        }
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

    /** Queue the last note with a snapshot of the current parameters. Returns at once. */
    private void trigger() {
        int[] q = new int[Synth.NPARAMS];
        System.arraycopy(p, 0, q, 0, Synth.NPARAMS);
        worker.request(Worker.PLAY, lastNote, q, hold);
        msg = "render...";
        invalidate();
    }

    /** Stop the sound and drop any render that is queued or running. */
    private void stopSound() {
        worker.cancel();
        audio.stop();
    }

    /** Called from the worker thread: hand results to the UI thread. */
    private void publish(final byte[] newWav, final int[] newScope, final String newMsg) {
        app.invokeLater(new Runnable() {
            public void run() {
                if (newWav != null) {
                    System.arraycopy(newScope, 0, scope, 0, scope.length);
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

        private int kind;
        private int note;
        private int[] params;
        private boolean loop;
        private int gen;
        private boolean quit;

        synchronized void request(int k, int n, int[] q, boolean l) {
            kind = k;
            note = n;
            params = q;
            loop = l;
            gen++;
            notify();
        }

        synchronized void cancel() {
            kind = 0;
            gen++;
        }

        synchronized void shutdown() {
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
                    while (kind == 0 && !quit) {
                        try {
                            wait();
                        } catch (InterruptedException e) {
                            // keep waiting
                        }
                    }
                    if (quit) {
                        return;
                    }
                    k = kind;
                    n = note;
                    q = params;
                    l = loop;
                    g = gen;
                    kind = 0;
                }
                if (k == PROBE) {
                    String r = probe();
                    if (current(g)) {
                        publish(null, null, r);
                    }
                } else {
                    play(n, q, l, g);
                }
            }
        }

        private void play(int n, int[] q, boolean l, int g) {
            try {
                // the WAV is rendered only for the MMAPI output; MIDI/TONE play notes directly
                boolean needWav = audio.needsWav();
                long t0 = System.currentTimeMillis();
                byte[] out = needWav ? Synth.play(n, q, l) : null;
                int renderMs = (int) (System.currentTimeMillis() - t0);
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
                String m = (out != null)
                        ? name + " render " + renderMs + "ms start " + startMs + "ms " + (out.length / 1024) + "KB"
                        : name + " start " + startMs + "ms";
                if (err != null) {
                    m = name + " ERR " + err;
                }
                publish(out, sc, m);
            } catch (Throwable t) {
                publish(null, null, "ERR " + t);
            }
        }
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
            case '@': // ALT+P (P alone is a note)
                worker.request(Worker.PROBE, 0, null, false);
                msg = "probe...";
                break;
            case (char) 8: // DEL: next audio output (WAV / MIDI / TONE)
                stopSound();
                hold = false;
                msg = "OUT " + audio.next();
                break;
            case 'q':
                stopSound();
                hold = false;
                msg = "STOP";
                break;
            case ' ':
                hold = !hold;
                if (hold) {
                    trigger();
                } else {
                    stopSound();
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

    /** Wheel click: play last note again. */
    private void wheelClick(int time) {
        if (!duplicate(time)) {
            trigger();
        }
    }

    public boolean onClose() {
        worker.shutdown();
        audio.stop();
        System.exit(0);
        return true;
    }
}
