package com.alex.unijourneybackend.modules.professor.infrastructure.persistence;

import java.time.Instant;
import java.util.UUID;

import com.alex.unijourneybackend.common.infrastructure.persistence.VersionedJpaEntity;
import com.alex.unijourneybackend.modules.user.domain.model.User;

import jakarta.persistence.Access;
import jakarta.persistence.AccessType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;

@Entity
@Access(AccessType.FIELD)
@Table(
    name = "PROFESSOR_INVITATIONS",
    schema = "people",
    uniqueConstraints = @UniqueConstraint(name = "uq_professor_invitation_code_hash", columnNames = "code_hash")
)
public class ProfessorInvitationJpaEntity extends VersionedJpaEntity {

    /** SHA-256 in esadecimale. */
    public static final int CODE_HASH_LENGTH = 64;

    @Id
    @Column(name = "id", nullable = false, updatable = false)
    private UUID id;

    @Column(name = "code_hash", nullable = false, updatable = false, length = CODE_HASH_LENGTH)
    private String codeHash;

    @Column(name = "email", nullable = false, updatable = false, length = User.USERNAME_MAX_LENGTH)
    private String email;

    @Column(name = "issued_by", nullable = false, updatable = false, length = User.USERNAME_MAX_LENGTH)
    private String issuedBy;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Column(name = "expires_at", nullable = false, updatable = false)
    private Instant expiresAt;

    @Column(name = "used_at")
    private Instant usedAt;

    protected ProfessorInvitationJpaEntity() { }   // per Hibernate e per l'adapter (stesso package)

    static ProfessorInvitationJpaEntity create(UUID id, String codeHash, String email, String issuedBy,
                                               Instant createdAt, Instant expiresAt) {
        ProfessorInvitationJpaEntity entity = new ProfessorInvitationJpaEntity();
        entity.id = id;
        entity.codeHash = codeHash;
        entity.email = email;
        entity.issuedBy = issuedBy;
        entity.createdAt = createdAt;
        entity.expiresAt = expiresAt;
        return entity;
    }

    public UUID getId() { return id; }
    public String getCodeHash() { return codeHash; }
    public String getEmail() { return email; }
    public String getIssuedBy() { return issuedBy; }
    public Instant getCreatedAt() { return createdAt; }
    public Instant getExpiresAt() { return expiresAt; }
    public Instant getUsedAt() { return usedAt; }

    /** L'unico campo che cambia dopo l'emissione. */
    void setUsedAt(Instant usedAt) { this.usedAt = usedAt; }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        return o instanceof ProfessorInvitationJpaEntity that && id != null && id.equals(that.id);
    }

    @Override
    public int hashCode() { return getClass().hashCode(); }
}
