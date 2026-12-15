package sgprobe;
import net.rim.device.api.ui.Graphics;
import net.rim.device.api.ui.container.FullScreen;
/** Signing probe: FullScreen subclass: paint, keyChar, trackwheel, onClose, System.exit */
public final class P05_FullScreen {
    public static void main(String[] args) {
        try {
            new FullScreen() {
                protected void paint(Graphics g) {
                    g.setColor(0);
                    g.fillRect(0, 0, 1, 1);
                    g.drawLine(0, 0, 1, 1);
                    g.drawText("x", 0, 0);
                }

                protected boolean keyChar(char k, int s, int t) {
                    invalidate();
                    return super.keyChar(k, s, t);
                }

                public boolean trackwheelRoll(int a, int s, int t) {
                    return true;
                }

                public boolean trackwheelClick(int s, int t) {
                    return true;
                }

                public boolean onClose() {
                    System.exit(0);
                    return true;
                }
            }.invalidate();
        } catch (Throwable t) {
            // only the reference matters
        }
    }
}
