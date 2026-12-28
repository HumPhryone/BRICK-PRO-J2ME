package org.recompile.freej2me;

import java.io.*;
import java.nio.file.*;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.*;

/** Preserve raw Linux path bytes even when the JVM has a non-UTF-8 native locale. */
final class UnicodeFiles {
    private static final String PREFIX = "brick-j2me-";
    static File[] listFiles(File folder) {
        ArrayList<File> games = new ArrayList<File>();
        try (DirectoryStream<Path> stream = Files.newDirectoryStream(folder.toPath())) {
            for (Path p : stream) {
                try {
                    if (!Files.isRegularFile(p)) continue;
                    String full = p.toAbsolutePath().toUri().getPath();
                    String name = full.substring(full.lastIndexOf('/')+1);
                    if (!name.toLowerCase(Locale.ROOT).endsWith(".jar")) continue;
                    File f = null;
                    boolean roundTrips = false;
                    try { f = p.toFile(); roundTrips = p.equals(f.toPath()) && f.isFile(); }
                    catch (InvalidPathException ignored) {}
                    if (roundTrips) {
                        games.add(f);
                    } else {
                        Path tmp = aliasFor(p);
                        games.add(new NamedFile(tmp.toString(), name));
                    }
                } catch (Exception ex) {
                    System.err.println("J2ME scan: could not open " + p.toUri() + ": " + ex);
                }
            }
        } catch (Exception ex) {
            System.err.println("J2ME scan failed: " + ex);
        }
        System.err.println("J2ME scan: " + games.size() + " JARs in " + folder);
        return games.toArray(new File[games.size()]);
    }

    private static Path aliasFor(Path p) throws Exception {
        // Stable across launches; ROMs are never modified.
        String key = digest(p.toAbsolutePath().getParent().toUri().toASCIIString());
        Path dir = Paths.get("/tmp", PREFIX + key);
        Files.createDirectories(dir);
        if (!Files.isDirectory(dir, LinkOption.NOFOLLOW_LINKS)) throw new IOException("Invalid alias directory");
        Path target = p.toAbsolutePath().normalize();
        Path link = dir.resolve(digest(target.toUri().toASCIIString())+".jar");
        try {
            Files.createSymbolicLink(link,target);
        } catch (FileAlreadyExistsException ex) {
            if (!Files.isSymbolicLink(link) || !Files.readSymbolicLink(link).equals(target)) throw ex;
        }
        return link;
    }

    private static String digest(String input) throws Exception {
        byte[] bytes = MessageDigest.getInstance("SHA-256").digest(input.getBytes(StandardCharsets.UTF_8));
        StringBuilder out = new StringBuilder();
        for(byte b : bytes) {
            int v = b & 255;
            out.append(Character.forDigit(v >>> 4, 16)).append(Character.forDigit(v & 15, 16));
        }
        return out.toString();
    }

    private static final class NamedFile extends File {
        private final String title;
        NamedFile(String path, String title) { super(path); this.title = title; }
        @Override public String getName() { return title; }
        // The real filename may not round-trip through java.io.File in an ASCII locale.
        @Override public String getCanonicalPath() { return getAbsolutePath(); }
        @Override public File getCanonicalFile() { return this; }
    }
}
