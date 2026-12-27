package com.alex.unijourneybackend.modules.mfa.domain;

import static com.alex.unijourneybackend.modules.mfa.domain.model.VerificationOutcome.ACCEPTED;
import static com.alex.unijourneybackend.modules.mfa.domain.model.VerificationOutcome.LOCKED;
import static com.alex.unijourneybackend.modules.mfa.domain.model.VerificationOutcome.NOT_ENROLLED;
import static com.alex.unijourneybackend.modules.mfa.domain.model.VerificationOutcome.WRONG;
import static org.assertj.core.api.Assertions.assertThat;

import java.time.Instant;
import java.util.List;
import java.util.Locale;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import com.alex.unijourneybackend.modules.mfa.domain.model.Passkey;
import com.alex.unijourneybackend.modules.mfa.domain.model.SecondFactor;
import com.alex.unijourneybackend.modules.mfa.domain.service.Totp;
import com.alex.unijourneybackend.modules.user.domain.valueobject.UserId;

class SecondFactorTest {

    private static final Instant NOW = Instant.parse("2026-12-28T10:00:00Z");

    private final byte[] secret = Totp.newSecret();
    private final SecondFactor factor = SecondFactor.none(UserId.newId());
    private List<String> codes;

    private String codeAt(Instant when) { return Totp.codeAt(secret, Totp.stepAt(when)); }

    /** Never one of the three codes valid around {@code when}. */
    private String wrongCodeAt(Instant when) {
        for (int i = 0; ; i++) {
            String code = "%06d".formatted(i);
            if (Totp.matchingStep(secret, code, when).isEmpty()) return code;
        }
    }

    @BeforeEach
    void enroll() {
        assertThat(factor.verifyTotp(secret, codeAt(NOW), NOW)).isEqualTo(NOT_ENROLLED);
        factor.startTotp("encrypted");
        assertThat(factor.enrolled()).isFalse();
        assertThat(factor.confirmTotp(secret, wrongCodeAt(NOW), NOW)).isFalse();
        assertThat(factor.confirmTotp(secret, codeAt(NOW), NOW)).isTrue();
        assertThat(factor.enrolled()).isTrue();
        codes = factor.replaceRecoveryCodes();
    }

    @Test
    void aCodeWorksOnceAndNoOlderOneAfterIt() {
        assertThat(factor.verifyTotp(secret, codeAt(NOW), NOW)).as("already used to confirm").isEqualTo(WRONG);

        Instant later = NOW.plusSeconds(60);
        assertThat(factor.verifyTotp(secret, codeAt(later), later)).isEqualTo(ACCEPTED);
        assertThat(factor.verifyTotp(secret, codeAt(later), later)).isEqualTo(WRONG);
        assertThat(factor.verifyTotp(secret, codeAt(later.minusSeconds(30)), later)).as("previous step, never used").isEqualTo(WRONG);
    }

    @Test
    void fiveWrongCodesLockBothMethodsForAWhile() {
        for (int i = 0; i < SecondFactor.ATTEMPTS_BEFORE_LOCK; i++)
            assertThat(factor.verifyTotp(secret, wrongCodeAt(NOW), NOW)).isEqualTo(WRONG);

        Instant later = NOW.plusSeconds(60);
        assertThat(factor.verifyTotp(secret, codeAt(later), later)).isEqualTo(LOCKED);
        assertThat(factor.useRecoveryCode(codes.getFirst(), later)).isEqualTo(LOCKED);

        Instant unlocked = NOW.plus(SecondFactor.LOCK);
        assertThat(factor.verifyTotp(secret, codeAt(unlocked), unlocked)).isEqualTo(ACCEPTED);
        assertThat(factor.snapshot().failedAttempts()).isZero();
    }

    @Test
    void afterAHundredFailuresOnlyARecoveryCodeOpens() {
        Instant now = NOW;
        for (int i = 0; i < SecondFactor.MAX_FAILURES; i++) {
            assertThat(factor.verifyTotp(secret, wrongCodeAt(now), now)).isEqualTo(WRONG);
            now = now.plus(SecondFactor.LOCK);
        }
        assertThat(factor.verifyTotp(secret, codeAt(now), now)).isEqualTo(LOCKED);
        assertThat(factor.useRecoveryCode(codes.getFirst(), now)).isEqualTo(ACCEPTED);
        assertThat(factor.verifyTotp(secret, codeAt(now), now)).isEqualTo(ACCEPTED);
    }

