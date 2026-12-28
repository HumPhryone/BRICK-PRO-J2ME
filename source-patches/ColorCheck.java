import org.recompile.mobile.*;
import java.util.Arrays;
public class ColorCheck {
 public static void main(String[] args) {
  PlatformFont.setScreenSize(240,320);
  Mobile.maskIndex=1;
  Mobile.funLightsEnabled=false;
  PlatformImage src=new PlatformImage(2,2);
  PlatformImage dst=new PlatformImage(2,2);
  int[] colors={0xffffffff,0xffff0000,0xff00ff00,0xff0000ff};
  System.arraycopy(colors,0,src.getDataBuffer(),0,4);
  ((PlatformGraphics)dst.getMIDPGraphics()).flushGraphics(src,0,0,2,2);
  for(int v:dst.getDataBuffer())System.out.printf("%08x ",v);
  System.out.println();
  if(args.length>0 && !Arrays.equals(colors,dst.getDataBuffer()))throw new AssertionError("Color mismatch");
  if(args.length>0){
   Arrays.fill(dst.getDataBuffer(),0);
   Mobile.funLightsEnabled=true;
   ((PlatformGraphics)dst.getMIDPGraphics()).flushGraphics(src,0,0,2,2);
   if(!Arrays.equals(colors,dst.getDataBuffer()))throw new AssertionError("Lights were not disabled");
   System.out.println("PASS");
  }
 }
}
