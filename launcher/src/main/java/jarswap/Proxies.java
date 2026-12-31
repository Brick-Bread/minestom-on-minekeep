package jarswap;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.DirectoryStream;
import java.nio.file.Files;
import java.nio.file.InvalidPathException;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.jar.JarFile;
import java.util.jar.Manifest;
import java.util.zip.ZipEntry;
import java.util.zip.ZipException;
import java.util.zip.ZipFile;
import java.util.zip.ZipInputStream;

/** JarSwap doesn't start proxies, see the README. */
final class Proxies {
    private static final Map<String, String> SIGNS = Map.of(
        "com/velocitypowered/proxy/", "Velocity",
        "net/md_5/bungee/BungeeCord.class", "BungeeCord or Waterfall",
        "net/md_5/bungee/BungeeCordLauncher.class", "BungeeCord or Waterfall",
        "net/raphimc/viaproxy/", "ViaProxy");
    /** Jars in jars, as in Paper's own. */
    private static final int DEEPEST = 3;

    private final Set<Path> seen = new HashSet<>();

    private Proxies() {}

    /** The name of the proxy that this command line would start, or null. */
    static String in(List<String> command) throws IOException {
        Proxies proxies = new Proxies();
        for (String word : command.subList(1, command.size())) {
            String found = proxies.word(word);
            if (found != null) return found;
        }
        return null;
    }

    /** One word of the command line: a class, a jar, a class path, or a file with more words in it. */
    private String word(String word) throws IOException {
        String sign = sign(word.replace('.', '/') + ".class");
        if (sign != null) return sign;
        if (word.startsWith("@")) {
            Path file = path(word.substring(1));
            if (file == null || !Files.isRegularFile(file) || !seen.add(file.toRealPath())) return null;
            for (String line : Files.readAllLines(file, StandardCharsets.UTF_8)) {
                for (String each : Swap.words(line)) {
                    String found = word(each);
                    if (found != null) return found;
                }
            }
            return null;
        }
        // Also catches --class-path=here
        for (String part : word.substring(word.startsWith("--") ? word.indexOf('=') + 1 : 0).split(":")) {
            String found = place(path(part.endsWith("/*") || part.equals("*") ? part.substring(0, part.length() - 1) + "." : part), part.endsWith("*"));
            if (found != null) return found;
        }
        return null;
    }

    private static Path path(String name) {
        try {
            return name.isEmpty() ? null : Path.of(name);
        } catch (InvalidPathException e) {
            return null;
        }
    }

    /** A jar, or a folder with classes. With "jars" it's a folder full of jars. */
    private String place(Path place, boolean jars) throws IOException {
        if (place == null || !Files.exists(place)) return null;
        if (Files.isRegularFile(place)) return jar(place);
        if (!Files.isDirectory(place)) return null;
        for (Map.Entry<String, String> sign : SIGNS.entrySet()) if (Files.exists(place.resolve(sign.getKey()))) return sign.getValue();
        if (!jars) return null;
        List<Path> files = new ArrayList<>();
        try (DirectoryStream<Path> all = Files.newDirectoryStream(place, Files::isRegularFile)) {
            all.forEach(files::add);
        }
        for (Path each : files) {
            String found = jar(each);
            if (found != null) return found;
        }
        return null;
    }

    private String jar(Path jar) throws IOException {
        if (!seen.add(jar.toRealPath())) return null;
        List<Path> more = new ArrayList<>();
        try (ZipFile zip = new ZipFile(jar.toFile())) {
            for (ZipEntry entry : (Iterable<ZipEntry>) zip.stream().map(e -> (ZipEntry) e)::iterator) {
                String found = sign(entry.getName());
                if (found == null && entry.getName().endsWith(".jar")) {
                    try (InputStream in = zip.getInputStream(entry)) {
                        found = nested(in, 1);
                    }
                }
                if (found != null) return found;
            }
            ZipEntry manifest = zip.getEntry(JarFile.MANIFEST_NAME);
            if (manifest != null) {
                try (InputStream in = zip.getInputStream(manifest)) {
                    String libraries = new Manifest(in).getMainAttributes().getValue("Class-Path");
                    Path folder = jar.toAbsolutePath().getParent();
                    for (String each : Swap.words(libraries == null ? "" : libraries)) {
                        Path library = path(each);
                        if (library != null) more.add(folder.resolve(library));
                    }
                }
            }
        } catch (ZipException e) {
            return null; // not a jar, such as a file with settings
        }
        for (Path each : more) {
            String found = place(each, false);
            if (found != null) return found;
        }
        return null;
    }

    private static String nested(InputStream jar, int depth) throws IOException {
        ZipInputStream zip = new ZipInputStream(jar);
        for (ZipEntry entry; (entry = zip.getNextEntry()) != null; ) {
            String found = sign(entry.getName());
            if (found == null && depth < DEEPEST && entry.getName().endsWith(".jar")) found = nested(new ByteArrayInputStream(zip.readAllBytes()), depth + 1);
            if (found != null) return found;
        }
        return null;
    }

    private static String sign(String name) {
        for (Map.Entry<String, String> sign : SIGNS.entrySet()) if (name.startsWith(sign.getKey())) return sign.getValue();
        return null;
    }
}
