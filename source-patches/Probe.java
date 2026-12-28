import javax.microedition.midlet.MIDlet;
import javax.microedition.lcdui.*;
public class Probe extends MIDlet {
 protected void startApp(){ Display.getDisplay(this).setCurrent(new Form("Test")); }
 protected void pauseApp(){}
 protected void destroyApp(boolean b){}
}
