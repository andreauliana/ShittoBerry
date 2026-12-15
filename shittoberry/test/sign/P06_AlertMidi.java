package sgprobe;
import net.rim.device.api.system.Alert;
/** Signing probe: Alert.isMIDISupported/startMIDI/stopMIDI */
public final class P06_AlertMidi {
    public static void main(String[] args) {
        try {
            if (Alert.isMIDISupported()) {
                Alert.startMIDI(new byte[0], false);
                Alert.stopMIDI();
            }
        } catch (Throwable t) {
            // only the reference matters
        }
    }
}
