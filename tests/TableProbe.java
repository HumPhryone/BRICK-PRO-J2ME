package fixture;
import javax.microedition.midlet.MIDlet;
import javax.microedition.lcdui.*;
public class TableProbe extends MIDlet {
    public static int coins = 37;
    public Holder holder = new Holder();
    public static class Holder {
        public int hp = 37;
        public int[] items = {37, 11, 10};
    }
    protected void startApp() { Display.getDisplay(this).setCurrent(new Form("Test")); }
    protected void pauseApp() {}
    protected void destroyApp(boolean b) {}
}
