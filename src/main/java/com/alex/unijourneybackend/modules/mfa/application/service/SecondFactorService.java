package com.alex.unijourneybackend.modules.mfa.application.service;

import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.Duration;
import java.util.List;
import java.util.Optional;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.alex.unijourneybackend.common.domain.exception.ErrorCode;
import com.alex.unijourneybackend.modules.mfa.application.api.PasskeyChallenge;
import com.alex.unijourneybackend.modules.mfa.application.api.PasskeyOptions;
import com.alex.unijourneybackend.modules.mfa.application.api.PasskeyView;
import com.alex.unijourneybackend.modules.mfa.application.api.SecondFactorException;
import com.alex.unijourneybackend.modules.mfa.application.api.SecondFactorView;
import com.alex.unijourneybackend.modules.mfa.application.api.SecondFactors;
import com.alex.unijourneybackend.modules.mfa.application.api.TotpSetup;
import com.alex.unijourneybackend.modules.mfa.application.port.out.PasskeyCeremonyPort;
import com.alex.unijourneybackend.modules.mfa.application.port.out.QrCodePort;
import com.alex.unijourneybackend.modules.mfa.application.port.out.SecondFactorRepositoryPort;
import com.alex.unijourneybackend.modules.mfa.application.port.out.SecretCipherPort;
import com.alex.unijourneybackend.modules.mfa.domain.model.Passkey;
import com.alex.unijourneybackend.modules.mfa.domain.model.SecondFactor;
import com.alex.unijourneybackend.modules.mfa.domain.model.SecondFactorMethod;
import com.alex.unijourneybackend.modules.mfa.domain.model.VerificationOutcome;
import com.alex.unijourneybackend.modules.mfa.domain.service.Base32;
import com.alex.unijourneybackend.modules.mfa.domain.service.Totp;
import com.alex.unijourneybackend.modules.user.application.api.AccountDirectory;
import com.alex.unijourneybackend.modules.user.application.api.AccountSummary;
import com.alex.unijourneybackend.modules.user.domain.valueobject.RoleType;
import com.alex.unijourneybackend.modules.user.domain.valueobject.UserId;

/**
 * The transactions of the second factor. A refused attempt is returned, not thrown: the exception
 * would roll back the count of the wrong codes. The handlers turn it into an error after the commit.
 */
@Service
public class SecondFactorService implements SecondFactors {

    private static final String ISSUER = "UniJourney";

    /** How long the holder has to answer: the same time the browser is given in the options. */
    private static final Duration CHALLENGE_LIFETIME = Duration.ofMinutes(5);

    private final SecondFactorRepositoryPort factors;
    private final AccountDirectory accounts;
    private final SecretCipherPort cipher;
    private final QrCodePort qrCodes;
    private final PasskeyCeremonyPort passkeys;
    private final Clock clock;

    public SecondFactorService(
        SecondFactorRepositoryPort factors,
        AccountDirectory accounts,
        SecretCipherPort cipher,
        QrCodePort qrCodes,
        PasskeyCeremonyPort passkeys,
        Clock clock
    ) {
        this.factors = factors;
        this.accounts = accounts;
        this.cipher = cipher;
        this.qrCodes = qrCodes;
        this.passkeys = passkeys;
        this.clock = clock;
    }

    // ----- SecondFactors

    @Override
    @Transactional(readOnly = true)
    public boolean enrolled(UserId accountId) { return factors.isEnrolled(accountId); }

