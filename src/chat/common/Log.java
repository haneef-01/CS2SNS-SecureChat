package chat.common;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;

/** Minimal timestamped console logger used by the server. */
public final class Log {

    private static final DateTimeFormatter FMT = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

    private Log() { }

    public static void info(String msg) {
        System.out.println("[" + LocalDateTime.now().format(FMT) + "] INFO  " + msg);
    }

    public static void warn(String msg) {
        System.out.println("[" + LocalDateTime.now().format(FMT) + "] WARN  " + msg);
    }

    public static void error(String msg) {
        System.err.println("[" + LocalDateTime.now().format(FMT) + "] ERROR " + msg);
    }
}