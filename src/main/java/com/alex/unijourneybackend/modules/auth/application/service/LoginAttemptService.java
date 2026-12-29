package com.alex.unijourneybackend.modules.auth.application.service;

import java.time.Clock;
import java.time.Instant;
import java.util.Comparator;
import java.util.List;
import java.util.Objects;


import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.alex.unijourneybackend.common.events.application.port.out.DomainEventPublisher;
import com.alex.unijourneybackend.common.events.domain.model.DomainEvent;
import com.alex.unijourneybackend.modules.auth.application.policy.LoginPolicy;
import com.alex.unijourneybackend.modules.auth.application.port.out.KnownDevices;
import com.alex.unijourneybackend.modules.auth.application.port.out.LoginAttemptCounter;
import com.alex.unijourneybackend.modules.auth.application.readmodel.BlockedIpView;
import com.alex.unijourneybackend.modules.user.application.port.out.UserRepositoryPort;
import com.alex.unijourneybackend.modules.user.domain.event.AccountLockedEvent;
import com.alex.unijourneybackend.modules.user.domain.model.SignInPause;
import com.alex.unijourneybackend.modules.user.domain.model.User;

/**
 * Brute-force protection on two levels:
 * <ul>
 *   <li>per IP: shared counter (Redis). {@code maxAttempts} failures within {@code attemptWindow}
 *       block the IP for {@code lockDuration}. A successful login does not lift the block nor
 *       clear the count: an attacker with one valid account could otherwise interleave a
 *       successful login and keep guessing other people's passwords. It stops who tries a few
 *       passwords on many accounts; it is higher than the account's limit because a classroom
 *       behind one address (NAT) adds up its typing mistakes;</li>
 *   <li>per account: from {@link User#MAX_FAILED_LOGIN_ATTEMPTS} failures in a row, whatever the
 *       IP, password sign-ins pause for a growing time ({@link SignInPause}). The pause does not apply to
 *       a device the holder has already used ({@link KnownDevices}), which has its own count, nor to
 *       Google and GitHub, where no password of ours is guessed: who fails on
 *       purpose does not keep the holder out (OWASP ASVS 5.0, 6.1.1). Counter and pause are on the
 *       credentials, updated under a row lock so that
 *       concurrent failures neither lose increments nor conflict on the User version.</li>
 * </ul>
 * Thresholds and duration come from {@code unijourney.security.login.*} ({@link LoginPolicy}).
 */
@Service
public class LoginAttemptService {

    private static final String IP_KEY_PREFIX = "ip:";

    private final UserRepositoryPort port;
    private final DomainEventPublisher publisher;
    private final LoginAttemptCounter counter;
    private final KnownDevices devices;
    private final LoginPolicy policy;
    private final Clock clock;

    public LoginAttemptService(
        UserRepositoryPort port,
        DomainEventPublisher publisher,
        LoginAttemptCounter counter,
        KnownDevices devices,
        LoginPolicy policy,
        Clock clock
    ) {
        this.port = port;
        this.publisher = publisher;
        this.counter = counter;
        this.devices = devices;
        this.policy = policy;
        this.clock = clock;
    }

    /**
     * Whether a password sign-in to {@code username} from this device must be refused, right
     * password or not. The username as typed: the account found is the one the sign-in would use.
     *
     * @param deviceToken null if the device has none
     */
    @Transactional(readOnly = true)
    public boolean isPaused(String username, String deviceToken) {
        return port
            .findByUsername(Objects.requireNonNull(username))
            .filter(user -> user.isLocked()) // NOSONAR java:S1612
            .filter(user -> !devices.isKnown(user.getUsername(), deviceToken))
            .isPresent();
    }

    @Transactional
    public void onLoginFailure(String ip, String username, String deviceToken) {
        Objects.requireNonNull(username);
        // 1. per-IP attempts: one atomic Redis script (count, window, block)
        counter.recordFailure(ipKey(ip), policy.attemptWindow(), policy.maxAttempts(), policy.lockDuration());
        // 2. if the username exists, count the failure on the known device, or else on the account
        // (by its stored username: the one typed may differ in case)
        String account = port.findByUsername(username).map(User::getUsername).orElse(null);
        if (account == null) return;
        if (devices.isKnown(account, deviceToken)) {
            devices.recordFailure(account, deviceToken);
            return;
        }
        port
            .recordFailedLogin(account, clock.instant(), SignInPause::endOf)
            .filter(outcome -> outcome.failures() == User.MAX_FAILED_LOGIN_ATTEMPTS)   // told once, not at every pause
            .ifPresent(outcome -> publisher.publish(List.<DomainEvent>of(
                AccountLockedEvent.create(outcome.userId().toString(), outcome.username(), outcome.role()))));
    }

    /**
     * After a password sign-in. The per-IP count keeps running (see above). From a known device only that device's
     * failures are cleared: the account's are somebody else's, and clearing them at every
     * sign-in of the holder would give the guesser a fresh start.
     *
     * @param deviceToken the token the device came with, null for none
     */
    @Transactional
    public void onLoginSuccess(String username, String deviceToken) {
        Objects.requireNonNull(username);
        if (!devices.isKnown(username, deviceToken)) port.resetFailedLogins(username);
    }

    public boolean isIpBlocked(String ip) {
        return counter.isBlocked(ipKey(ip));
    }

    /** The IPs blocked now, the ones whose block ends last first. */
    public List<BlockedIpView> blockedIps() {
        Instant now = clock.instant();
        return counter
            .findBlocked(IP_KEY_PREFIX)
            .stream()
            .map(b -> new BlockedIpView(b.key().substring(IP_KEY_PREFIX.length()), now.plus(b.remaining())))
            .sorted(Comparator.comparing((BlockedIpView b) -> b.blockedUntil()).reversed()) // NOSONAR java:S1612
            .toList();
    }

    /** Lifts the block on the IP (and its failure count); false if it was not blocked. */
    public boolean unblockIp(String ip) {
        return counter.unblock(ipKey(ip));
    }

    private static String ipKey(String ip) {
        return IP_KEY_PREFIX + Objects.requireNonNull(ip, "ip must not be null");
    }


}
