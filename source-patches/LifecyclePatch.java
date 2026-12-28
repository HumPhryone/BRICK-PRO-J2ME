import java.util.zip.*;
import java.io.*;
import java.nio.file.*;
import jdk.internal.org.objectweb.asm.*;
public class LifecyclePatch {
 static final String ROOT="org/recompile/freej2me/";
 static final String HELPER=ROOT+"ReturnFlow";
 static final String MOBILE="org/recompile/mobile/Mobile";
 static final String PLATFORM="org/recompile/mobile/MobilePlatform";
 public static void main(String[] a)throws Exception {
  int[] edits=new int[5];
  try(ZipFile z=new ZipFile(a[0]);ZipOutputStream out=new ZipOutputStream(new FileOutputStream(a[1]))) {
   var entries=z.entries();
   while(entries.hasMoreElements()){
    var e=entries.nextElement();byte[] b=z.getInputStream(e).readAllBytes();
    String cn=e.getName();
    if(cn.equals(ROOT+"Libretro$LibretroIO.class")||cn.equals(ROOT+"ValueMenu.class")||cn.equals(PLATFORM+".class")||cn.equals(MOBILE+".class")){
     var cr=new ClassReader(b);var cw=new ClassWriter(cr,ClassWriter.COMPUTE_MAXS);
     cr.accept(new ClassVisitor(Opcodes.ASM8,cw){
      @Override public FieldVisitor visitField(int acc,String name,String desc,String sig,Object val){
       if(cn.equals(PLATFORM+".class")&&name.equals("appTerminated")){acc|=Opcodes.ACC_VOLATILE;edits[3]++;}
       return super.visitField(acc,name,desc,sig,val);
      }
      @Override public MethodVisitor visitMethod(int acc,String name,String desc,String sig,String[] ex){
       var m=super.visitMethod(acc,name,desc,sig,ex);
       if(cn.equals(MOBILE+".class")&&name.equals("getMobileKey")&&desc.equals("(I)I"))return new MethodVisitor(Opcodes.ASM8,m){
        @Override public void visitCode(){
         super.visitCode();edits[4]++;
         super.visitVarInsn(Opcodes.ILOAD,0);
         super.visitMethodInsn(Opcodes.INVOKESTATIC,HELPER,"gameKey","(I)I",false);
         super.visitVarInsn(Opcodes.ISTORE,0);
        }
       };
       if(cn.equals(ROOT+"Libretro$LibretroIO.class")&&name.equals("run"))return new MethodVisitor(Opcodes.ASM8,m){
        @Override public void visitFieldInsn(int op,String owner,String field,String d){
         if(op==Opcodes.GETSTATIC&&owner.equals(MOBILE)&&field.equals("libretroRestartRequested")){
          edits[0]++;super.visitMethodInsn(Opcodes.INVOKESTATIC,HELPER,"restartFlag","()B",false);
         }else super.visitFieldInsn(op,owner,field,d);
        }
       };
       if(cn.equals(ROOT+"ValueMenu.class")&&name.equals("<clinit>"))return new MethodVisitor(Opcodes.ASM8,m){
        @Override public void visitFieldInsn(int op,String owner,String field,String d){
         if(op==Opcodes.PUTSTATIC&&field.equals("ACTIONS")){
          edits[1]++;super.visitMethodInsn(Opcodes.INVOKESTATIC,HELPER,"actions","([Ljava/lang/String;)[Ljava/lang/String;",false);
         }
         super.visitFieldInsn(op,owner,field,d);
        }
       };
       if(cn.equals(ROOT+"ValueMenu.class")&&name.equals("mainKey"))return new MethodVisitor(Opcodes.ASM8,m){
        @Override public void visitCode(){
         super.visitCode();edits[2]++;
         Label cont=new Label();
         super.visitVarInsn(Opcodes.ILOAD,1);super.visitInsn(Opcodes.ICONST_4);super.visitJumpInsn(Opcodes.IF_ICMPNE,cont);
         super.visitVarInsn(Opcodes.ALOAD,0);super.visitFieldInsn(Opcodes.GETFIELD,ROOT+"ValueMenu","action","I");super.visitInsn(Opcodes.ICONST_4);super.visitJumpInsn(Opcodes.IF_ICMPNE,cont);
         super.visitMethodInsn(Opcodes.INVOKESTATIC,HELPER,"request","()V",false);super.visitInsn(Opcodes.RETURN);
         super.visitLabel(cont);super.visitFrame(Opcodes.F_SAME,0,null,0,null);
        }
       };
       return m;
      }
     },0);
     b=cw.toByteArray();
    }
    out.putNextEntry(new ZipEntry(cn));out.write(b);out.closeEntry();
   }
   out.putNextEntry(new ZipEntry(HELPER+".class"));out.write(Files.readAllBytes(Paths.get(a[2],HELPER+".class")));out.closeEntry();
  }
  if(!java.util.Arrays.equals(edits,new int[]{1,1,1,1,1}))throw new IllegalStateException(java.util.Arrays.toString(edits));
  System.out.println("Lifecycle patch: "+java.util.Arrays.toString(edits));
 }
}
