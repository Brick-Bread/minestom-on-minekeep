package starter;

import java.io.IOException;
import java.io.OutputStream;
import java.io.PrintStream;
import java.nio.file.Files;
import java.nio.file.Path;

/** Everything that is printed also goes to logs/latest.log, where the panel looks for it. */
final class Logs {
    private Logs() {}

    static void start() throws IOException {
        OutputStream file = Files.newOutputStream(Files.createDirectories(Path.of("logs")).resolve("latest.log"));
        PrintStream console = System.out;
        PrintStream both = new PrintStream(new OutputStream() {
            @Override
            public synchronized void write(int b) throws IOException {
                console.write(b);
                file.write(b);
            }

            @Override
            public synchronized void write(byte[] bytes, int from, int length) throws IOException {
                console.write(bytes, from, length);
                file.write(bytes, from, length);
            }

            @Override
            public void flush() {
                console.flush();
            }
        }, true);
        System.setOut(both);
        System.setErr(both);
        System.setProperty("org.slf4j.simpleLogger.logFile", "System.out");
        System.setProperty("org.slf4j.simpleLogger.showDateTime", "true");
        System.setProperty("org.slf4j.simpleLogger.dateTimeFormat", "[HH:mm:ss]");
        System.setProperty("org.slf4j.simpleLogger.showThreadName", "false");
    }
}
