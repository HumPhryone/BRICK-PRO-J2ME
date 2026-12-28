package org.recompile.freej2me;
import java.io.IOException;
import java.nio.file.*;
import java.util.Arrays;
import org.recompile.mobile.Mobile;
import org.recompile.mobile.MobilePlatform;

/** Reuse the libretro core's existing JVM restart handshake rather than reuse MIDlet state. */
public final class ReturnFlow {
    private static volatile boolean requested;
    private static boolean sent;
    public static String[] actions(String[] previous) {
        String[] result=Arrays.copyOf(previous,previous.length+1);
        result[previous.length]="Return to game list";
        return result;
    }
    public static void request() { requested=true; }
    private static final boolean STANDARD_KEYS = !"0".equals(System.getenv("BRICK_J2ME_STANDARD_KEYS"));
    public static int gameKey(int key) {
        if (!STANDARD_KEYS) return key;
        switch (key) {
            case 4: return 7; // A -> Fire; Y -> 9
            case 7: return 4;
            case 5: return 8; // B -> right softkey; Start -> 7
            case 8: return 5;
            default: return key;
        }
    }
    public static byte restartFlag() {
        String session=System.getenv("BRICK_J2ME_SESSION");
        if (session!=null && !sent && (requested || MobilePlatform.appTerminated)) {
            try {
                // Keep the file, but clear the remembered game so the fresh JVM shows the library.
                Files.write(Paths.get(session),new byte[0],StandardOpenOption.TRUNCATE_EXISTING,StandardOpenOption.WRITE);
                Mobile.libretroEncodingRequested=0;
                String exit=System.getenv("BRICK_J2ME_EXIT_REQUEST");
                if (exit!=null && !exit.isEmpty()) {
                    Files.write(Paths.get(exit),new byte[0],StandardOpenOption.CREATE,StandardOpenOption.TRUNCATE_EXISTING,StandardOpenOption.WRITE);
                    Mobile.libretroRestartRequested=0;
                } else {
                    Mobile.libretroRestartRequested=1;
                }
                requested=false;
                sent=true;
                System.err.println("J2ME v0.3: returning to game list");
            } catch (IOException e) {
                System.err.println("J2ME v0.3: could not clear session: "+e);
            }
        }
        return Mobile.libretroRestartRequested;
    }
}
