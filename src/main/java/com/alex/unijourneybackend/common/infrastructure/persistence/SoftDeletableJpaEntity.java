package com.alex.unijourneybackend.common.infrastructure.persistence;

import jakarta.persistence.Column;
import jakarta.persistence.MappedSuperclass;

@MappedSuperclass
public abstract class SoftDeletableJpaEntity extends AuditableJpaEntity {

    @Column(name = "deleted", nullable = false) private boolean deleted = false;
    public boolean isDeleted() { return deleted; }
    public void setDeleted(boolean deleted) { this.deleted = deleted; }

    /**
     * Soft delete through a normal versioned UPDATE. Preferred over {@code repository.delete(...)}
     * for JOINED hierarchies: there Hibernate would also issue a hard DELETE on the subclass table.
     */
    public void markDeleted() { this.deleted = true; }


}
