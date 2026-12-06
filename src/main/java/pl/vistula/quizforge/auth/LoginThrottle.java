package pl.vistula.quizforge.auth;

import java.time.Duration;
import java.time.Instant;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import org.springframework.stereotype.Component;

/**
 * Simple brute-force protection: after 5 failed logins for the same e-mail,
 * that e-mail is locked for 5 minutes. Kept in memory (resets on restart), which is enough here.
 */
@Component
public class LoginThrottle {

    static final int MAX_FAILURES = 5;
    static final Duration LOCK_TIME = Duration.ofMinutes(5);

    private record Entry(int failures, Instant lockedUntil) {
    }

    private final Map<String, Entry> entries = new ConcurrentHashMap<>();

    public boolean isLocked(String email) {
        Entry e = entries.get(key(email));
        return e != null && e.lockedUntil() != null && Instant.now().isBefore(e.lockedUntil());
    }

    public void recordFailure(String email) {
        entries.compute(key(email), (k, old) -> {
            int failures = (old == null || isExpiredLock(old)) ? 1 : old.failures() + 1;
            Instant lockedUntil = failures >= MAX_FAILURES ? Instant.now().plus(LOCK_TIME) : null;
            return new Entry(failures, lockedUntil);
        });
    }

    public void recordSuccess(String email) {
        entries.remove(key(email));
    }

    private boolean isExpiredLock(Entry e) {
        return e.lockedUntil() != null && Instant.now().isAfter(e.lockedUntil());
    }

    private String key(String email) {
        return email == null ? "" : email.trim().toLowerCase();
    }
}
