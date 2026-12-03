package com.alex.unijourneybackend.modules.admin.infrastructure.persistence;

import java.util.UUID;

import org.hibernate.annotations.SQLRestriction;

import com.alex.unijourneybackend.modules.admin.infrastructure.persistence.embeddable.AdminCodeEmbeddable;

import jakarta.persistence.Column;
import jakarta.persistence.Embedded;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

/** Administrator profile; the primary key is the account id (FK to auth.users), referenced by id only. */
@Entity
@Table(name = "ADMINS", schema = "people")
@SQLRestriction("deleted = false")   // removed profiles are soft deleted (V12)
public class AdminJpaEntity {

    @Id
    @Column(name = "id", nullable = false, updatable = false)
    private UUID id;

    @Column(name = "deleted", nullable = false)
    private boolean deleted;

    @Embedded
    private AdminCodeEmbeddable adminCode;

    protected AdminJpaEntity() { }   // per Hibernate e per AdminTypeMapper (stesso package)

    public UUID getId() { return id; }
    public void setId(UUID id) { this.id = id; }
    public boolean isDeleted() { return deleted; }
    public void markDeleted() { this.deleted = true; }
    public AdminCodeEmbeddable getAdminCode() { return adminCode; }
    public void setAdminCode(AdminCodeEmbeddable adminCode) { this.adminCode = adminCode; }


}
