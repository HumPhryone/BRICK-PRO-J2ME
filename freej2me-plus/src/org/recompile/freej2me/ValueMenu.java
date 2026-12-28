package org.recompile.freej2me;

import java.awt.Color;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import java.awt.image.DataBufferInt;
import java.util.Locale;

final class ValueMenu {
    static final int UP = 0, DOWN = 1, LEFT = 2, RIGHT = 3, A = 4, B = 5;
    private enum Page { MAIN, FIND, NARROW, RESULTS, EDIT, CONFIRM }
    private static final String[] ACTIONS = {"New search", "Narrow matches", "View matches", "Resume game"};
    private static final Color BACKGROUND = new Color(18, 25, 34);
    private static final Color HEADER = new Color(125, 226, 198);
    private static final Color MUTED = new Color(174, 190, 207);
    private static final Color FOCUS = new Color(40, 68, 82);

    private final ValueSearch search = new ValueSearch();
    private Page page = Page.MAIN;
    private boolean visible;
    private int action;
    private int result;
    private int lastValue;
    private int cursor;
    private char[] digits;
    private int newValue;
    private String status = "";
    private BufferedImage image;
    private boolean dirty = true;

    boolean visible() { return visible; }

    void reset() {
        visible = false;
        search.reset();
        action = 0;
        result = 0;
        lastValue = 0;
        status = "";
        dirty = true;
    }

    void toggle() {
        visible = !visible;
        if (visible) { page = Page.MAIN; }
        dirty = true;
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
        if (key == UP) { action = (action + ACTIONS.length - 1) % ACTIONS.length; }
        if (key == DOWN) { action = (action + 1) % ACTIONS.length; }
        if (key == B || (key == A && action == 3)) { toggle(); return; }
        if (key != A) { return; }
        switch (action) {
            case 0:
                openNumber(Page.FIND, lastValue);
                break;
            case 1:
                if (search.hasSearch() && search.size() > 0) { openNumber(Page.NARROW, lastValue); }
                else { status = "Start with New search."; }
                break;
            case 2:
                if (search.size() > 0) { page = Page.RESULTS; }
                else { status = "No matches to show."; }
                break;
        }
    }

    private void openNumber(Page next, int value) {
        page = next;
        digits = String.format(Locale.ROOT, "%+011d", value).toCharArray();
        cursor = digits.length - 1;
        status = "";
    }

    private void numberKey(int key) {
        if (key == B) {
            page = page == Page.EDIT ? Page.RESULTS : Page.MAIN;
            status = "";
        }
        if (key == LEFT) { cursor = Math.max(0, cursor - 1); }
        if (key == RIGHT) { cursor = Math.min(digits.length - 1, cursor + 1); }
        if (key == UP || key == DOWN) {
            if (cursor == 0) { digits[0] = digits[0] == '+' ? '-' : '+'; }
            else {
                int step = key == UP ? 1 : 9;
                digits[cursor] = (char) ('0' + (digits[cursor] - '0' + step) % 10);
            }
        }
        if (key != A) { return; }
        int value;
        try {
            value = Integer.parseInt(new String(digits));
        } catch (NumberFormatException error) {
            status = "Number exceeds int range.";
            return;
        }
        if (page == Page.EDIT) {
            if (!search.get(result).accepts(value)) { status = "Too large for this field."; return; }
            newValue = value;
            page = Page.CONFIRM;
            return;
        }
        if (page == Page.FIND) { search.search(value); }
        else { search.narrow(value); }
        lastValue = value;
        result = 0;
        action = search.size() == 0 ? 0 : 1;
        status = search.isLimited() ? "Scan limit reached." :
                (search.size() == 0 ? "No matches. Try again." : "");
        page = Page.MAIN;
    }

    private void resultKey(int key) {
        int last = search.size() - 1;
        if (key == B) { page = Page.MAIN; return; }
        if (key == UP) { result = Math.max(0, result - 1); }
        if (key == DOWN) { result = Math.min(last, result + 1); }
        if (key == LEFT) { result = Math.max(0, result - 5); }
        if (key == RIGHT) { result = Math.min(last, result + 5); }
        if (key == A) {
            Long value = search.get(result).read();
            if (value == null) { status = "Value was discarded."; return; }
            if (value < Integer.MIN_VALUE || value > Integer.MAX_VALUE) {
                status = "Number exceeds int range.";
                return;
            }
            openNumber(Page.EDIT, value.intValue());
        }
    }

