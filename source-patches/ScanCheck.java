import java.io.*;
import java.net.*;
import java.util.*;
import java.util.jar.*;
import java.lang.reflect.*;
class ScanCheck {
 public static void main(String[] args)throws Exception{
  Class<?> cls=Class.forName("org.recompile.freej2me.GameLibrary");
  Constructor<?> c=cls.getDeclaredConstructor(File.class,File.class,File.class);c.setAccessible(true);
  Object x=c.newInstance(new File(args[0]),new File(args[1]),new File(args[2]));
  Field field=cls.getDeclaredField("games");field.setAccessible(true);
  List<?> games=(List<?>)field.get(x);
  int expected=86+(new File(args[1]).isFile()?1:0);
  if(games.size()!=expected)throw new AssertionError("expected "+expected+": "+games.size());
  HashSet<String> names=new HashSet<>();
  Method remember=cls.getDeclaredMethod("remember",File.class);remember.setAccessible(true);
  Method restore=cls.getDeclaredMethod("restore");restore.setAccessible(true);
  for(Object o:games){
   File f=(File)o;
   names.add(f.getName());
   if(!f.isFile())throw new AssertionError("not readable: "+f.getPath());
   try(JarFile jf=new JarFile(f)){if(jf.getManifest()==null)throw new AssertionError("manifest");}
   File viaUri=new File(f.toURI());
   try(JarFile jf=new JarFile(viaUri)){if(jf.getManifest()==null)throw new AssertionError("manifest via URI");}
   remember.invoke(x,f);
   Object restarted=c.newInstance(new File(args[0]),new File(args[1]),new File(args[2]));
   if(!f.equals(restore.invoke(restarted)))throw new AssertionError("restart");
  }
  if(!names.contains("\u82cd1.1.jar")||!names.contains("(\u5927\u578bRPG)\u6b66\u6797\u4f20.jar"))throw new AssertionError("display names mangled");
  Method pixels=cls.getDeclaredMethod("pixels",int.class,int.class);pixels.setAccessible(true);
  int[] img=(int[])pixels.invoke(x,240,320);
  if(img.length!=76800)throw new AssertionError("render");
  System.out.println("PASS: "+expected+" entries; display names, JarFile, file URI, restart/session lookup and menu rendering.");
 }
}
