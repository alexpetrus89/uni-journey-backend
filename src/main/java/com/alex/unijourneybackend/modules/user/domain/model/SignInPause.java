package com.alex.unijourneybackend.modules.user.domain.model;

import java.time.Duration;
import java.time.Instant;

/**
 * How long password sign-ins to an account stop after a series of failures.
 * <p>
 * A pause slows guessing down without closing the account: it ends by itself, it does not apply to a
 * device the holder has already used, and a reset link lifts it. It grows from one minute, doubling, to one hour. At
 * {@link #CEILING} failures in a row it lasts until the password is reset or an administrator lifts
 * it (NIST SP 800-63B-4, 3.2.2: at most 100 consecutive failures on an account).
 */
public final class SignInPause {

    /** Failures in a row that start the first pause. */
    public static final int THRESHOLD = 5;

    /** Failures in a row after which waiting is no longer enough. */
    public static final int CEILING = 100;

    static final Duration FIRST = Duration.ofMinutes(1);
    static final Duration LONGEST = Duration.ofHours(1);

    /** In practice "until somebody lifts it". */
    private static final Duration OPEN_ENDED = Duration.ofDays(3650);

    private SignInPause() {}

    /** End of the pause that {@code failures} in a row start at {@code at}; null if they start none. */
    public static Instant endOf(int failures, Instant at) {
        if (failures < THRESHOLD) return null;
        if (failures >= CEILING) return at.plus(OPEN_ENDED);
        // the shift is bounded: the pause reaches LONGEST long before it could overflow
        Duration pause = FIRST.multipliedBy(1L << Math.min(failures - THRESHOLD, 10));
        return at.plus(pause.compareTo(LONGEST) < 0 ? pause : LONGEST);
    }

    /** Whether a pause after {@code failures} in a row ends by itself. */
    public static boolean endsByItself(int failures) {
        return failures < CEILING;
    }
}
