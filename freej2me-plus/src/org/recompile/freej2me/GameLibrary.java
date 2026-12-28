/*
 * Part of FreeJ2ME-Plus. Licensed under GPL-3.0-or-later.
 */
package org.recompile.freej2me;

import java.awt.Color;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import java.awt.image.DataBufferInt;
import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.Locale;

final class GameLibrary {
    private static final Color BACKGROUND = new Color(18, 25, 34);
    private static final Color ACCENT = new Color(125, 226, 198);
    private static final Color SELECTED = new Color(40, 68, 82);
    private final File folder;
    private final File demo;
    private final File sessionFile;
    private final ArrayList<File> games = new ArrayList<File>();
    private Font font = new Font(Font.SANS_SERIF, Font.PLAIN, 14);
    private int selected;
    private int rows = 5;
    private BufferedImage image;
    private boolean dirty = true;
    private String problem = "";

    GameLibrary(File folder, File demo, File sessionFile) {
        this.folder = folder;
        this.demo = demo;
        this.sessionFile = sessionFile;
        File cjk = new File("freej2me_system/customFont/stock-cjk.ttf");
        if (cjk.isFile()) {
            try {
                font = Font.createFont(Font.TRUETYPE_FONT, cjk);
            } catch (Exception ignored) {
                // The logical font is still available for ASCII labels.
            }
        }
        refresh();
    }

    private void refresh() {
        games.clear();
        if (demo.isFile()) { games.add(demo); }
        File[] files = folder.listFiles();
        if (files != null) {
            Arrays.sort(files, new Comparator<File>() {
                @Override public int compare(File a, File b) {
                    return a.getName().compareToIgnoreCase(b.getName());
                }
            });
            for (File file : files) {
                if (file.isFile() && file.getName().toLowerCase(Locale.ROOT).endsWith(".jar")
                        && !file.equals(demo)) {
                    games.add(file);
                }
            }
        }
        selected = 0;
        problem = "";
        dirty = true;
    }

    File restore() throws IOException {
        if (!sessionFile.isFile()) { return null; }
        String savedPath = readSession();
        for (File game : games) {
            // The session contains a canonical path and is private to this launcher run.
            if (game.getCanonicalPath().equals(savedPath)) { return game; }
        }
        return null;
    }

    private String readSession() throws IOException {
        if (sessionFile.length() > 8192) { return ""; }
        return new String(Files.readAllBytes(sessionFile.toPath()), StandardCharsets.UTF_8);
    }

    void remember(File game) throws IOException {
        Files.write(sessionFile.toPath(), game.getCanonicalPath().getBytes(StandardCharsets.UTF_8));
    }

    void showProblem(String message) {
        problem = message;
        dirty = true;
    }

    File press(int key) {
        if (key == 6) { refresh(); return null; } // X
        if (games.isEmpty()) { return null; }
        if (key == ValueMenu.UP) { selected = Math.max(0, selected - 1); }
        else if (key == ValueMenu.DOWN) { selected = Math.min(games.size() - 1, selected + 1); }
        else if (key == ValueMenu.LEFT) { selected = Math.max(0, selected - rows); }
        else if (key == ValueMenu.RIGHT) { selected = Math.min(games.size() - 1, selected + rows); }
        else if (key == ValueMenu.A) { return games.get(selected); }
        else { return null; }
        problem = "";
        dirty = true;
        return null;
    }

    int[] pixels(int width, int height) {
        if (image == null || image.getWidth() != width || image.getHeight() != height) {
            image = new BufferedImage(width, height, BufferedImage.TYPE_INT_RGB);
            dirty = true;
        }
        if (dirty) {
            draw(width, height);
            dirty = false;
        }
        return ((DataBufferInt) image.getRaster().getDataBuffer()).getData();
    }

    private void draw(int width, int height) {
        Graphics2D g = image.createGraphics();
        try {
            g.setColor(BACKGROUND);
            g.fillRect(0, 0, width, height);
            int size = Math.max(8, Math.min(17, Math.min(width / 13, height / 9)));
            int rowHeight = size + 8;
            int header = rowHeight + 1;
            rows = Math.max(1, (height - 3 * rowHeight) / rowHeight);
            g.setFont(font.deriveFont((float) size));
            line(g, "J2ME GAMES", header, width, ACCENT);
            if (games.isEmpty()) { line(g, "Copy JARs to Roms/J2ME", header + rowHeight, width, Color.WHITE); }
            int first = Math.max(0, Math.min(selected - rows / 2, games.size() - rows));
            for (int index = first; index < Math.min(games.size(), first + rows); index++) {
                int y = header + (index - first + 1) * rowHeight;
                if (index == selected) {
                    g.setColor(SELECTED);
                    g.fillRect(2, y - size, width - 4, rowHeight);
                }
                File game = games.get(index);
                String name = game.equals(demo) ? "Cang Shen Lu (demo)" : game.getName();
                if (!game.equals(demo)) { name = name.substring(0, name.length() - 4); }
                line(g, name, y, width, Color.WHITE);
            }
            if (!problem.isEmpty()) { line(g, problem, height - rowHeight - 3, width, ACCENT); }
            String progress = games.isEmpty() ? "" : "  " + (selected + 1) + "/" + games.size();
            line(g, "A play  X refresh" + progress, height - 4, width, ACCENT);
        } finally {
            g.dispose();
        }
    }

    private static void line(Graphics2D g, String text, int y, int width, Color color) {
        FontMetrics metrics = g.getFontMetrics();
        if (metrics.stringWidth(text) > width - 12) {
            int end = text.length();
            while (end > 0 && metrics.stringWidth(text.substring(0, end) + "...") > width - 12) { end--; }
            text = text.substring(0, end) + "...";
        }
        g.setColor(color);
        g.drawString(text, 6, y);
    }
}
