package org.recompile.freej2me;

import java.awt.*;
import java.awt.image.BufferedImage;
import java.awt.image.DataBufferInt;
import java.io.File;
import java.io.IOException;
import java.util.Locale;
import org.recompile.mobile.MIDletEnhancements;

final class ValueMenu {
    static final int UP = 0, DOWN = 1, LEFT = 2, RIGHT = 3, A = 4, B = 5;
    static final int WIDTH = 480, HEIGHT = 360;
    private enum Page { MAIN, FIND, NARROW, RESULTS, EDIT, CONFIRM }
    private static final String[] ACTIONS = {"首次搜索数值", "再次筛选数值", "查看及修改结果", "读取上次搜索记录", "游戏速度", "返回游戏", "退出到游戏列表"};
    static final String[] SPEEDS = {"0.5x","0.75x","1.0x","1.25x","1.5x","1.75x","2.0x","2.25x","2.5x","2.75x","3.0x"};
    private static final Color BACKGROUND = new Color(18,25,34), HEADER = new Color(125,226,198),
            MUTED = new Color(185,200,214), FOCUS = new Color(35,83,92), WHITE = new Color(247,250,251);
    private static final Font UI_FONT = loadFont();
    private final ValueSearch search = new ValueSearch();
    private final CheatTable table = new CheatTable();
    private Page page = Page.MAIN;
    private boolean visible, attemptedRestore, dirty = true;
    private int action, result, lastValue, cursor, newValue, speed = 2;
    private char[] digits;
    private Long confirmedOldValue;
    private String status = "";
    private BufferedImage image;

