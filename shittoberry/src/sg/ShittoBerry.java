package sg;

import net.rim.device.api.ui.UiApplication;

/** ShittoBerry v1 - lo-fi sound generator for BlackBerry 8700 series (BBOS 4.1+). */
public class ShittoBerry extends UiApplication {

    public static void main(String[] args) {
        new ShittoBerry().enterEventDispatcher();
    }

    public ShittoBerry() {
        pushScreen(new SynthScreen());
    }
}
