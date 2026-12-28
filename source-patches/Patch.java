import java.util.zip.*;
import java.io.*;
import jdk.internal.org.objectweb.asm.*;
public class Patch {
 public static void main(String[] a)throws Exception{
  int[] edits={0,0};
  try(ZipFile z=new ZipFile(a[0]); ZipOutputStream out=new ZipOutputStream(new FileOutputStream(a[1]))){
   var entries=z.entries();
   while(entries.hasMoreElements()){
    var e=entries.nextElement(); byte[] b=z.getInputStream(e).readAllBytes();
    if(e.getName().equals("org/recompile/mobile/PlatformGraphics.class")){
     var cr=new ClassReader(b);var cw=new ClassWriter(cr,0);
     cr.accept(new ClassVisitor(Opcodes.ASM8,cw){
      @Override public MethodVisitor visitMethod(int acc,String name,String desc,String sig,String[] ex){
       var m=super.visitMethod(acc,name,desc,sig,ex);
       if(!name.equals("flushGraphics")||!desc.equals("(Lorg/recompile/mobile/PlatformImage;IIII)V"))return m;
       return new MethodVisitor(Opcodes.ASM8,m){
        @Override public void visitFieldInsn(int op,String owner,String field,String d){
         if(op==Opcodes.GETSTATIC&&owner.equals("org/recompile/mobile/Mobile")&&(field.equals("maskIndex")||field.equals("funLightsEnabled"))){
          edits[field.equals("maskIndex")?0:1]++;super.visitInsn(Opcodes.ICONST_0);
         }else super.visitFieldInsn(op,owner,field,d);
        }
       };
      }
     },0);
     b=cw.toByteArray();
    }
    out.putNextEntry(new ZipEntry(e.getName()));out.write(b);out.closeEntry();
   }
  }
  if(edits[0]!=2||edits[1]!=3)throw new IllegalStateException(java.util.Arrays.toString(edits));
  System.out.println(java.util.Arrays.toString(edits));
 }
}
