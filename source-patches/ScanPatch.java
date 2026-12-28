import java.util.zip.*;
import java.io.*;
import java.nio.file.*;
import jdk.internal.org.objectweb.asm.*;
public class ScanPatch {
 public static void main(String[] a)throws Exception{
  int[] edits={0};
  try(ZipFile z=new ZipFile(a[0]); ZipOutputStream out=new ZipOutputStream(new FileOutputStream(a[1]))){
   var entries=z.entries();
   while(entries.hasMoreElements()){
    var e=entries.nextElement(); byte[] b=z.getInputStream(e).readAllBytes();
    if(e.getName().equals("org/recompile/freej2me/GameLibrary.class")){
     var cr=new ClassReader(b);var cw=new ClassWriter(cr,0);
     cr.accept(new ClassVisitor(Opcodes.ASM8,cw){
      @Override public MethodVisitor visitMethod(int acc,String name,String desc,String sig,String[] ex){
       var m=super.visitMethod(acc,name,desc,sig,ex);
       if(!name.equals("refresh")||!desc.equals("()V")) return m;
       return new MethodVisitor(Opcodes.ASM8,m){
        @Override public void visitMethodInsn(int op,String owner,String method,String d,boolean itf){
         if(op==Opcodes.INVOKEVIRTUAL&&owner.equals("java/io/File")&&method.equals("listFiles")&&d.equals("()[Ljava/io/File;")){
          edits[0]++;super.visitMethodInsn(Opcodes.INVOKESTATIC,"org/recompile/freej2me/UnicodeFiles","listFiles","(Ljava/io/File;)[Ljava/io/File;",false);
         }else super.visitMethodInsn(op,owner,method,d,itf);
        }
       };
      }
     },0);
     b=cw.toByteArray();
    }
    out.putNextEntry(new ZipEntry(e.getName()));out.write(b);out.closeEntry();
   }
   Path root=Paths.get(a[2]);
   try(var files=Files.walk(root)){
    for(Path p:files.filter(Files::isRegularFile).toList()){
     out.putNextEntry(new ZipEntry(root.relativize(p).toString().replace(File.separatorChar,'/')));out.write(Files.readAllBytes(p));out.closeEntry();
    }
   }
  }
  if(edits[0]!=1)throw new IllegalStateException(java.util.Arrays.toString(edits));
 }
}