    @Test
    void recoveryCodesWorkOnceHoweverTheyAreTyped() {
        assertThat(codes).hasSize(10).doesNotHaveDuplicates().allMatch(c -> c.matches("([A-Z2-7]{4}-){3}[A-Z2-7]{4}"));
        String typed = codes.get(3).toLowerCase(Locale.ROOT).replace("-", " ").replace('o', '0').replace('b', '8');

        assertThat(factor.useRecoveryCode(typed, NOW)).isEqualTo(ACCEPTED);
        assertThat(factor.useRecoveryCode(codes.get(3), NOW)).isEqualTo(WRONG);
        assertThat(factor.recoveryCodesLeft()).isEqualTo(9);
        assertThat(factor.snapshot().recoveryCodes()).noneMatch(c -> codes.contains(c.hash()));
    }

    @Test
    void newRecoveryCodesReplaceTheOldOnes() {
        String old = codes.getFirst();
        List<String> fresh = factor.replaceRecoveryCodes();

        assertThat(factor.useRecoveryCode(old, NOW)).isEqualTo(WRONG);
        assertThat(factor.useRecoveryCode(fresh.getFirst(), NOW)).isEqualTo(ACCEPTED);
    }

    @Test
    void theOldSecretWorksUntilTheNewOneIsConfirmed() {
        factor.startTotp("new secret");
        Instant later = NOW.plusSeconds(60);
        assertThat(factor.totpSecret()).isEqualTo("encrypted");
        assertThat(factor.verifyTotp(secret, codeAt(later), later)).isEqualTo(ACCEPTED);
    }

    private static Passkey passkey(String id) {
        return new Passkey(id, "Laptop", "b2JqZWN0", "internal", 0, true, NOW, null);
    }

    @Test
    void theLastFactorCannotBeRemoved() {
        assertThat(factor.removeTotp()).isFalse();
        factor.addPasskey(passkey("a"));
        assertThat(factor.removeTotp()).isTrue();
        assertThat(factor.hasTotp()).isFalse();
        assertThat(factor.enrolled()).isTrue();
        assertThat(factor.removePasskey("a")).isFalse();

        factor.addPasskey(passkey("b"));
        assertThat(factor.removePasskey("a")).isTrue();
        assertThat(factor.passkeys()).extracting(Passkey::id).containsExactly("b");
    }

    @Test
    void withoutTheAppItsCodesAreWrongAndTheRecoveryCodesStillWork() {
        factor.addPasskey(passkey("a"));
        factor.removeTotp();
        assertThat(factor.verifyTotp(null, codeAt(NOW.plusSeconds(60)), NOW.plusSeconds(60))).isEqualTo(WRONG);
        assertThat(factor.useRecoveryCode(codes.getFirst(), NOW)).isEqualTo(ACCEPTED);
    }

    @Test
    void aPasskeyEndsTheLockOfTheCodes() {
        factor.addPasskey(passkey("a"));
        for (int i = 0; i < SecondFactor.ATTEMPTS_BEFORE_LOCK; i++) factor.useRecoveryCode("WRONG", NOW);
        assertThat(factor.useRecoveryCode(codes.getFirst(), NOW)).isEqualTo(LOCKED);

        factor.passkeyUsed(passkey("a").usedAt(NOW, 7));
        assertThat(factor.passkeys().getFirst().signatureCount()).isEqualTo(7);
        assertThat(factor.useRecoveryCode(codes.getFirst(), NOW)).isEqualTo(ACCEPTED);
    }

    @Test
    void thePasskeysAreLimited() {
        for (int i = 0; i < SecondFactor.MAX_PASSKEYS; i++) assertThat(factor.addPasskey(passkey("p" + i))).isTrue();
        assertThat(factor.addPasskey(passkey("one-more"))).isFalse();
    }
}
