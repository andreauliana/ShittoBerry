package sgprobe;

import javax.microedition.rms.RecordStore;

/** Signing probe: MIDP RecordStore (the memory slots are saved with it). */
public final class P12_RecordStore {
    public static void main(String[] args) {
        try {
            RecordStore rs = RecordStore.openRecordStore("sgprobe", true);
            rs.closeRecordStore();
        } catch (Throwable t) {
            // only the reference matters
        }
    }
}
