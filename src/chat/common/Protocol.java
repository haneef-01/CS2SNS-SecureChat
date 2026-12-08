package chat.common;

import java.time.LocalTime;
import java.time.format.DateTimeFormatter;

/**
 * Shared constants and helpers for the chat protocol.
 * Every message is one UTF-8 line. Server lines start with a type token:
 *   NAMEREQ                     server asks for a username
 *   NAMEOK  <name>              username accepted
 *   MSG     <time> <name> <txt> a chat message
 *   SYS     <text>              system notice (join, leave, user list)
 *   ERR     <text>              error for this client only
 */
public final class Protocol {

    private Protocol() { }

    // ---- Defaults ----
    public static final int DEFAULT_PORT = 6789;
    public static final String DEFAULT_HOST = "localhost";


    // ---- Transport security (Level 2) ----
    /** Only TLS 1.3 is allowed: older versions (SSLv3, TLS 1.0/1.1) have known weaknesses. */
    public static final String[] TLS_PROTOCOLS = {"TLSv1.3"};
    /** Command-line flag that turns TLS off (used only to capture plaintext traffic for Level 5). */
    public static final String PLAIN_FLAG = "--plain";

    // ---- Limits (robustness) ----
    public static final int MAX_MESSAGE_LENGTH = 500;
    public static final int MAX_CLIENTS = 50;
    public static final int MAX_LOGIN_ATTEMPTS = 3;      // per connection (Level 3)
    public static final int MIN_PASSWORD_LENGTH = 8;
    public static final String DEFAULT_USERS_FILE = "data/users.txt";
    public static final int JOIN_TIMEOUT_MS = 60_000;
    public static final String USERNAME_RULE = "3-16 characters: letters, numbers or _";
    private static final String USERNAME_PATTERN = "[A-Za-z0-9_]{3,16}";

    // ---- Server -> client message types ----
    public static final String NAME_REQUEST = "NAMEREQ";
    public static final String PASS_REQUEST = "PASSREQ";
    public static final String NAME_ACCEPTED = "NAMEOK";
    public static final String CHAT = "MSG";
    public static final String SYSTEM = "SYS";
    public static final String ERROR = "ERR";

    // ---- Client commands ----
    public static final String CMD_QUIT = "/quit";
    public static final String CMD_USERS = "/users";
    public static final String CMD_HELP = "/help";

    private static final DateTimeFormatter TIME = DateTimeFormatter.ofPattern("HH:mm:ss");

    public static boolean isValidUsername(String name) {
        return name != null && name.matches(USERNAME_PATTERN);
    }

    /** Removes control characters so a user cannot inject fake protocol lines or terminal escapes. */
    public static String sanitise(String text) {
        if (text == null) {
            return "";
        }
        return text.replaceAll("\\p{Cntrl}", "").trim();
    }

    public static String chatLine(String username, String text) {
        return CHAT + " " + LocalTime.now().format(TIME) + " " + username + " " + text;
    }

    public static String systemLine(String text) {
        return SYSTEM + " " + text;
    }

    public static String errorLine(String text) {
        return ERROR + " " + text;
    }
}