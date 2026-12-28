import java.io.*;
import java.nio.file.*;
import java.lang.reflect.*;
import org.recompile.freej2me.*;
import org.recompile.mobile.*;
public class ExitCheck {
 public static void main(String[] args)throws Exception{
  File session=new File(System.getenv("BRICK_J2ME_SESSION"));
  Files.write(session.toPath(),"selected.jar".getBytes("UTF-8"));
  ByteArrayOutputStream frames=new ByteArrayOutputStream();
  PrintStream original=System.out;
  System.setOut(new PrintStream(frames,true));
  PipedInputStream in=new PipedInputStream();PipedOutputStream commands=new PipedOutputStream(in);System.setIn(in);
  Libretro lr=new Libretro(new String[]{"240","320"});
  if(args[0].equals("menu")){
   Field vm=Libretro.class.getDeclaredField("valueMenu");vm.setAccessible(true);Object menu=vm.get(lr);
   Method press=menu.getClass().getDeclaredMethod("press",int.class);press.setAccessible(true);
   Method toggle=menu.getClass().getDeclaredMethod("toggle");toggle.setAccessible(true);toggle.invoke(menu);
   press.invoke(menu,0); // Wrap up from first item to Return to game list.
   press.invoke(menu,4); // Confirm.
  }else {
   javax.microedition.midlet.MIDlet stub=new javax.microedition.midlet.MIDlet(){
    protected void startApp(){}
    protected void pauseApp(){}
    protected void destroyApp(boolean unconditional){}
   };
   stub.notifyDestroyed();
   if(!MobilePlatform.appTerminated)throw new AssertionError("MIDlet exit did not set termination flag");
  }
  // Feed an actual libretro frame command to the real Java IO thread.
  commands.write(new byte[]{15,0,0,0,0}); commands.flush();
  long until=System.currentTimeMillis()+4000;
  while(frames.size()<16+240*320*3 && System.currentTimeMillis()<until)Thread.sleep(10);
  byte[] buf=frames.toByteArray();int pos=-1;
  for(int i=0;i<buf.length;i++)if((buf[i]&255)==254){pos=i;break;}
  boolean direct=System.getenv("BRICK_J2ME_EXIT_REQUEST")!=null;
  if(pos<0||buf.length<pos+16||buf[pos+14]!=(direct?0:1)||session.length()!=0||(direct&&!Files.exists(Paths.get(System.getenv("BRICK_J2ME_EXIT_REQUEST")))))throw new AssertionError("restart frame/session check failed "+buf.length+" "+pos+" "+session.length());
  original.println("PASS "+args[0]+": exit marker or restart flag verified; selected JAR cleared");
  System.exit(0);
 }
}
