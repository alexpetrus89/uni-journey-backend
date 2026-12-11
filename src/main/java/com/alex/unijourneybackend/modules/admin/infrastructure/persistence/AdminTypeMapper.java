package com.alex.unijourneybackend.modules.admin.infrastructure.persistence;

import org.springframework.stereotype.Component;

import com.alex.unijourneybackend.modules.admin.domain.model.Admin;
import com.alex.unijourneybackend.modules.admin.domain.valueobject.AdminCode;
import com.alex.unijourneybackend.modules.admin.infrastructure.persistence.embeddable.AdminCodeEmbeddable;
import com.alex.unijourneybackend.modules.user.domain.valueobject.UserId;

/** Administrator profile: domain <-> JPA. */
@Component
public class AdminTypeMapper {

    public AdminJpaEntity newEntity() { return new AdminJpaEntity(); }

    public Admin toDomain(AdminJpaEntity entity) {
        return Admin.restore(new UserId(entity.getId()), new AdminCode(entity.getAdminCode().value()),
            entity.isSuperAdmin(), entity.getPermissions());   // qui gira la validazione
    }

    public void copyInto(Admin admin, AdminJpaEntity entity) {
        if (entity.getId() == null) entity.setId(admin.getId().id());
        entity.setAdminCode(new AdminCodeEmbeddable(admin.getAdminCode().value()));
        // the super admin's permissions are implicit: nothing stored for him
        if (!admin.isSuperAdmin()) entity.replacePermissions(admin.getPermissions());
    }


}
