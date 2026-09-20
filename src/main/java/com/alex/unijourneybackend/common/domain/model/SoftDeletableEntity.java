package com.alex.unijourneybackend.common.domain.model;


import java.io.Serializable;

import jakarta.persistence.Column;
import jakarta.persistence.MappedSuperclass;

@MappedSuperclass
public abstract class SoftDeletableEntity<I extends Serializable>
        extends AuditableEntity<I> {

    @Column(name = "deleted", nullable = false)
    private boolean deleted = false;

    public boolean isDeleted() {
        return deleted;
    }

    protected void markDeleted() {
        this.deleted = true;
    }

    protected void markUndeleted() {
        this.deleted = false;
    }

    @Override
    public boolean equals(Object obj) {
        if (this == obj) return true;
        if (obj == null || getClass() != obj.getClass()) return false;
        SoftDeletableEntity<?> other = (SoftDeletableEntity<?>) obj;
        return getId() != null && getId().equals(other.getId());
    }

    @Override
    public int hashCode() {
        return 31 * getClass().hashCode() + (getId() != null ? getId().hashCode() : 0);
    }


}
