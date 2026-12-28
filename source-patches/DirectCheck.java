import java.io.*;
import java.lang.reflect.*;
import java.nio.file.*;
import java.util.jar.*;
import org.recompile.freej2me.Libretro;
public class DirectCheck {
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
   System.err.println("PASS: Selected JAR recovered and loaded by Libretro.openContent, native encoding "+System.getProperty("sun.jnu.encoding"));
   System.exit(0);
 }
}
