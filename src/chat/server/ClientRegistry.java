package chat.server;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Thread-safe record of every user currently in the group chat.
 * Usernames are compared case-insensitively so "Alice" and "alice"
 * cannot both join (prevents look-alike impersonation).
 */
public class ClientRegistry {

    private final ConcurrentHashMap<String, ClientHandler> clients = new ConcurrentHashMap<>();

    /** @return true if the name was free and the client is now registered. */
    public boolean register(String username, ClientHandler handler) {
        return clients.putIfAbsent(key(username), handler) == null;
    }

    public void remove(String username) {
        clients.remove(key(username));
    }

    /** Sends a line to every connected user (including the sender). */
    public void broadcast(String line) {
        for (ClientHandler client : clients.values()) {
            client.send(line);
        }
    }

    public List<String> usernames() {
        List<String> names = new ArrayList<>();
        for (ClientHandler client : clients.values()) {
            names.add(client.getUsername());
        }
        Collections.sort(names, String.CASE_INSENSITIVE_ORDER);
        return names;
    }

    public int size() {
        return clients.size();
    }

    private static String key(String username) {
        return username.toLowerCase(Locale.ROOT);
    }
}