package sgprobe;
import net.rim.device.api.ui.Font;
/** Signing probe: Font.getDefault/derive/getAdvance */
public final class P02_Font {
    public static void main(String[] args) {
        try {
            Font f = Font.getDefault().derive(Font.PLAIN, 11);
            System.out.println(f.getAdvance("x"));
        } catch (Throwable t) {
            // only the reference matters
        }
    }
}
