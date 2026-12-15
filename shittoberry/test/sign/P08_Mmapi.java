package sgprobe;
import java.io.ByteArrayInputStream;
import javax.microedition.media.Manager;
import javax.microedition.media.Player;
import javax.microedition.media.control.VolumeControl;
/** Signing probe: MMAPI Player/VolumeControl */
public final class P08_Mmapi {
    public static void main(String[] args) {
        try {
            Player p = Manager.createPlayer(new ByteArrayInputStream(new byte[0]), "audio/x-wav");
            p.realize();
            p.prefetch();
            ((VolumeControl) p.getControl("VolumeControl")).setLevel(100);
            p.setLoopCount(-1);
            p.start();
            p.stop();
            p.close();
            System.out.println(Manager.getSupportedContentTypes(null).length);
        } catch (Throwable t) {
            // only the reference matters
        }
    }
}
