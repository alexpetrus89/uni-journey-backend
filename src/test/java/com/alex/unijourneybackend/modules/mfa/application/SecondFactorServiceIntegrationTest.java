package com.alex.unijourneybackend.modules.mfa.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.Base64;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.Callable;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.boot.jdbc.test.autoconfigure.AutoConfigureTestDatabase;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.context.annotation.Bean;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.postgresql.PostgreSQLContainer;

import com.alex.unijourneybackend.common.domain.exception.ErrorCode;
import com.alex.unijourneybackend.modules.mfa.application.api.SecondFactorException;
import com.alex.unijourneybackend.modules.mfa.application.service.SecondFactorService;
import com.alex.unijourneybackend.modules.mfa.domain.model.SecondFactorMethod;
import com.alex.unijourneybackend.modules.mfa.domain.model.VerificationOutcome;
import com.alex.unijourneybackend.modules.mfa.domain.service.Base32;
import com.alex.unijourneybackend.modules.mfa.domain.service.Totp;
import com.alex.unijourneybackend.modules.mfa.infrastructure.crypto.AesGcmSecretCipher;
import com.alex.unijourneybackend.modules.mfa.infrastructure.persistence.SecondFactorJpaRepository;
import com.alex.unijourneybackend.modules.mfa.infrastructure.persistence.SecondFactorPersistenceAdapter;
import com.alex.unijourneybackend.modules.user.application.api.AccountDirectory;
import com.alex.unijourneybackend.modules.user.application.api.AccountSummary;
import com.alex.unijourneybackend.modules.user.domain.valueobject.RoleType;
import com.alex.unijourneybackend.modules.user.domain.valueobject.UserId;

/** The second factor on a real Postgres, each call in its own transaction as in production. Requires Docker. */
@Testcontainers
@DataJpaTest(properties = {
    "spring.cloud.vault.enabled=false",
    "spring.config.on-not-found=ignore",
    "DB_URL=jdbc:postgresql://replaced-by-service-connection/unused",
    "spring.flyway.locations=classpath:db/migration,classpath:db/seed"
})
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
@Transactional(propagation = Propagation.NOT_SUPPORTED)
class SecondFactorServiceIntegrationTest {

    private static final String USERNAME = "ops.admin@unijourney.test";
    private static final UserId ACCOUNT = new UserId("adadadad-0000-4000-8000-000000000001");
    private static final Instant NOW = Instant.parse("2026-12-28T10:00:00Z");

    @Container
    @ServiceConnection
    static final PostgreSQLContainer POSTGRES = new PostgreSQLContainer("postgres:18.7-alpine");

    static final AccountDirectory ACCOUNTS = mock(AccountDirectory.class);

    @TestConfiguration
    static class Config {
        @Bean
        SecondFactorPersistenceAdapter adapter(SecondFactorJpaRepository repository) {
            return new SecondFactorPersistenceAdapter(repository);
        }

        @Bean
        SecondFactorService service(SecondFactorPersistenceAdapter adapter) {
            return new SecondFactorService(adapter, ACCOUNTS, new AesGcmSecretCipher(Base64.getEncoder().encodeToString(new byte[32])),
                content -> content, Clock.fixed(NOW, ZoneOffset.UTC));
        }
    }

    @Autowired private SecondFactorService service;
    @Autowired private JdbcTemplate jdbc;

    @BeforeEach
    void setUp() {
        jdbc.update("DELETE FROM auth.second_factors");
        account(RoleType.ADMIN);
    }

    private static void account(RoleType role) {
        AccountSummary account = new AccountSummary(ACCOUNT, USERNAME, "Laura", "Conti", LocalDate.of(1986, 9, 12), 40,
            "CNTLRA86P52A662K", null, "-", "-", "-", "-", Set.of(role));
        when(ACCOUNTS.requireByUsername(any())).thenReturn(account);
        when(ACCOUNTS.findByUsername(any())).thenReturn(Optional.of(account));
    }

    private byte[] secret;

    private List<String> enroll() {
        secret = Base32.decode(service.startTotp(USERNAME, false).secret());
        // the previous step's code: the current one stays free for the test
        return service.confirmTotp(USERNAME, Totp.codeAt(secret, Totp.stepAt(NOW) - 1), false).orElseThrow();
    }

