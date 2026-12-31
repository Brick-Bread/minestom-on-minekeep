package jarswap;

import java.io.IOException;
import java.io.Reader;
import java.lang.foreign.Arena;
import java.lang.foreign.FunctionDescriptor;
import java.lang.foreign.Linker;
import java.lang.foreign.MemorySegment;
import java.lang.foreign.SymbolLookup;
import java.lang.foreign.ValueLayout;
import java.lang.invoke.MethodHandle;
import java.nio.charset.StandardCharsets;
import java.nio.file.DirectoryStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Properties;
import java.util.Set;

/**
 * Replaces the program of this process with another one. The process stays the same for whoever started it: the same number, the same
 * console, the same limits. Only one Java is ever in memory.
 */
final class Swap {
    /** Set in the new program, so that it isn't swapped again. */
    static final String ACTIVE = "jarswap.active";

    private static final Path SETTINGS = Path.of("jarswap.properties");
    /** Options of Java that are followed by a word of their own. */
    private static final Set<String> TWO_WORDS = Set.of("-cp", "-classpath", "--class-path", "-p", "--module-path", "--add-modules",
        "--add-opens", "--add-exports", "--add-reads", "--enable-native-access", "--limit-modules", "--upgrade-module-path");
    /** What Java wants to know about Paper's own classes, which means nothing to another program. */
    private static final List<String> ABOUT_PAPER = List.of("-XX:AOT", "-XX:SharedArchiveFile", "-XX:ArchiveClassesAtExit", "-Xshare");
    private static final Set<String> CLASS_PATH = Set.of("-cp", "-classpath", "--class-path", "-p", "--module-path", "--upgrade-module-path");
    /** Numbers of Linux: fcntl(file, F_SETFD, FD_CLOEXEC). */
    private static final int F_SETFD = 2, FD_CLOEXEC = 1;

    private Swap() {}

    static void run() throws Throwable {
        Properties settings = new Properties();
        if (Files.exists(SETTINGS)) {
            try (Reader in = Files.newBufferedReader(SETTINGS)) {
                settings.load(in);
            }
        }
        String jar = settings.getProperty("jar", "custom.jar").strip();
        if (!jar.isEmpty() && !Files.isRegularFile(Path.of(jar))) {
            if (settings.containsKey("jar")) throw new IOException(jar + " doesn't exist, but jarswap.properties asks for it");
            System.out.println("[JarSwap] There is no custom.jar, so Paper starts as usual");
            return;
        }
        List<String> command = command(settings, jar, running());
        String proxy = Proxies.in(command);
        if (proxy != null) throw new IOException("This is a proxy. JarSwap doesn't start those, because MineKeep's rules forbid sending players to servers outside of MineKeep");
        System.out.println("[JarSwap] Starting " + (jar.isEmpty() ? "the program in jarswap.properties" : jar) + " in the place of Paper");
        System.out.flush();
        System.err.flush();
        become(command);
    }

    /** The command line of this program, as it was started. */
    private static List<String> running() throws IOException {
        String line = Files.readString(Path.of("/proc/self/cmdline"), StandardCharsets.UTF_8);
        return List.of(line.split("\0"));
    }

    static List<String> command(Properties settings, String jar, List<String> running) {
        String java = settings.getProperty("java", "").strip();
        List<String> command = new ArrayList<>();
        command.add(java.isEmpty() ? Path.of(System.getProperty("java.home"), "bin", "java").toString() : java);
        // An older Java may not know every option that the host gives to its own.
        if (!java.isEmpty()) command.add("-XX:+IgnoreUnrecognizedVMOptions");
        command.addAll(options(running));
        command.add("-D" + ACTIVE + "=true");
        // Java takes the last one if an option is there twice, so these count more than those of the host.
        command.addAll(words(settings.getProperty("jvm-args", "")));
        if (!jar.isEmpty()) {
            command.add("-jar");
            command.add(jar);
        }
        command.addAll(words(settings.getProperty("args", "nogui")));
        return command;
    }

    /** Everything between "java" and what it runs, such as how much memory it may use. */
    static List<String> options(List<String> running) {
        List<String> options = new ArrayList<>();
        for (int i = 1; i < running.size(); i++) {
            String word = running.get(i);
            if (word.equals("-jar") || !word.startsWith("-") && !word.startsWith("@")) break;
            boolean two = TWO_WORDS.contains(word) && i + 1 < running.size();
            boolean paper = CLASS_PATH.contains(word) || ABOUT_PAPER.stream().anyMatch(word::startsWith);
            if (!paper) options.add(word);
            if (two && !paper) options.add(running.get(i + 1));
            if (two) i++;
        }
        return options;
    }

    /** Splits at spaces, except between double quotes. */
    static List<String> words(String line) {
        List<String> words = new ArrayList<>();
        StringBuilder word = new StringBuilder();
        boolean quoted = false, any = false;
        for (char c : line.toCharArray()) {
            if (c == '"') {
                quoted = !quoted;
                any = true;
            } else if (Character.isWhitespace(c) && !quoted) {
                if (any) words.add(word.toString());
                word.setLength(0);
                any = false;
            } else {
                word.append(c);
                any = true;
            }
        }
        if (any) words.add(word.toString());
        return words;
    }

    /** execv: from here on this process is the other program. Only comes back if that didn't work. */
    @SuppressWarnings("restricted")
    private static void become(List<String> command) throws Throwable {
        Linker linker = Linker.nativeLinker();
        SymbolLookup system = linker.defaultLookup();
        MethodHandle fcntl = linker.downcallHandle(system.findOrThrow("fcntl"),
            FunctionDescriptor.of(ValueLayout.JAVA_INT, ValueLayout.JAVA_INT, ValueLayout.JAVA_INT, ValueLayout.JAVA_INT), Linker.Option.firstVariadicArg(2));
        MethodHandle execv = linker.downcallHandle(system.findOrThrow("execv"),
            FunctionDescriptor.of(ValueLayout.JAVA_INT, ValueLayout.ADDRESS, ValueLayout.ADDRESS));
        try (Arena arena = Arena.ofConfined()) {
            MemorySegment words = arena.allocate(ValueLayout.ADDRESS, command.size() + 1L); // ends with a null, as C wants it
            for (int i = 0; i < command.size(); i++) words.setAtIndex(ValueLayout.ADDRESS, i, arena.allocateFrom(command.get(i)));
            // Paper's open files and connections would stay open in the new program. Only the console, 0 to 2, goes along.
            for (int file : files()) {
                int ignored = (int) fcntl.invokeExact(file, F_SETFD, FD_CLOEXEC);
            }
            int failed = (int) execv.invokeExact(words.getAtIndex(ValueLayout.ADDRESS, 0), words);
            throw new IOException("Linux doesn't start " + command.getFirst() + " (" + failed + ")");
        }
    }

    private static List<Integer> files() throws IOException {
        List<Integer> files = new ArrayList<>();
        try (DirectoryStream<Path> open = Files.newDirectoryStream(Path.of("/proc/self/fd"))) {
            for (Path each : open) {
                int file = Integer.parseInt(each.getFileName().toString());
                if (file > 2) files.add(file);
            }
        }
        return files;
    }
}
