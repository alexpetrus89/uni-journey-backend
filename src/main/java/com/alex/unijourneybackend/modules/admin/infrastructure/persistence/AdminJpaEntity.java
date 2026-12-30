package com.alex.unijourneybackend.modules.admin.infrastructure.persistence;

import java.util.EnumSet;
import java.util.HashSet;
import java.util.Set;
import jakarta.persistence.CollectionTable;
import jakarta.persistence.ElementCollection;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import com.alex.unijourneybackend.modules.admin.domain.model.AdminPermission;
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

    /** At most one live row (unique partial index, V22). Never set by the application. */
    @Column(name = "super_admin", nullable = false, updatable = false)
    private boolean superAdmin;

    /**
     * Panels granted to an ordinary admin (V22); empty for the super admin, who has them all. Kept as text: during a
     * release, or after a way back, the table may name a panel of a newer version (docs/runbooks/release.md).
     */
    @ElementCollection(fetch = FetchType.LAZY)
    @CollectionTable(schema = "people", name = "admin_permissions", joinColumns = @JoinColumn(name = "admin_id"))
    @Column(name = "permission", nullable = false, length = 40)
    private Set<String> permissions = new HashSet<>();

    protected AdminJpaEntity() {}   // per Hibernate e per AdminTypeMapper (stesso package)

    public UUID getId() { return id; }
    public void setId(UUID id) { this.id = id; }
    public boolean isDeleted() { return deleted; }
    public void markDeleted() { this.deleted = true; }
    public AdminCodeEmbeddable getAdminCode() { return adminCode; }
    public void setAdminCode(AdminCodeEmbeddable adminCode) { this.adminCode = adminCode; }

    public boolean isSuperAdmin() { return superAdmin; }

    /** The panels this version knows; one it does not know is not granted. */
    public Set<AdminPermission> getPermissions() {
        Set<AdminPermission> known = EnumSet.allOf(AdminPermission.class);
        known.removeIf(permission -> !permissions.contains(permission.name()));
        return known;
    }

    /** Replaces the granted panels in place (Hibernate tracks the collection instance). */
    public void replacePermissions(Set<AdminPermission> granted) {
        permissions.clear();
        granted.forEach(permission -> permissions.add(permission.name()));
    }


}