    @Override
    @Transactional(readOnly = true)
    public boolean enrolled(String username) {
        return accounts.findByUsername(username).filter(account -> factors.isEnrolled(account.id())).isPresent();
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<SecondFactorView> describe(String username) {
        return accounts
            .findByUsername(username)
            .flatMap(account -> factors.find(account.id()))
            .filter(SecondFactor::enrolled)
            .map(factor -> new SecondFactorView(factor.totpEnabledAt(), factor.recoveryCodesLeft(), factor.passkeys().stream()
                .map(p -> new PasskeyView(p.id(), p.label(), p.synced(), p.createdAt(), p.lastUsedAt())).toList()));
    }

    // ----- use cases

    /**
     * @param proved whether the session has just proved the second factor: without it only a first
     *               enrollment is allowed, or a stolen password would be enough to replace the phone
     */
    @Transactional
    public TotpSetup startTotp(String username, boolean proved) {
        AccountSummary account = administrator(username);
        SecondFactor factor = factors.findForUpdate(account.id()).orElseGet(() -> SecondFactor.none(account.id()));
        requireProof(factor, proved);
        byte[] secret = Totp.newSecret();
        factor.startTotp(cipher.encrypt(account.id(), secret));
        factors.save(factor);
        String base32 = Base32.encode(secret);
        return new TotpSetup(base32, qrCodes.svgDataUri(otpauthUri(account.username(), base32)));
    }

    /** The new recovery codes, empty if the code is wrong. */
    @Transactional
    public Optional<List<String>> confirmTotp(String username, String code, boolean proved) {
        AccountSummary account = administrator(username);
        SecondFactor factor = factors.findForUpdate(account.id()).orElseGet(() -> SecondFactor.none(account.id()));
        requireProof(factor, proved);
        if (factor.pendingSecret() == null) throw new SecondFactorException(ErrorCode.STATE_CONFLICT);
        if (!factor.confirmTotp(cipher.decrypt(account.id(), factor.pendingSecret()), code, clock.instant()))
            return Optional.empty();
        List<String> codes = factor.replaceRecoveryCodes();
        factors.save(factor);
        return Optional.of(codes);
    }

    // ----- passkeys

    /** @param proved as in {@link #startTotp}; not needed to verify */
    @Transactional(readOnly = true)
    public PasskeyOptions passkeyOptions(String username, PasskeyChallenge.Purpose purpose, boolean proved) {
        boolean registration = purpose == PasskeyChallenge.Purpose.REGISTRATION;
        AccountSummary account = registration ? administrator(username) : accounts.requireByUsername(username);
        SecondFactor factor = factors.find(account.id()).orElseGet(() -> SecondFactor.none(account.id()));
        String challenge = passkeys.newChallenge();
        String options;
        if (registration) {
            requireProof(factor, proved);
            options = passkeys.creationOptions(holder(account), factor.passkeys(), challenge);
        } else {
            if (factor.passkeys().isEmpty()) throw new SecondFactorException(ErrorCode.SECOND_FACTOR_INVALID);
            options = passkeys.requestOptions(holder(account), factor.passkeys(), challenge);
        }
        return new PasskeyOptions(new PasskeyChallenge(purpose, challenge, clock.instant().plus(CHALLENGE_LIFETIME)), options);
    }

    /**
     * Adds the passkey the authenticator has just created.
     *
     * @return the recovery codes if it is the first factor of the account, otherwise none: the ones
     *         already saved keep working
     */
    @Transactional
    public List<String> registerPasskey(String username, String label, PasskeyChallenge challenge, String answer, boolean proved) {
        AccountSummary account = administrator(username);
        SecondFactor factor = factors.findForUpdate(account.id()).orElseGet(() -> SecondFactor.none(account.id()));
        requireProof(factor, proved);
        boolean first = !factor.enrolled();
        requireValid(challenge, PasskeyChallenge.Purpose.REGISTRATION);
        Passkey passkey = passkeys.register(holder(account), challenge.value(), answer, label, clock.instant())
            .orElseThrow(() -> new SecondFactorException(ErrorCode.SECOND_FACTOR_INVALID));
        if (!factor.addPasskey(passkey)) throw new SecondFactorException(ErrorCode.SECOND_FACTOR_TOO_MANY_PASSKEYS);
        List<String> codes = first ? factor.replaceRecoveryCodes() : List.of();
        factors.save(factor);
        return codes;
    }

    /** A wrong signature is not counted: there is nothing to guess. */
    @Transactional
    public void verifyPasskey(String username, PasskeyChallenge challenge, String answer) {
        AccountSummary account = accounts.requireByUsername(username);
        SecondFactor factor = factors.findForUpdate(account.id()).orElseGet(() -> SecondFactor.none(account.id()));
        requireValid(challenge, PasskeyChallenge.Purpose.VERIFICATION);
        factor.passkeyUsed(passkeys.verify(holder(account), factor.passkeys(), challenge.value(), answer, clock.instant())
            .orElseThrow(() -> new SecondFactorException(ErrorCode.SECOND_FACTOR_INVALID)));
        factors.save(factor);
    }

    /** @return false if there is no such passkey */
    @Transactional
    public boolean removePasskey(String username, String passkeyId, boolean proved) {
        SecondFactor factor = enrolledFactor(username, proved);
        if (factor.passkeys().stream().noneMatch(passkey -> passkey.id().equals(passkeyId))) return false;
        if (!factor.removePasskey(passkeyId)) throw new SecondFactorException(ErrorCode.SECOND_FACTOR_LAST);
        factors.save(factor);
        return true;
    }

    @Transactional
    public void removeTotp(String username, boolean proved) {
        SecondFactor factor = enrolledFactor(username, proved);
        if (!factor.removeTotp()) throw new SecondFactorException(ErrorCode.SECOND_FACTOR_LAST);
        factors.save(factor);
    }

    // ----- recovery codes, verification, reset

    @Transactional
    public List<String> replaceRecoveryCodes(String username, boolean proved) {
        SecondFactor factor = enrolledFactor(username, proved);
        List<String> codes = factor.replaceRecoveryCodes();
        factors.save(factor);
        return codes;
    }

    @Transactional
    public VerificationOutcome verify(String username, SecondFactorMethod method, String code) {
        AccountSummary account = accounts.requireByUsername(username);
        SecondFactor factor = factors.findForUpdate(account.id()).orElseGet(() -> SecondFactor.none(account.id()));
        if (!factor.enrolled()) return VerificationOutcome.NOT_ENROLLED;
        VerificationOutcome outcome = switch (method) {
            case TOTP -> factor.verifyTotp(factor.hasTotp() ? cipher.decrypt(account.id(), factor.totpSecret()) : null, code, clock.instant());
            case RECOVERY_CODE -> factor.useRecoveryCode(code, clock.instant());
            case PASSKEY -> throw new SecondFactorException(ErrorCode.SECOND_FACTOR_INVALID);   // not a code: verifyPasskey
        };
        if (outcome != VerificationOutcome.LOCKED) factors.save(factor);
        return outcome;
    }

    /** Forgets the factor: the holder enrolls again at the next sign-in. False if there was none. */
    @Transactional
    public boolean reset(UserId accountId) { return factors.delete(accountId); }

    // ----- private

    private AccountSummary administrator(String username) {
        AccountSummary account = accounts.requireByUsername(username);
        if (!account.hasRole(RoleType.ADMIN)) throw new SecondFactorException(ErrorCode.ACCESS_DENIED);
        return account;
    }

    private SecondFactor enrolledFactor(String username, boolean proved) {
        SecondFactor factor = factors
            .findForUpdate(administrator(username).id())
            .filter(SecondFactor::enrolled)
            .orElseThrow(() -> new SecondFactorException(ErrorCode.SECOND_FACTOR_SETUP_REQUIRED));
        requireProof(factor, proved);
        return factor;
    }

    private void requireValid(PasskeyChallenge challenge, PasskeyChallenge.Purpose purpose) {
        if (challenge == null || !challenge.validFor(purpose, clock.instant()))
            throw new SecondFactorException(ErrorCode.SECOND_FACTOR_INVALID);
    }

    private static PasskeyCeremonyPort.Holder holder(AccountSummary account) {
        return new PasskeyCeremonyPort.Holder(account.id(), account.username(), account.firstName() + " " + account.lastName());
    }

    private static void requireProof(SecondFactor factor, boolean proved) {
        if (factor.enrolled() && !proved) throw new SecondFactorException(ErrorCode.SECOND_FACTOR_STEP_UP);
    }

    /** Key URI format read by the authenticator apps. */
    private static String otpauthUri(String username, String secret) {
        return "otpauth://totp/%s:%s?secret=%s&issuer=%s&algorithm=SHA1&digits=%d&period=%d"
            .formatted(ISSUER, URLEncoder.encode(username, StandardCharsets.UTF_8), secret, ISSUER, Totp.DIGITS, Totp.PERIOD_SECONDS);
    }


}
