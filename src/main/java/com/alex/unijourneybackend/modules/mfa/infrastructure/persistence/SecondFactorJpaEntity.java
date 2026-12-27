package com.alex.unijourneybackend.modules.mfa.infrastructure.persistence;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import com.alex.unijourneybackend.common.infrastructure.persistence.VersionedJpaEntity;

import jakarta.persistence.CascadeType;
import jakarta.persistence.CollectionTable;
import jakarta.persistence.Column;
import jakarta.persistence.ElementCollection;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.OneToMany;
import jakarta.persistence.OrderBy;
import jakarta.persistence.OrderColumn;
import jakarta.persistence.Table;

/** Package-private accessors: only the adapter touches it. */
@Entity
@Table(name = "second_factors", schema = "auth")
public class SecondFactorJpaEntity extends VersionedJpaEntity {

    @Id
    @Column(name = "account_id")
    private UUID accountId;

    /** Encrypted, like {@link #pendingSecret} (AesGcmSecretCipher). */
    @Column(name = "totp_secret")
    private String totpSecret;

    @Column(name = "totp_enabled_at")
    private Instant totpEnabledAt;

    @Column(name = "last_step", nullable = false)
    private long lastStep;

    @Column(name = "pending_secret")
    private String pendingSecret;

    @Column(name = "failed_attempts", nullable = false)
    private int failedAttempts;

    @Column(name = "locked_until")
    private Instant lockedUntil;

    @ElementCollection
    @CollectionTable(name = "recovery_codes", schema = "auth", joinColumns = @JoinColumn(name = "account_id"))
    @OrderColumn(name = "position")
    private List<RecoveryCodeEmbeddable> recoveryCodes = new ArrayList<>();

    @OneToMany(cascade = CascadeType.ALL, orphanRemoval = true)
    @JoinColumn(name = "account_id", nullable = false, updatable = false)
    @OrderBy("createdAt")
    private List<PasskeyJpaEntity> passkeys = new ArrayList<>();

    protected SecondFactorJpaEntity() { }

    SecondFactorJpaEntity(UUID accountId) { this.accountId = accountId; }

    UUID getAccountId() { return accountId; }
    String getTotpSecret() { return totpSecret; }
    void setTotpSecret(String totpSecret) { this.totpSecret = totpSecret; }
    Instant getTotpEnabledAt() { return totpEnabledAt; }
    void setTotpEnabledAt(Instant totpEnabledAt) { this.totpEnabledAt = totpEnabledAt; }
    long getLastStep() { return lastStep; }
    void setLastStep(long lastStep) { this.lastStep = lastStep; }
    String getPendingSecret() { return pendingSecret; }
    void setPendingSecret(String pendingSecret) { this.pendingSecret = pendingSecret; }
    int getFailedAttempts() { return failedAttempts; }
    void setFailedAttempts(int failedAttempts) { this.failedAttempts = failedAttempts; }
    Instant getLockedUntil() { return lockedUntil; }
    void setLockedUntil(Instant lockedUntil) { this.lockedUntil = lockedUntil; }
    List<RecoveryCodeEmbeddable> getRecoveryCodes() { return recoveryCodes; }
    List<PasskeyJpaEntity> getPasskeys() { return passkeys; }
}