    boolean visible() { return visible; }
    void reset() {
        visible = false; attemptedRestore = false; search.reset(); action = result = lastValue = 0;
        page = Page.MAIN; status = ""; speed = 2; dirty = true;
        MIDletEnhancements.setGameSpeed(1.0f);
    }
    void selectGame(File jar) { table.select(jar); attemptedRestore = false; }
    void toggle() {
        visible = !visible;
        if (visible) { page = Page.MAIN; }
        dirty = true;
    }
    // Called only after the MIDlet has been paused by the libretro I/O thread.
    void menuOpened() {
        if (visible && !attemptedRestore) { attemptedRestore = true; restore(false); }
    }
    void press(int key) {
        dirty = true;
        switch (page) {
            case MAIN: mainKey(key); break;
            case RESULTS: resultKey(key); break;
            case CONFIRM: confirmKey(key); break;
            default: numberKey(key); break;
        }
    }
    private void mainKey(int key) {
        if (key == UP) action = (action + ACTIONS.length - 1) % ACTIONS.length;
        if (key == DOWN) action = (action + 1) % ACTIONS.length;
        if (key == B || (key == A && action == 5)) { toggle(); return; }
        // Speed is an inline setting, not a separate page.
        if (action == 4 && (key == LEFT || key == RIGHT)) {
            int next = Math.max(0, Math.min(SPEEDS.length-1, speed + (key == LEFT ? -1 : 1)));
            if (next != speed) {
                speed = next;
                MIDletEnhancements.setGameSpeed((speed+2) * 0.25f);
                status = "";
            }
            return;
        }
        if (key != A || action == 4) return;
        status = "";
        switch (action) {
            case 0: openNumber(Page.FIND, lastValue); break;
            case 1:
                if (search.hasSearch() && search.size() > 0) openNumber(Page.NARROW, lastValue);
                else status = "请先搜索数值。";
                break;
            case 2:
                if (search.size() > 0) { page = Page.RESULTS; result = Math.min(result, search.size()-1); }
                else status = "没有可用结果。";
                break;
            case 3: restore(true); break;
            case 6: ReturnFlow.request(); break;
        }
    }
    private void restore(boolean showResults) {
        try {
            CheatTable.Saved saved = table.load();
            if (saved == null) { if (showResults) status = "没有上次搜索记录。"; return; }
            int count = search.restore(saved.paths);
            lastValue = saved.value; result = 0;
            status = "已定位 " + count + "/" + saved.paths.size() + "；未写入数值";
            if (count == 0) status = "尚未定位，请进入游戏后重试。";
            if (count > 0 && showResults) page = Page.RESULTS;
        } catch (IOException | RuntimeException e) { status = "读取记录失败。"; System.err.println("J2ME table: " + e); }
    }
    private void saveTable() {
        try {
            int count = table.save(search, lastValue);
            if (count > 0) status = "已保存记录 " + count + "/" + search.size();
            else if (count == 0 && search.size() > 0) status = "临时结果不可保存，保留旧记录。";
            else if (count == 0) status = "没有匹配项，保留旧记录。";
            else status = "未配置记录目录。";
            if (search.isLimited()) status += "（已达搜索上限）";
        } catch (IOException | RuntimeException e) { status = "保存记录失败。"; System.err.println("J2ME table: " + e); }
    }
    private void openNumber(Page next, int value) {
        page = next; digits = String.format(Locale.ROOT,"%+011d",value).toCharArray();
        cursor = digits.length-1; status = "";
    }
    private void numberKey(int key) {
        if (key == B) { page = page == Page.EDIT ? Page.RESULTS : Page.MAIN; status = ""; return; }
        if (key == LEFT) cursor = Math.max(0,cursor-1);
        if (key == RIGHT) cursor = Math.min(digits.length-1,cursor+1);
        if (key == UP || key == DOWN) {
            if (cursor == 0) digits[0] = digits[0] == '+' ? '-' : '+';
            else digits[cursor] = (char)('0'+(digits[cursor]-'0'+(key == UP ? 1 : 9))%10);
        }
        if (key != A) return;
        int value;
        try { value = Integer.parseInt(new String(digits)); }
        catch (NumberFormatException e) { status = "数值超出整数范围。"; return; }
        if (page == Page.EDIT) {
            if (!search.get(result).accepts(value)) { status = "数值超出字段范围。"; return; }
            newValue = value; confirmedOldValue = search.get(result).read();
            if (confirmedOldValue == null) { page = Page.RESULTS; status = "对象已失效，请重新搜索。"; return; }
            page = Page.CONFIRM; return;
        }
        if (page == Page.FIND) search.search(value); else search.narrow(value);
        lastValue = value; result = 0; action = search.size() == 0 ? 0 : 1;
        saveTable(); page = Page.MAIN;
    }
    private void resultKey(int key) {
        if (key == B || search.size() == 0) { page = Page.MAIN; return; }
        int last = search.size()-1;
        if (key == UP) result = Math.max(0,result-1);
        if (key == DOWN) result = Math.min(last,result+1);
        if (key == LEFT) result = Math.max(0,result-5);
        if (key == RIGHT) result = Math.min(last,result+5);
        if (key == A) {
            Long value = search.get(result).read();
            if (value == null) { status = "对象已失效，请重新搜索。"; return; }
            if (value < Integer.MIN_VALUE || value > Integer.MAX_VALUE) { status = "数值超出整数范围。"; return; }
            openNumber(Page.EDIT,value.intValue());
        }
    }
    private void confirmKey(int key) {
        if (key == B) page = Page.RESULTS;
        if (key == A) {
            ValueSearch.Slot slot = search.get(result);
            Long current = slot.read();
            if (current == null || !current.equals(confirmedOldValue)) status = "值已变化，请重新确认。";
            else status = slot.write(newValue) ? "修改成功：" + newValue : "写入失败，地址可能已变化。";
            page = Page.RESULTS;
        }
    }
    int[] pixels(int width, int height) {
        if (image == null || image.getWidth()!=width || image.getHeight()!=height) {
            image = new BufferedImage(width,height,BufferedImage.TYPE_INT_RGB); dirty = true;
        }
        if (dirty) { draw(image.createGraphics(),width,height); dirty = false; }
        return ((DataBufferInt)image.getRaster().getDataBuffer()).getData();
    }
    private static Font loadFont() {
        String root = System.getenv("BRICK_FONT_ROOT");
        String sd = System.getenv("BRICK_J2ME_SD");
        String[] names = {
            root == null ? "" : root + "/../ui/NotoSansSC-VF.ttf",
            root == null ? "" : root + "/fonts/MiSans-Normal.ttf",
            sd == null ? "" : sd + "/Themes/TRIMUI Blue/wqy-microhei.ttf",
            sd == null ? "" : sd + "/RetroArch/.retroarch/assets/pkg/chinese-fallback-font.ttf",
            root == null ? "" : root + "/fonts/zpix.ttf"
        };
        for (String name : names) {
            if (name.isEmpty()) continue;
            try {
                Font font = Font.createFont(Font.TRUETYPE_FONT,new File(name));
                if (font.canDisplayUpTo("首次搜索数值游戏速度修改成功") == -1) return name.endsWith("NotoSansSC-VF.ttf") ? font.deriveFont(Font.BOLD) : font;
            } catch (Exception ignored) { }
        }
        return new Font(Font.SANS_SERIF,Font.PLAIN,24);
    }
    private void draw(Graphics2D g, int width, int height) {
        try {
            // All layout dimensions are logical 480x360; the libretro menu is independent of the MIDlet resolution.
            g.scale(width/(double)WIDTH,height/(double)HEIGHT);
            g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING,RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
            g.setRenderingHint(RenderingHints.KEY_ANTIALIASING,RenderingHints.VALUE_ANTIALIAS_ON);
            g.setColor(BACKGROUND); g.fillRect(0,0,WIDTH,HEIGHT);
            g.setFont(UI_FONT.deriveFont(25f)); line(g,"游戏修改器",16,33,HEADER);
            g.setFont(UI_FONT.deriveFont(19f)); right(g,"v0.5.1  "+SPEEDS[speed],WIDTH-16,32,MUTED);
            g.setColor(FOCUS); g.drawLine(16,43,WIDTH-16,43);
            g.setFont(UI_FONT.deriveFont(23f));
            switch (page) {
                case MAIN:
                    for (int i=0;i<ACTIONS.length;i++) {
                        int y=72+i*31;
                        if (i==action) highlight(g,y,31);
                        line(g,ACTIONS[i],18,y,WHITE);
                        if (i==4) speedControl(g,y);
                    }
                    g.setFont(UI_FONT.deriveFont(18f));
                    line(g,search.hasSearch()?"当前结果："+search.size()+(search.isLimited()?"+":""):"尚未搜索",18,286,MUTED);
                    break;
                case RESULTS:
                    line(g,"第 "+(result+1)+" / "+search.size()+" 项",18,72,HEADER);
                    int first=Math.max(0,Math.min(result-2,search.size()-5));
                    for (int i=first;i<Math.min(first+5,search.size());i++) {
                        int y=108+(i-first)*34;
                        if (i==result) highlight(g,y,34);
                        ValueSearch.Slot slot=search.get(i); Long value=slot.read();
                        g.setFont(UI_FONT.deriveFont(22f)); line(g,value==null?"--":value.toString(),18,y,WHITE);
                        g.setFont(UI_FONT.deriveFont(18f)); tail(g,slot.label(),168,y,WHITE);
                    }
                    g.setFont(UI_FONT.deriveFont(18f)); line(g,"请核对字段及当前值，再手动修改。",18,294,MUTED);
                    break;
                case CONFIRM:
                    line(g,"确认修改此数值？",18,82,HEADER);
                    line(g,"原值："+confirmedOldValue,18,130,WHITE);
                    line(g,"新值："+newValue,18,168,WHITE);
                    tail(g,search.get(result).label(),18,210,MUTED);
                    break;
                default:
                    line(g,page==Page.FIND?"首次搜索":page==Page.NARROW?"根据当前数值筛选":"输入新数值",18,83,HEADER);
                    g.setFont(new Font(Font.MONOSPACED,Font.BOLD,29));
                    int cell=g.getFontMetrics().charWidth('0');
                    g.setColor(FOCUS); g.fillRoundRect(18+cursor*cell,108,cell,38,4,4);
                    line(g,new String(digits),18,139,WHITE);
                    g.setFont(UI_FONT.deriveFont(23f));
                    line(g,"左右：选择位数",18,195,MUTED); line(g,"上下：调整数字",18,230,MUTED);
                    break;
            }
            g.setFont(UI_FONT.deriveFont(18f));
            if (!status.isEmpty()) line(g,status,18,321,HEADER);
            line(g,page==Page.CONFIRM?"A 写入    B 取消":page==Page.MAIN && action==4?"左右键 调整速度    B 返回游戏":"A 确认    B 返回",18,347,MUTED);
        } finally { g.dispose(); }
    }
    private void speedControl(Graphics2D g, int baseline) {
        int left = WIDTH-135, right = WIDTH-26, mid = (left+right)/2;
        String label = SPEEDS[speed];
        line(g,label,mid-g.getFontMetrics().stringWidth(label)/2,baseline,HEADER);
        Stroke old = g.getStroke();
        g.setStroke(new BasicStroke(2.1f,BasicStroke.CAP_ROUND,BasicStroke.JOIN_ROUND));
        int cy = baseline-8;
        g.setColor(speed > 0 ? HEADER : MUTED.darker().darker());
        g.drawPolyline(new int[]{left+4,left-2,left+4},new int[]{cy-6,cy,cy+6},3);
        g.setColor(speed < SPEEDS.length-1 ? HEADER : MUTED.darker().darker());
        g.drawPolyline(new int[]{right-4,right+2,right-4},new int[]{cy-6,cy,cy+6},3);
        g.setStroke(old);
    }
    private static void highlight(Graphics2D g,int y,int row) {
        g.setColor(FOCUS); g.fillRoundRect(10,y-23,WIDTH-20,row-2,7,7);
    }
    private static void right(Graphics2D g,String s,int x,int y,Color c) {
        line(g,s,x-g.getFontMetrics().stringWidth(s),y,c);
    }
    private static void tail(Graphics2D g,String s,int x,int y,Color c) {
        FontMetrics m=g.getFontMetrics();
        while(s.length()>1 && m.stringWidth(s)>WIDTH-x-18) s="…"+s.substring(s.startsWith("…")?2:1);
        line(g,s,x,y,c);
    }
    private static void line(Graphics2D g,String s,int x,int y,Color c) {
        FontMetrics m=g.getFontMetrics();
        while(s.length()>0 && m.stringWidth(s)>WIDTH-x-12) s=s.substring(0,s.length()-1);
        g.setColor(c); g.drawString(s,x,y); if (UI_FONT.getFontName().startsWith("Noto Sans")) g.drawString(s,x+.5f,y);
    }
}


