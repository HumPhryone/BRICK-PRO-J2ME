import java.io.*;
import java.lang.reflect.*;
import java.nio.file.*;
import java.util.jar.*;
import org.recompile.freej2me.Libretro;
public class RomMoveCheck {
 public static void main(String[] a)throws Exception{
   String root=System.getenv("BRICK_J2ME_LIBRARY");
   String session=System.getenv("BRICK_J2ME_SESSION");
   String demo=System.getenv("BRICK_J2ME_DEMO");
   Class<?> c=Class.forName("org.recompile.freej2me.GameLibrary");
   Constructor<?> ctor=c.getDeclaredConstructor(File.class,File.class,File.class);ctor.setAccessible(true);
   Object lib=ctor.newInstance(new File(root),new File(demo),new File(session));
   Method restore=c.getDeclaredMethod("restore");restore.setAccessible(true);
   File f=(File)restore.invoke(lib);
   if(f==null)throw new AssertionError("No selection restored");
   if(!f.getName().equals("\u82cd\u795e\u5f55 \u6d4b\u8bd5.jar"))throw new AssertionError("Wrong game selected: "+f.getName());
   try(JarFile jf=new JarFile(f)){if(jf.getManifest()==null)throw new AssertionError("Missing manifest");}
   System.setIn(new PipedInputStream(new PipedOutputStream()));
   System.setOut(new PrintStream(new ByteArrayOutputStream()));
   Libretro lr=new Libretro(new String[]{"240","320"});
   Method open=Libretro.class.getDeclaredMethod("openContent",String.class);open.setAccessible(true);
   open.invoke(lr,"library.jar");
   Field loaded=Libretro.class.getDeclaredField("gameLoaded");loaded.setAccessible(true);
   if(!loaded.getBoolean(lr))throw new AssertionError("Direct content was not loaded");
   org.recompile.mobile.MobilePlatform platform=org.recompile.mobile.Mobile.getPlatform();
   platform.dataPath=a[1]+"/";
   javax.microedition.rms.RecordStore store=javax.microedition.rms.RecordStore.openRecordStore("migrationTest",a[0].equals("write"));
   if(a[0].equals("write")) {
      byte[] data=new byte[]{12,34,56,78};
      if(store.getNumRecords()==0)store.addRecord(data,0,data.length);
   } else {
      byte[] data=store.getRecord(1);
      if(!java.util.Arrays.equals(data,new byte[]{12,34,56,78}))throw new AssertionError("Record lost after move");
   }
   store.closeRecordStore();
   System.err.println("PASS: "+a[0]+" RMS for suite="+platform.loader.suitename+" at "+platform.dataPath);
   
   System.exit(0);
 }
}
