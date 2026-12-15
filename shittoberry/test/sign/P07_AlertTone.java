package sgprobe;
import net.rim.device.api.system.Alert;
/** Signing probe: Alert.isAudioSupported/startAudio/stopAudio */
public final class P07_AlertTone {
    public static void main(String[] args) {
        try {
            if (Alert.isAudioSupported()) {
                Alert.startAudio(new short[] {440, 100}, 100);
                Alert.stopAudio();
            }
        } catch (Throwable t) {
            // only the reference matters
        }
    }
}