    private String currentCode() { return Totp.codeAt(secret, Totp.stepAt(NOW)); }

    @Test
    void enrollmentStoresNoSecretInClear() {
        List<String> codes = enroll();

        assertThat(service.enrolled(USERNAME)).isTrue();
        assertThat(service.describe(USERNAME)).hasValueSatisfying(view -> {
            assertThat(view.totpEnabledAt()).isEqualTo(NOW);
            assertThat(view.recoveryCodesLeft()).isEqualTo(10);
        });
        assertThat(jdbc.queryForObject("SELECT totp_secret FROM auth.second_factors", String.class))
            .startsWith("v1:").doesNotContain(Base32.encode(secret));
        assertThat(jdbc.queryForList("SELECT code_hash FROM auth.recovery_codes", String.class)).hasSize(10).doesNotContainAnyElementsOf(codes);
    }

    @Test
    void aPasswordAloneCannotReplaceTheFactor() {
        enroll();
        for (org.assertj.core.api.ThrowableAssert.ThrowingCallable attempt : List.<org.assertj.core.api.ThrowableAssert.ThrowingCallable>of(
            () -> service.startTotp(USERNAME, false),
            () -> service.confirmTotp(USERNAME, "000000", false),
            () -> service.replaceRecoveryCodes(USERNAME, false)))
            assertThatThrownBy(attempt).isInstanceOfSatisfying(SecondFactorException.class,
                e -> assertThat(e.getCode()).isEqualTo(ErrorCode.SECOND_FACTOR_REQUIRED));
        assertThat(service.startTotp(USERNAME, true).secret()).isNotBlank();
    }

    @Test
    void onlyAdministratorsEnroll() {
        account(RoleType.STUDENT);
        assertThatThrownBy(() -> service.startTotp(USERNAME, false)).isInstanceOfSatisfying(SecondFactorException.class,
            e -> assertThat(e.getCode()).isEqualTo(ErrorCode.ACCESS_DENIED));
    }

    @Test
    void theSameCodeSentTwiceAtOncePassesOnce() throws Exception {
        enroll();
        String code = currentCode();
        assertThat(inParallel(8, () -> service.verify(USERNAME, SecondFactorMethod.TOTP, code)))
            .containsOnlyOnce(VerificationOutcome.ACCEPTED);
    }

    @Test
    void noWrongAttemptIsLostWhenTheyArriveTogether() throws Exception {
        enroll();
        List<VerificationOutcome> outcomes = inParallel(8, () -> service.verify(USERNAME, SecondFactorMethod.RECOVERY_CODE, "WRONG"));

        assertThat(outcomes.stream().filter(VerificationOutcome.WRONG::equals)).hasSize(5);
        assertThat(outcomes.stream().filter(VerificationOutcome.LOCKED::equals)).hasSize(3);
        assertThat(service.verify(USERNAME, SecondFactorMethod.TOTP, currentCode())).isEqualTo(VerificationOutcome.LOCKED);
    }

    @Test
    void recoveryCodeThenReset() {
        String code = enroll().getFirst();
        assertThat(service.verify(USERNAME, SecondFactorMethod.RECOVERY_CODE, code)).isEqualTo(VerificationOutcome.ACCEPTED);
        assertThat(service.verify(USERNAME, SecondFactorMethod.RECOVERY_CODE, code)).isEqualTo(VerificationOutcome.WRONG);

        assertThat(service.reset(ACCOUNT)).isTrue();
        assertThat(service.reset(ACCOUNT)).isFalse();
        assertThat(service.enrolled(ACCOUNT)).isFalse();
        assertThat(jdbc.queryForObject("SELECT count(*) FROM auth.recovery_codes WHERE account_id = ?", Long.class, ACCOUNT.id())).isZero();
        assertThat(service.verify(USERNAME, SecondFactorMethod.TOTP, currentCode())).isEqualTo(VerificationOutcome.NOT_ENROLLED);
    }

    private static <T> List<T> inParallel(int times, Callable<T> task) throws Exception {
        try (ExecutorService pool = Executors.newFixedThreadPool(times)) {
            List<Future<T>> futures = pool.invokeAll(java.util.Collections.nCopies(times, task));
            List<T> results = new java.util.ArrayList<>();
            for (Future<T> future : futures) results.add(future.get());
            return results;
        }
    }
}
