package sg;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.DataInputStream;
import java.io.DataOutputStream;

import javax.microedition.rms.RecordStore;

/**
 * Nine memory slots (ALT+1 .. ALT+9). A slot keeps everything needed to hear a sound again:
 * all parameters (including the DICE roll), the note, and for GEN the seed of its walk, so the
 * same walk replays from the same root. Saved in the MIDP RecordStore (no RIM signature needed);
 * if that fails the slots still work until the app closes.
 */
public final class Memory {

    public static final int SLOTS = 9;
    private static final String STORE = "ShittoBerryMem";
    private static final int VERSION = 1;

    private final int[][] params = new int[SLOTS][];
    private final int[] note = new int[SLOTS];
    private final int[] genSeed = new int[SLOTS]; // 0 = not a GEN walk

    public Memory() {
        load();
    }

    public boolean full(int s) {
        return params[s] != null;
    }

    /** Stores a copy; saved to the phone at once. */
    public void put(int s, int[] p, int n, int seed) {
        int[] c = new int[Synth.NPARAMS];
        System.arraycopy(p, 0, c, 0, Synth.NPARAMS);
        params[s] = c;
        note[s] = n;
        genSeed[s] = seed;
        save();
    }

    /** Copies slot s into p; returns the note. */
    public int get(int s, int[] p) {
        System.arraycopy(params[s], 0, p, 0, Synth.NPARAMS);
        return note[s];
    }

    /** The stored parameters of slot s (do not change them), or null. */
    public int[] peek(int s) {
        return params[s];
    }

    public int genSeed(int s) {
        return genSeed[s];
    }

    /** Which slots are used, e.g. "1 3 4" (for the status line). */
    public String used() {
        StringBuffer b = new StringBuffer();
        for (int s = 0; s < SLOTS; s++) {
            if (params[s] != null) {
                b.append(s + 1).append(' ');
            }
        }
        return b.length() == 0 ? "empty" : b.toString().trim();
    }

    private void save() {
        RecordStore rs = null;
        try {
            ByteArrayOutputStream bo = new ByteArrayOutputStream();
            DataOutputStream o = new DataOutputStream(bo);
            o.writeInt(VERSION);
            o.writeInt(Synth.NPARAMS);
            for (int s = 0; s < SLOTS; s++) {
                o.writeBoolean(params[s] != null);
                if (params[s] != null) {
                    o.writeInt(note[s]);
                    o.writeInt(genSeed[s]);
                    for (int i = 0; i < Synth.NPARAMS; i++) {
                        o.writeInt(params[s][i]);
                    }
                }
            }
            o.flush();
            byte[] b = bo.toByteArray();
            rs = RecordStore.openRecordStore(STORE, true);
            if (rs.getNumRecords() == 0) {
                rs.addRecord(b, 0, b.length);
            } else {
                rs.setRecord(1, b, 0, b.length);
            }
        } catch (Throwable t) {
            // keep the slots in RAM only
        } finally {
            close(rs);
        }
    }

    private void load() {
        RecordStore rs = null;
        try {
            rs = RecordStore.openRecordStore(STORE, true);
            if (rs.getNumRecords() == 0) {
                return;
            }
            DataInputStream in = new DataInputStream(new ByteArrayInputStream(rs.getRecord(1)));
            if (in.readInt() != VERSION) {
                return;
            }
            int n = in.readInt(); // parameters saved by this or an older build
            for (int s = 0; s < SLOTS; s++) {
                if (!in.readBoolean()) {
                    continue;
                }
                int nt = in.readInt();
                int gs = in.readInt();
                int[] c = Synth.defaults();
                for (int i = 0; i < n; i++) {
                    int v = in.readInt();
                    if (i < Synth.NPARAMS) {
                        c[i] = (v < 0) ? 0 : (v > Synth.PARAM_MAX[i] ? Synth.PARAM_MAX[i] : v);
                    }
                }
                params[s] = c;
                note[s] = nt;
                genSeed[s] = gs;
            }
        } catch (Throwable t) {
            // nothing saved yet, or no RecordStore: start empty
        } finally {
            close(rs);
        }
    }

    private static void close(RecordStore rs) {
        if (rs != null) {
            try {
                rs.closeRecordStore();
            } catch (Throwable t) {
                // ignore
            }
        }
    }
}
