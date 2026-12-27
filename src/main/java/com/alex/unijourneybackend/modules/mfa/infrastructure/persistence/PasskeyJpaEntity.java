package com.alex.unijourneybackend.modules.mfa.infrastructure.persistence;

import java.time.Instant;

import com.alex.unijourneybackend.modules.mfa.domain.model.Passkey;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

/** Written only through its second factor, whose row is locked and versioned. */
@Entity
@Table(name = "passkeys", schema = "auth")
public class PasskeyJpaEntity {

    @Id
    @Column(name = "credential_id", length = 1400)
    private String credentialId;

    @Column(name = "label", nullable = false, length = Passkey.MAX_LABEL)
    private String label;

    @Column(name = "attestation_object", nullable = false, columnDefinition = "text")
    private String attestationObject;

    @Column(name = "transports", nullable = false, length = 120)
    private String transports;

    @Column(name = "signature_count", nullable = false)
    private long signatureCount;

    @Column(name = "synced", nullable = false)
    private boolean synced;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    @Column(name = "last_used_at")
    private Instant lastUsedAt;

    protected PasskeyJpaEntity() { }

    PasskeyJpaEntity(Passkey passkey) {
        this.credentialId = passkey.id();
        this.label = passkey.label();
        this.attestationObject = passkey.attestationObject();
        this.transports = passkey.transports();
        this.synced = passkey.synced();
        this.createdAt = passkey.createdAt();
        used(passkey);
    }

    String getCredentialId() { return credentialId; }

    /** Only the counter and the time change after the registration. */
    final void used(Passkey passkey) {
        this.signatureCount = passkey.signatureCount();
        this.lastUsedAt = passkey.lastUsedAt();
    }

    Passkey toDomain() {
        return new Passkey(credentialId, label, attestationObject, transports, signatureCount, synced, createdAt, lastUsedAt);
    }
}
