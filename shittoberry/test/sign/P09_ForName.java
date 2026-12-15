package sgprobe;

/** Signing probe: Class.forName/newInstance */
public final class P09_ForName {
    public static void main(String[] args) {
        try {
            Object o = Class.forName("sgprobe.P00_Base").newInstance();
            System.out.println(o);
        } catch (Throwable t) {
            // only the reference matters
        }
    }
}
