package sgprobe;

import net.rim.device.api.ui.Graphics;
import net.rim.device.api.ui.container.FullScreen;

/** Signing probe: Screen.getWidth/getHeight (replacement for Display, which needs RRT). */
public final class P11_ScreenSize {
    public static void main(String[] args) {
        try {
            new FullScreen() {
                protected void paint(Graphics g) {
                    g.fillRect(0, 0, getWidth(), getHeight());
                }
            }.invalidate();
        } catch (Throwable t) {
            // only the reference matters
        }
    }
}
