package com.alex.unijourneybackend.modules.mfa.domain.model;

import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.OptionalInt;
import java.util.OptionalLong;
import java.util.stream.IntStream;
import java.util.stream.Stream;

import com.alex.unijourneybackend.modules.mfa.domain.service.Totp;
import com.alex.unijourneybackend.modules.user.domain.valueobject.UserId;

/**
 * The second factor of an account: its passkeys, its TOTP secret (encrypted, the plain one is passed
 * in when needed), the recovery codes and the wrong codes, shared by TOTP and recovery codes.
 * <ul>
 *   <li>a TOTP code is accepted once: its step must be later than the last accepted one;</li>
 *   <li>every {@link #ATTEMPTS_BEFORE_LOCK} wrong codes in a row nothing is accepted for {@link #LOCK};</li>
 *   <li>after {@link #MAX_FAILURES} in a row TOTP is off until a recovery code is used or the factor
 *       is reset (NIST SP 800-63B-4, 3.2.2).</li>
 *   <li>a passkey has no code to guess, so it works during a lock too, and ends it;</li>
 *   <li>the last of passkeys and TOTP cannot be removed: only a reset leaves the account without.</li>
 * </ul>
 */
public final class SecondFactor {

    public static final int RECOVERY_CODES = 10;
    public static final int ATTEMPTS_BEFORE_LOCK = 5;
    public static final Duration LOCK = Duration.ofMinutes(15);
    public static final int MAX_FAILURES = 100;
    public static final int MAX_PASSKEYS = 10;
    private static final long NO_STEP = -1;

    private final UserId accountId;
    private String totpSecret;
    private Instant totpEnabledAt;
    private long lastStep;
    private String pendingSecret;
    private int failedAttempts;
    private Instant lockedUntil;
    private final List<RecoveryCode> recoveryCodes;
    private final List<Passkey> passkeys;

    private SecondFactor(Snapshot s) {
        this.accountId = Objects.requireNonNull(s.accountId(), "accountId must not be null");
        this.totpSecret = s.totpSecret();
        this.totpEnabledAt = s.totpEnabledAt();
        this.lastStep = s.lastStep();
        this.pendingSecret = s.pendingSecret();
        this.failedAttempts = s.failedAttempts();
        this.lockedUntil = s.lockedUntil();
        this.recoveryCodes = new ArrayList<>(s.recoveryCodes());
        this.passkeys = new ArrayList<>(s.passkeys());
    }

    /** The whole state, for the persistence adapter. Secrets are encrypted. */
    public record Snapshot(
        UserId accountId,
        String totpSecret,
        Instant totpEnabledAt,
        long lastStep,
        String pendingSecret,
        int failedAttempts,
        Instant lockedUntil,
        List<RecoveryCode> recoveryCodes,
        List<Passkey> passkeys
    ) {
        public Snapshot {
            recoveryCodes = List.copyOf(recoveryCodes);
            passkeys = List.copyOf(passkeys);
        }
    }

    public static SecondFactor none(UserId accountId) {
        return new SecondFactor(new Snapshot(accountId, null, null, NO_STEP, null, 0, null, List.of(), List.of()));
    }

    public static SecondFactor restore(Snapshot snapshot) { return new SecondFactor(snapshot); }

    public Snapshot snapshot() {
        return new Snapshot(accountId, totpSecret, totpEnabledAt, lastStep, pendingSecret, failedAttempts, lockedUntil, recoveryCodes, passkeys);
    }

    // ----- queries

    public UserId accountId() { return accountId; }
    public boolean enrolled() { return hasTotp() || !passkeys.isEmpty(); }
    public boolean hasTotp() { return totpSecret != null; }
    public List<Passkey> passkeys() { return List.copyOf(passkeys); }
    public String totpSecret() { return totpSecret; }
    public Instant totpEnabledAt() { return totpEnabledAt; }
    public String pendingSecret() { return pendingSecret; }
    public int recoveryCodesLeft() { return (int) recoveryCodes.stream().filter(RecoveryCode::unused).count(); }

    // ----- enrollment

