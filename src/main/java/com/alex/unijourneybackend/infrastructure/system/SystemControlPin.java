package com.alex.unijourneybackend.infrastructure.system;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.regex.Pattern;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import com.alex.unijourneybackend.common.domain.exception.ErrorCode;

/**
 * The 6-digit PIN that restart and shutdown of the server ask for, on top of the ADMIN role.
 * <p>
 * It comes from Vault ({@code SYSTEM_CONTROL_PIN} in {@code secret/uni-journey/backend}), never from
 * the repository: six digits are a million combinations, found at once from a hash. Without a valid
 * PIN configured the two operations are off. Wrong PINs are counted per account: after
 * {@link #MAX_FAILURES} within {@link #WINDOW} the account is refused until the window has passed,
 * even with the right PIN. The count lives in this instance's memory: these operations stop the
 * instance anyway.
 */
@Component
public class SystemControlPin {

    static final int MAX_FAILURES = 5;
    static final Duration WINDOW = Duration.ofMinutes(15);
    private static final Pattern SIX_DIGITS = Pattern.compile("\\d{6}");
    private static final Logger log = LoggerFactory.getLogger(SystemControlPin.class);

    private final byte[] pin;
    private final Clock clock;
    private final Map<String, Deque<Instant>> failures = new ConcurrentHashMap<>();

    @Autowired
    public SystemControlPin(@Value("${app.system.control-pin:}") String pin) {
        this(pin, Clock.systemUTC());
    }

    SystemControlPin(String pin, Clock clock) {
        this.clock = clock;
        if (pin == null || pin.isBlank()) {
            this.pin = null;
            log.info("No system PIN configured (SYSTEM_CONTROL_PIN): restart and shutdown from the admin page are off");
        } else if (!SIX_DIGITS.matcher(pin).matches()) {
            this.pin = null;
            log.error("The system PIN (SYSTEM_CONTROL_PIN) must be exactly 6 digits: restart and shutdown are off");
        } else {
            this.pin = pin.getBytes(StandardCharsets.UTF_8);
        }
    }

    /** Throws {@link SystemPinException} unless {@code candidate} is the PIN and {@code account} may try. */
    public void verify(String account, String candidate) {
        if (pin == null) throw new SystemPinException(ErrorCode.SYSTEM_PIN_NOT_CONFIGURED);
        String key = account == null ? "" : account;
        Deque<Instant> recent = failures.computeIfAbsent(key, k -> new ArrayDeque<>());
        synchronized (recent) {
            Instant now = clock.instant();
            while (!recent.isEmpty() && recent.peekFirst().isBefore(now.minus(WINDOW))) recent.pollFirst();
            if (recent.size() >= MAX_FAILURES) throw new SystemPinException(ErrorCode.SYSTEM_PIN_LOCKED);

            byte[] given = candidate == null ? new byte[0] : candidate.getBytes(StandardCharsets.UTF_8);
            if (!MessageDigest.isEqual(pin, given)) {   // constant time: no hint from the response time
                recent.addLast(now);
                log.warn("Wrong system PIN ({} of {} within {} min)", recent.size(), MAX_FAILURES, WINDOW.toMinutes());
                throw new SystemPinException(ErrorCode.SYSTEM_PIN_INVALID);
            }
            recent.clear();
        }
    }
}
