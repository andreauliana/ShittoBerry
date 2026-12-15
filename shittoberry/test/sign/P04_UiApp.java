package sgprobe;
import net.rim.device.api.ui.UiApplication;
/** Signing probe: UiApplication + enterEventDispatcher */
public final class P04_UiApp {
    public static void main(String[] args) {
        try {
            new UiApplication() {
            }.enterEventDispatcher();
        } catch (Throwable t) {
            // only the reference matters
        }
    }
}