    /** A new secret waiting for its first code: the one in use, if any, works until then. */
    public void startTotp(String encryptedSecret) {
        pendingSecret = Objects.requireNonNull(encryptedSecret, "secret must not be null");
    }

    /**
     * The first code proves that the phone holds the pending secret, which takes the place of the
     * old one. Wrong codes don't count: whoever is here has the secret on screen.
     *
     * @return false if the code is wrong
     */
    public boolean confirmTotp(byte[] plainPendingSecret, String code, Instant now) {
        if (pendingSecret == null) return false;
        OptionalLong step = Totp.matchingStep(plainPendingSecret, code, now);
        if (step.isEmpty()) return false;
        totpSecret = pendingSecret;
        totpEnabledAt = now;
        lastStep = step.getAsLong();
        pendingSecret = null;
        clearFailures();
        return true;
    }

    /** @return false if the account already has {@link #MAX_PASSKEYS} */
    public boolean addPasskey(Passkey passkey) {
        if (passkeys.size() >= MAX_PASSKEYS) return false;
        passkeys.add(Objects.requireNonNull(passkey, "passkey must not be null"));
        return true;
    }

    /** @return false if it is the only factor left */
    public boolean removePasskey(String id) {
        if (!hasTotp() && passkeys.size() == 1) return false;
        passkeys.removeIf(passkey -> passkey.id().equals(id));
        return true;
    }

    /** @return false if it is the only factor left */
    public boolean removeTotp() {
        if (passkeys.isEmpty()) return false;
        totpSecret = null;
        totpEnabledAt = null;
        pendingSecret = null;
        lastStep = NO_STEP;
        return true;
    }

    /** New recovery codes, returned in clear this once; the old ones stop working. */
    public List<String> replaceRecoveryCodes() {
        List<String> codes = Stream.generate(RecoveryCode::newCode).limit(RECOVERY_CODES).toList();
        recoveryCodes.clear();
        codes.stream().map(RecoveryCode::of).forEach(recoveryCodes::add);
        return codes;
    }

    // ----- verification

    /** A signature of this passkey was verified: its new state takes the place of the old one. */
    public void passkeyUsed(Passkey used) {
        passkeys.replaceAll(passkey -> passkey.id().equals(used.id()) ? used : passkey);
        clearFailures();
    }

    /** @param plainSecret ignored if the account has no authenticator app: every code is wrong */
    public VerificationOutcome verifyTotp(byte[] plainSecret, String code, Instant now) {
        if (!enrolled()) return VerificationOutcome.NOT_ENROLLED;
        if (locked(now) || failedAttempts >= MAX_FAILURES) return VerificationOutcome.LOCKED;
        OptionalLong step = hasTotp() ? Totp.matchingStep(plainSecret, code, now) : OptionalLong.empty();
        if (step.isEmpty() || step.getAsLong() <= lastStep) return failed(now);
        lastStep = step.getAsLong();
        clearFailures();
        return VerificationOutcome.ACCEPTED;
    }

    public VerificationOutcome useRecoveryCode(String code, Instant now) {
        if (!enrolled()) return VerificationOutcome.NOT_ENROLLED;
        if (locked(now)) return VerificationOutcome.LOCKED;
        OptionalInt index = IntStream
            .range(0, recoveryCodes.size())
            .filter(i -> code != null && recoveryCodes.get(i).matches(code))
            .findFirst();
        if (index.isEmpty()) return failed(now);
        int i = index.getAsInt();
        recoveryCodes.set(i, recoveryCodes.get(i).usedAt(now));
        clearFailures();
        return VerificationOutcome.ACCEPTED;
    }

    // ----- private

    private boolean locked(Instant now) { return lockedUntil != null && now.isBefore(lockedUntil); }

    private VerificationOutcome failed(Instant now) {
        failedAttempts++;
        if (failedAttempts % ATTEMPTS_BEFORE_LOCK == 0) lockedUntil = now.plus(LOCK);
        return VerificationOutcome.WRONG;
    }

    private void clearFailures() {
        failedAttempts = 0;
        lockedUntil = null;
    }


}
