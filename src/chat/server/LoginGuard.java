package chat.server;

import java.util.Locale;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Brute-force protection: after too many wrong passwords for one account,
 * that account is locked for a while, so an attacker cannot keep guessing.
 */
public class LoginGuard {

    public static final int MAX_FAILURES = 5;
    public static final long LOCK_MILLIS = 5 * 60 * 1000L; // 5 minutes

    private static final class Record {
        int failures;
        long lockedUntil;
    }

    private final ConcurrentHashMap<String, Record> records = new ConcurrentHashMap<>();

    /** @return milliseconds the account is still locked for, or 0 if not locked. */
    public long lockRemaining(String username) {
        Record r = records.get(key(username));
        if (r == null) {
            return 0;
        }
        synchronized (r) {
            long left = r.lockedUntil - System.currentTimeMillis();
            return Math.max(0, left);
        }
    }

    /** Records a wrong password. @return true if this failure locked the account. */
    public boolean recordFailure(String username) {
        Record r = records.computeIfAbsent(key(username), k -> new Record());
        synchronized (r) {
            r.failures++;
            if (r.failures >= MAX_FAILURES) {
                r.failures = 0;
                r.lockedUntil = System.currentTimeMillis() + LOCK_MILLIS;
                return true;
            }
            return false;
        }
    }

    public void recordSuccess(String username) {
        records.remove(key(username));
    }

    private static String key(String username) {
        return username.toLowerCase(Locale.ROOT);
    }
}