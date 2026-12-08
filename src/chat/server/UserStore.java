package chat.server;

import java.io.BufferedReader;
import java.io.BufferedWriter;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Locale;
import java.util.Map;
import java.util.TreeMap;

/**
 * The list of registered chat members and their password hashes, kept in a
 * text file (one "username:iterations:salt:hash" line per user).
 * Only accounts created by the server administrator (UserAdmin) can log in,
 * so the group chat has a closed, known membership.
 */
public class UserStore {

    private final Path file;
    private final Map<String, String> hashes = new TreeMap<>(); // lower-case name -> stored hash
    private final Map<String, String> displayNames = new TreeMap<>();

    public UserStore(Path file) throws IOException {
        this.file = file;
        load();
    }

    public synchronized boolean exists(String username) {
        return hashes.containsKey(key(username));
    }

    /** @return the name as registered (original capitals), or null if unknown. */
    public synchronized String displayName(String username) {
        return displayNames.get(key(username));
    }

    public synchronized String storedHash(String username) {
        return hashes.get(key(username));
    }

    public synchronized void put(String username, String storedHash) throws IOException {
        hashes.put(key(username), storedHash);
        displayNames.put(key(username), username);
        save();
    }

    public synchronized boolean remove(String username) throws IOException {
        boolean removed = hashes.remove(key(username)) != null;
        displayNames.remove(key(username));
        if (removed) {
            save();
        }
        return removed;
    }

    public synchronized Iterable<String> usernames() {
        return new TreeMap<>(displayNames).values();
    }

    public synchronized int size() {
        return hashes.size();
    }

    private void load() throws IOException {
        if (!Files.exists(file)) {
            return;
        }
        try (BufferedReader reader = Files.newBufferedReader(file, StandardCharsets.UTF_8)) {
            String line;
            while ((line = reader.readLine()) != null) {
                line = line.trim();
                if (line.isEmpty() || line.startsWith("#")) {
                    continue;
                }
                int colon = line.indexOf(':');
                if (colon > 0) {
                    String name = line.substring(0, colon);
                    hashes.put(key(name), line.substring(colon + 1));
                    displayNames.put(key(name), name);
                }
            }
        }
    }

    private void save() throws IOException {
        if (file.getParent() != null) {
            Files.createDirectories(file.getParent());
        }
        try (BufferedWriter writer = Files.newBufferedWriter(file, StandardCharsets.UTF_8)) {
            writer.write("# SecureChat users - username:iterations:salt:hash (PBKDF2-HMAC-SHA256)");
            writer.newLine();
            for (Map.Entry<String, String> entry : hashes.entrySet()) {
                writer.write(displayNames.get(entry.getKey()) + ":" + entry.getValue());
                writer.newLine();
            }
        }
    }

    private static String key(String username) {
        return username.toLowerCase(Locale.ROOT);
    }
}