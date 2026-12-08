package chat.server;

import chat.common.Protocol;

import java.io.BufferedReader;
import java.io.Console;
import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.Arrays;

/**
 * Server administrator tool for managing chat accounts.
 * Usage: java -cp out chat.server.UserAdmin add <username> | remove <username> | list
 */
public final class UserAdmin {

    private static final BufferedReader STDIN =
            new BufferedReader(new InputStreamReader(System.in, StandardCharsets.UTF_8));

    private UserAdmin() { }

    public static void main(String[] args) throws IOException {
        Path file = Paths.get(System.getProperty("chat.users", Protocol.DEFAULT_USERS_FILE));
        UserStore store = new UserStore(file);

        if (args.length == 1 && args[0].equals("list")) {
            System.out.println(store.size() + " account(s) in " + file + ":");
            for (String name : store.usernames()) {
                System.out.println("  " + name);
            }
            return;
        }
        if (args.length == 2 && args[0].equals("remove")) {
            System.out.println(store.remove(args[1]) ? "Removed " + args[1] : "No such user " + args[1]);
            return;
        }
        if (args.length == 2 && args[0].equals("add")) {
            String name = args[1];
            if (!Protocol.isValidUsername(name)) {
                System.err.println("Invalid username. Use " + Protocol.USERNAME_RULE);
                System.exit(1);
            }
            char[] first = readPassword("New password for " + name + " (min "
                    + Protocol.MIN_PASSWORD_LENGTH + " characters): ");
            char[] second = readPassword("Repeat password: ");
            if (!Arrays.equals(first, second)) {
                System.err.println("Passwords do not match.");
                System.exit(1);
            }
            if (first.length < Protocol.MIN_PASSWORD_LENGTH) {
                System.err.println("Password too short.");
                System.exit(1);
            }
            boolean existed = store.exists(name);
            store.put(name, PasswordHasher.hash(first));
            Arrays.fill(first, '\0');
            Arrays.fill(second, '\0');
            System.out.println((existed ? "Updated password for " : "Created account ") + name);
            return;
        }
        System.err.println("Usage: UserAdmin add <username> | remove <username> | list");
        System.exit(1);
    }

    /** Hides the typed password when run in a real terminal. */
    private static char[] readPassword(String prompt) throws IOException {
        Console console = System.console();
        if (console != null) {
            return console.readPassword(prompt);
        }
        System.out.print(prompt);
        System.out.flush();
        String line = STDIN.readLine();
        return line == null ? new char[0] : line.toCharArray();
    }
}