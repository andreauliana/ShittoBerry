package sgprobe;
import net.rim.device.api.system.Display;
/** Signing probe: Display.getWidth/getHeight */
public final class P01_Display {
    public static void main(String[] args) {
        try {
            System.out.println(Display.getWidth() + Display.getHeight());
        } catch (Throwable t) {
            // only the reference matters
        }
    }
}
