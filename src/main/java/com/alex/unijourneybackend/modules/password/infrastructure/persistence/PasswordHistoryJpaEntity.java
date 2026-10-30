package com.alex.unijourneybackend.modules.password.infrastructure.persistence;

import java.time.Instant;

import com.alex.unijourneybackend.common.infrastructure.persistence.VersionedJpaEntity;
import com.alex.unijourneybackend.modules.user.infrastructure.persistence.CredentialsJpaEntity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;

@Entity
@Table(name = "PASSWORD_HISTORY", schema = "auth")
public class PasswordHistoryJpaEntity extends VersionedJpaEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false)
    private String encodedPassword;

    @Column(nullable = false)
    private Instant changedAt;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "credentials", nullable = false)   // stesso nome colonna dell'originale
    private CredentialsJpaEntity credentials;

    protected PasswordHistoryJpaEntity() { }               // per Hibernate

    public PasswordHistoryJpaEntity(CredentialsJpaEntity credentials, String encodedPassword, Instant changedAt) {
        this.credentials = credentials;
        this.encodedPassword = encodedPassword;
        this.changedAt = changedAt;
    }

    // =========================
    // Accessors (nessun setter: una riga di history non si modifica mai)
    // =========================
    public Long getId() { return id; }
    public CredentialsJpaEntity getCredentials() { return credentials; }
    public String getEncodedPassword() { return encodedPassword; }
    public Instant getChangedAt() { return changedAt; }

    // =========================
    // Equality
    // =========================
    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        return o instanceof PasswordHistoryJpaEntity that && id != null && id.equals(that.id);
    }

    @Override
    public int hashCode() { return getClass().hashCode(); }


}