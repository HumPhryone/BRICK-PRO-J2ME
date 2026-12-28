package org.recompile.freej2me;

import java.io.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.security.MessageDigest;
import java.util.*;

/** Versioned, per-ROM candidate table. No Java object serialization or automatic writes. */
final class CheatTable {
    private static final String HEADER = "BRICK-J2ME-TABLE 1";
    private Path file;
    boolean available() { return file != null; }

    void select(File jar) {
        file = null;
        String directory = System.getenv("BRICK_J2ME_TABLES");
        if (directory == null || directory.isEmpty() || !jar.isFile()) return;
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            try (InputStream in = new BufferedInputStream(new FileInputStream(jar))) {
                byte[] b = new byte[32768];
                for (int n; (n = in.read(b)) != -1;) digest.update(b, 0, n);
            }
            StringBuilder hex = new StringBuilder();
            for (byte b : digest.digest()) hex.append(String.format(Locale.ROOT, "%02x", b & 255));
            file = Paths.get(directory, hex.toString() + ".j2ct");
        } catch (Exception e) { System.err.println("J2ME table identity: " + e); }
    }

    int save(ValueSearch search, int lastValue) throws IOException {
        if (file == null) return -1;
        List<String> paths = search.locators();
        // Never discard the preceding successful table merely because a scan failed
        // or found only transient objects.
        if (paths.isEmpty()) return 0;
        Files.createDirectories(file.getParent());
        Path temp = Files.createTempFile(file.getParent(), "table-", ".tmp");
        try {
            try (BufferedWriter out = Files.newBufferedWriter(temp, StandardCharsets.UTF_8)) {
                out.write(HEADER); out.newLine();
                out.write(Integer.toString(lastValue)); out.newLine();
                for (String path : paths) { out.write(path); out.newLine(); }
            }
            try { Files.move(temp, file, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING); }
            catch (AtomicMoveNotSupportedException e) { Files.move(temp, file, StandardCopyOption.REPLACE_EXISTING); }
            return paths.size();
        } finally { Files.deleteIfExists(temp); }
    }

    Saved load() throws IOException {
        if (file == null || !Files.isRegularFile(file)) return null;
        if (Files.size(file) > 8L * 1024 * 1024) throw new IOException("Table too large");
        try (BufferedReader in = Files.newBufferedReader(file, StandardCharsets.UTF_8)) {
            if (!HEADER.equals(in.readLine())) throw new IOException("Unknown table version");
            int value;
            try { value = Integer.parseInt(in.readLine()); }
            catch (RuntimeException e) { throw new IOException("Invalid table", e); }
            ArrayList<String> paths = new ArrayList<String>();
            for (String line; (line = in.readLine()) != null;) {
                if (paths.size() >= 4096 || line.length() > 8192) throw new IOException("Invalid table size");
                if (!line.isEmpty()) paths.add(line);
            }
            return new Saved(value, paths);
        }
    }

    static final class Saved {
        final int value;
        final List<String> paths;
        Saved(int value, List<String> paths) { this.value = value; this.paths = paths; }
    }
}
