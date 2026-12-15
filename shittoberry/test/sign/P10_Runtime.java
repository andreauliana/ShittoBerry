package sgprobe;
import java.util.Random;
import java.util.Vector;
/** Signing probe: Runtime.freeMemory, Thread, Vector, Random */
public final class P10_Runtime {
    public static void main(String[] args) {
        try {
            System.out.println(Runtime.getRuntime().freeMemory() + System.currentTimeMillis());
            new Vector().addElement(new Random());
            new Thread().start();
        } catch (Throwable t) {
            // only the reference matters
        }
    }
}
