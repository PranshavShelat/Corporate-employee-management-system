package cems.security;

import org.springframework.stereotype.Component;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Counts failed sign-ins per typed username, in memory. After {@value #LIMIT} failures within {@link #WINDOW}, that
 * username is refused for {@link #WINDOW} without its password being checked. Names that belong to nobody are counted
 * and refused the same way, so the refusal doesn't reveal which usernames exist. A successful sign-in clears the count.
 * The form login's failure and success handlers report each outcome; a wrong password and an unknown username are
 * the same failure there.
 */
@Component
public class LoginAttempts {
    public static final int LIMIT = 5;
    public static final Duration WINDOW = Duration.ofMinutes(15);
    private static final int MAX_TRACKED = 10_000;

    private final Map<String, Tally> tallies = new ConcurrentHashMap<>();
    private Clock clock = Clock.systemUTC();

    private static final class Tally {
        final Deque<Instant> failures = new ArrayDeque<>();
        Instant lockedUntil;
    }

    /** True if sign-ins for this username are refused right now. */
    public boolean locked(String username) {
        Tally tally = tallies.get(key(username));
        if (tally == null) return false;
        synchronized (tally) {
            return tally.lockedUntil != null && clock.instant().isBefore(tally.lockedUntil);
        }
    }

    /** Counts a failed sign-in with this typed username. */
    public void failed(String username) {
        if (tallies.size() >= MAX_TRACKED) forgetStale();
        Instant now = clock.instant();
        Tally tally = tallies.computeIfAbsent(key(username), k -> new Tally());
        synchronized (tally) {
            while (!tally.failures.isEmpty() && !tally.failures.peekFirst().isAfter(now.minus(WINDOW))) tally.failures.pollFirst();
            tally.failures.addLast(now);
            if (tally.failures.size() >= LIMIT) {
                tally.lockedUntil = now.plus(WINDOW);
                tally.failures.clear();
            }
        }
    }

    /** Clears the count after a successful sign-in with this typed username. */
    public void succeeded(String username) {
        tallies.remove(key(username));
    }

    /** Forgets every count. */
    public void clear() {
        tallies.clear();
    }

    /** Lets a test move time on. */
    public void setClock(Clock clock) {
        this.clock = clock;
    }

    private void forgetStale() {
        Instant now = clock.instant();
        tallies.entrySet().removeIf(e -> {
            synchronized (e.getValue()) {
                Tally t = e.getValue();
                boolean lockOver = t.lockedUntil == null || !now.isBefore(t.lockedUntil);
                boolean failuresOld = t.failures.isEmpty() || !t.failures.peekLast().isAfter(now.minus(WINDOW));
                return lockOver && failuresOld;
            }
        });
    }

    private static String key(String username) {
        return username == null ? "" : username.strip().toLowerCase(Locale.ROOT);
    }
}
