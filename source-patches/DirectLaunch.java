package org.recompile.freej2me;
import java.io.File;
import java.nio.file.*;
import java.nio.charset.StandardCharsets;
import java.util.jar.JarFile;

/** Resolve the selected raw UTF-8 basename exactly as the existing game library does. */
public final class DirectLaunch {
    public static void main(String[] args) throws Exception {
        Path session=Paths.get(args[1]);
        String name=new String(Files.readAllBytes(session),StandardCharsets.UTF_8);
        for(File f:UnicodeFiles.listFiles(new File(args[0]))) {
            if(!f.getName().equals(name)) continue;
            String path=f.getCanonicalPath();
            try(JarFile jar=new JarFile(path)) {
                // Reject unreadable archives before starting RetroArch.
            }
            Files.write(session,path.getBytes(StandardCharsets.UTF_8),
                        StandardOpenOption.TRUNCATE_EXISTING,StandardOpenOption.WRITE);
            System.err.println("Direct ROM selected: "+path);
            return;
        }
        throw new IllegalArgumentException("Selected JAR not found in configured ROM folder");
    }
}
