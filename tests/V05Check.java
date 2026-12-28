package org.recompile.freej2me;
import org.recompile.mobile.*;
import java.io.*;
import java.nio.file.*;
import java.lang.reflect.*;
import java.awt.Font;
import java.awt.image.BufferedImage;
import javax.imageio.ImageIO;
import java.util.*;

public class V05Check {
    static void check(boolean ok, String message) { if (!ok) throw new AssertionError(message); }
    public static void main(String[] args) throws Exception {
        try {
            if (args[0].equals("speed")) speed();
            else if (args[0].equals("menu")) menu();
            else if (args[0].equals("protocol")) protocol(new File(args[1]));
            else table(args[0],new File(args[1]));
        } catch (Throwable e) { e.printStackTrace(); System.exit(1); }
        System.exit(0);
    }
    static void speed() throws Exception {
        ValueMenu menu = new ValueMenu(); menu.reset(); menu.toggle();
        for (int i=0;i<4;i++) menu.press(ValueMenu.DOWN);
        menu.press(ValueMenu.A); // A must not open another menu.
        Field page = ValueMenu.class.getDeclaredField("page"); page.setAccessible(true);
        check(page.get(menu).toString().equals("MAIN"), "A opened a submenu");
        menu.press(ValueMenu.LEFT); menu.press(ValueMenu.LEFT);
        menu.press(ValueMenu.LEFT); // Clamp at 0.5x.
        for (int i=0;i<11;i++) {
            float rate=(i+2)*.25f;
            check(MIDletEnhancements.getGameSpeed()==rate,"menu rate "+rate);
            long real=System.nanoTime(), start=MIDletEnhancements.nanoTime();
            Thread.sleep(110);
            long realElapsed=System.nanoTime()-real, virtual=MIDletEnhancements.nanoTime()-start;
            double ratio=virtual/(double)realElapsed;
            check(Math.abs(ratio-rate)<.09,"virtual rate "+ratio+" vs "+rate);
            long before=System.nanoTime();
            MIDletEnhancements.sleep(120);
            long millis=(System.nanoTime()-before)/1000000;
            check(millis>=120/rate-5 && millis<120/rate+60,"sleep at "+rate+": "+millis);
            check(page.get(menu).toString().equals("MAIN"), "speed left the main menu");
            if (i<10) menu.press(ValueMenu.RIGHT);
        }
        menu.press(ValueMenu.RIGHT);
        check(MIDletEnhancements.getGameSpeed()==3f,"upper bound");
        menu.press(ValueMenu.UP);
        menu.press(ValueMenu.LEFT);
        check(MIDletEnhancements.getGameSpeed()==3f,"other menu item changed speed");
        menu.press(ValueMenu.DOWN);
        menu.press(ValueMenu.LEFT);
        check(MIDletEnhancements.getGameSpeed()==2.75f,"left did not apply instantly");
        MIDletEnhancements.pauseChanged(true); Mobile.isPaused=true;
        long frozen=MIDletEnhancements.nanoTime(); Thread.sleep(80);
        check(MIDletEnhancements.nanoTime()==frozen,"pause not frozen");
        MIDletEnhancements.pauseChanged(false); Mobile.isPaused=false;
        check(MIDletEnhancements.nanoTime()-frozen<30000000,"resume jump");
        menu.reset(); check(MIDletEnhancements.getGameSpeed()==1f,"reset rate");
        System.out.println("PASS all 11 inline speeds, bounds, menu isolation, clock, sleep, pause/resume and reset");
    }
    static void menu() throws Exception {
        ValueMenu menu=new ValueMenu(); menu.reset(); menu.toggle();
        BufferedImage image=new BufferedImage(480,360,BufferedImage.TYPE_INT_RGB);
        image.setRGB(0,0,480,360,menu.pixels(480,360),0,480);
        ImageIO.write(image,"png",new File("menu-preview.png"));
        Field font=ValueMenu.class.getDeclaredField("UI_FONT"); font.setAccessible(true);
        Font f=(Font)font.get(null);
        check(f.canDisplayUpTo("首次搜索数值再次筛选查看及修改结果读取上次记录游戏速度退出到游戏列表")==-1,"CJK font coverage: "+f);
        for(int i=0;i<4;i++) menu.press(ValueMenu.DOWN);
        for(int i=0;i<4;i++) menu.press(ValueMenu.RIGHT);
        image.setRGB(0,0,480,360,menu.pixels(480,360),0,480);
        ImageIO.write(image,"png",new File("speed-preview.png"));
        System.out.println("PASS menu render, font "+f.getFontName());
    }
    static void command(OutputStream out, int cmd, int code) throws Exception {
        out.write(new byte[]{(byte)cmd,(byte)(code>>>24),(byte)(code>>>16),(byte)(code>>>8),(byte)code});
        out.flush();
    }
    static int frame(ByteArrayOutputStream frames, int start, int w, int h) throws Exception {
        long until=System.currentTimeMillis()+5000;
        while(frames.size()<start+16+w*h*3 && System.currentTimeMillis()<until) Thread.sleep(5);
        byte[] b=frames.toByteArray();
        check(b.length>=start+16+w*h*3,"short frame: "+b.length);
        check((b[start]&255)==254,"missing frame header");
        int width=((b[start+1]&255)<<8)|(b[start+2]&255);
        int height=((b[start+3]&255)<<8)|(b[start+4]&255);
        check(width==w && height==h,"geometry "+width+"x"+height+" expected "+w+"x"+h);
        return start+16+w*h*3;
    }
    static void protocol(File rom) throws Exception {
        PrintStream original=System.out;
        ByteArrayOutputStream frames=new ByteArrayOutputStream();
        System.setOut(new PrintStream(frames,true,"UTF-8"));
        PipedInputStream in=new PipedInputStream();
        PipedOutputStream commands=new PipedOutputStream(in);
        System.setIn(in);
        Libretro lr=new Libretro(new String[]{"240","320"});
        Method open=Libretro.class.getDeclaredMethod("openContent",String.class); open.setAccessible(true);
        open.invoke(lr,rom.getAbsolutePath());
        Mobile.getPlatform().loader.start();
        long until=System.currentTimeMillis()+5000;
        while(Mobile.midlet==null && System.currentTimeMillis()<until) Thread.sleep(10);
        check(Mobile.midlet!=null,"MIDlet missing");
        // READY is printed before the first command; diagnostics are not written by this test.
        int offset=frames.size();
        command(commands,15,0);
        offset=frame(frames,offset,240,320);
        command(commands,3,12); command(commands,3,13); // actual shoulder chord
        command(commands,2,12); command(commands,2,13);
        command(commands,15,0);
        offset=frame(frames,offset,480,360);
        check(Mobile.isPaused,"game not paused");
        for(int i=0;i<4;i++) { command(commands,3,1); command(commands,2,1); }
        command(commands,3,3); command(commands,2,3);
        command(commands,15,0); offset=frame(frames,offset,480,360);
        check(MIDletEnhancements.getGameSpeed()==1.25f,"inline speed not applied via gamepad");
        command(commands,3,5); command(commands,2,5); // B closes menu
        command(commands,15,1); // frontend FF flag must not override the menu
        frame(frames,offset,240,320);
        check(!Mobile.isPaused && !MobilePlatform.pressedKeys[20] && MIDletEnhancements.getGameSpeed()==1.25f,"resume or speed override failed");
        original.println("PASS actual frame protocol 240x320 -> 480x360 -> 240x320 and L2+R2/B");
    }
    static void table(String mode,File rom) throws Exception {
        System.setIn(new PipedInputStream(new PipedOutputStream()));
        Libretro lr=new Libretro(new String[]{"240","320"});
        Method open=Libretro.class.getDeclaredMethod("openContent",String.class);open.setAccessible(true);
        open.invoke(lr,rom.getAbsolutePath());
        if (mode.equals("unloaded")) {
            CheatTable t=new CheatTable(); t.select(rom);
            CheatTable.Saved saved=t.load(); check(saved!=null,"saved table absent");
            ValueSearch search=new ValueSearch();
            check(search.restore(saved.paths)==0,"unloaded fields unexpectedly resolved");
            System.out.println("PASS unloaded table remains retryable");
            return;
        }
        // Actual MIDletLoader loads a separate game class loader; no game classes on test classpath.
        Mobile.getPlatform().loader.start();
        long until=System.currentTimeMillis()+5000;
        while(Mobile.midlet==null && System.currentTimeMillis()<until) Thread.sleep(10);
        check(Mobile.midlet!=null,"MIDlet not loaded");
        Field holder=Mobile.midlet.getClass().getField("holder");
        Object h=holder.get(Mobile.midlet);
        Field hp=h.getClass().getField("hp");
        Field items=h.getClass().getField("items");
        Field coins=Mobile.midlet.getClass().getField("coins");
        ValueSearch search=new ValueSearch();
        CheatTable t=new CheatTable(); t.select(rom);
        if(mode.equals("write")) {
            search.search(37);
            check(search.size()==3,"expected three candidate slots, got "+search.size());
            check(t.save(search,37)==3,"persisted path count");
            check(t.load().paths.size()==3,"table read");
            System.out.println("PASS first JVM: static, nested field and array path saved");
        } else if(mode.equals("other")) {
            check(t.load()==null,"different jar hash reused table");
            System.out.println("PASS different ROM hash isolated");
        } else {
            // Same ROM, new JVM and different values: no old value is written.
            hp.setInt(h,52); coins.setInt(null,53); ((int[])items.get(h))[0]=54;
            CheatTable.Saved saved=t.load(); check(saved!=null,"table not loaded");
            check(search.restore(saved.paths)==3,"restore count "+search.size());
            Set<Long> values=new HashSet<Long>();
            for(int i=0;i<search.size();i++) values.add(search.get(i).read());
            check(values.equals(new HashSet<Long>(Arrays.asList(52L,53L,54L))),"restore current values: "+values);
            check(hp.getInt(h)==52 && coins.getInt(null)==53,"restoring wrote data");
            for(int i=0;i<search.size();i++) if(search.get(i).label().endsWith(".hp")) {
                check(search.get(i).write(123),"edit re-resolved field");
                check(hp.getInt(h)==123,"wrong field written");
                // Dynamic instance replaced while old object is still reachable: reject stale path.
                holder.set(Mobile.midlet,h.getClass().newInstance());
                check(!search.get(i).write(999),"stale owner modification accepted");
                check(hp.getInt(h)==123,"old object changed");
            }
            System.out.println("PASS fresh JVM: re-resolved live values, manual edit, stale-owner rejection");
        }
    }
}