    private void confirmKey(int key) {
        if (key == B) { page = Page.RESULTS; }
        if (key == A) {
            status = search.get(result).write(newValue) ? "Wrote " + newValue : "Write failed.";
            page = Page.RESULTS;
        }
    }

    int[] pixels(int width, int height) {
        if (image == null || image.getWidth() != width || image.getHeight() != height) {
            image = new BufferedImage(width, height, BufferedImage.TYPE_INT_RGB);
            dirty = true;
        }
        if (dirty) { draw(width, height); dirty = false; }
        return ((DataBufferInt) image.getRaster().getDataBuffer()).getData();
    }

    private void draw(int width, int height) {
        Graphics2D g = image.createGraphics();
        try {
            g.setColor(BACKGROUND);
            g.fillRect(0, 0, width, height);
            int fontSize = Math.max(8, Math.min(16, Math.min(width / 17, height / 10)));
            g.setFont(new Font(Font.MONOSPACED, Font.PLAIN, fontSize));
            int row = fontSize + 5;
            int top = row + 3;
            line(g, "VALUE EDITOR", 7, top, width, HEADER);
            int y = top + row;
            switch (page) {
                case MAIN:
                    for (int i = 0; i < ACTIONS.length; i++, y += row) {
                        if (i == action) { highlight(g, y, row, width); }
                        line(g, ACTIONS[i], 7, y, width, Color.WHITE);
                    }
                    if (search.hasSearch()) {
                        line(g, "Matches " + search.size() + (search.isLimited() ? "+" : ""), 7, y, width, HEADER);
                    }
                    break;
                case RESULTS:
                    int rows = Math.max(1, Math.min(5, (height - top) / row - 3));
                    int first = Math.max(0, Math.min(result - rows / 2, search.size() - rows));
                    line(g, (result + 1) + "/" + search.size() + "  A edit", 7, y, width, HEADER);
                    y += row;
                    for (int i = first; i < Math.min(first + rows, search.size()); i++, y += row) {
                        if (i == result) { highlight(g, y, row, width); }
                        ValueSearch.Slot slot = search.get(i);
                        Long value = slot.read();
                        String number = (value == null ? "--" : value.toString()) + "  ";
                        String label = slot.label();
                        FontMetrics metrics = g.getFontMetrics();
                        if (metrics.stringWidth(number + label) > width - 9) {
                            int start = 0;
                            while (start < label.length()
                                    && metrics.stringWidth(number + "..." + label.substring(start)) > width - 9) {
                                start++;
                            }
                            label = "..." + label.substring(start);
                        }
                        line(g, number + label, 7, y, width, Color.WHITE);
                    }
                    break;
                case CONFIRM:
                    line(g, "Write " + newValue + "?", 7, y, width, HEADER);
                    line(g, "A write  B cancel", 7, y + row, width, Color.WHITE);
                    break;
                default:
                    String title = page == Page.FIND ? "Search for" : page == Page.NARROW ? "Narrow to" : "New value";
                    line(g, title, 7, y, width, HEADER);
                    FontMetrics metrics = g.getFontMetrics();
                    int x = 7 + cursor * metrics.charWidth('0');
                    g.setColor(FOCUS);
                    g.fillRect(x, y + row - metrics.getAscent(), metrics.charWidth('0'), row);
                    line(g, new String(digits), 7, y + row, width, Color.WHITE);
                    line(g, "Left/Right digit", 7, y + row * 2, width, MUTED);
                    line(g, "Up/Down change", 7, y + row * 3, width, MUTED);
                    break;
            }
            if (!status.isEmpty()) { line(g, status, 7, height - row - 4, width, HEADER); }
            if (page != Page.CONFIRM) { line(g, "A select  B back", 7, height - 4, width, MUTED); }
        } finally {
            g.dispose();
        }
    }

    private static void highlight(Graphics2D g, int y, int row, int width) {
        g.setColor(FOCUS);
        g.fillRect(2, y - g.getFontMetrics().getAscent(), width - 4, row);
    }

    private static void line(Graphics2D g, String text, int x, int y, int width, Color color) {
        FontMetrics metrics = g.getFontMetrics();
        while (text.length() > 0 && metrics.stringWidth(text) > width - x - 2) {
            text = text.substring(0, text.length() - 1);
        }
        g.setColor(color);
        g.drawString(text, x, y);
    }
}
