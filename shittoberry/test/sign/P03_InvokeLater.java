package sgprobe;
import net.rim.device.api.system.Application;
/** Signing probe: Application.getApplication/invokeLater */
public final class P03_InvokeLater {
    public static void main(String[] args) {
        try {
            Application.getApplication().invokeLater(new Runnable() {
                public void run() {
                }
            });
        } catch (Throwable t) {
            // only the reference matters
        }
    }
}
