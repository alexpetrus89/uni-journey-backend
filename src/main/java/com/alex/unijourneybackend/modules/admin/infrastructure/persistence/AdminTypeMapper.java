package com.alex.unijourneybackend.modules.admin.infrastructure.persistence;

import org.springframework.stereotype.Component;

import com.alex.unijourneybackend.modules.admin.domain.model.Admin;
import com.alex.unijourneybackend.modules.admin.domain.valueobject.AdminCode;
import com.alex.unijourneybackend.modules.admin.infrastructure.persistence.embeddable.AdminCodeEmbeddable;
import com.alex.unijourneybackend.modules.user.infrastructure.persistence.UserMapper;
import com.alex.unijourneybackend.modules.user.infrastructure.persistence.UserTypeMapper;

@Component
public class AdminTypeMapper implements UserTypeMapper<AdminJpaEntity, Admin> {

    private final UserMapper userMapper;

    public AdminTypeMapper(UserMapper userMapper) {
        this.userMapper = userMapper;
    }

    @Override public Class<AdminJpaEntity> entityType() { return AdminJpaEntity.class; }
    @Override public Class<Admin> domainType() { return Admin.class; }
    @Override public AdminJpaEntity newEntity() { return new AdminJpaEntity(); }

    @Override
    public Admin toDomain(AdminJpaEntity entity) {
        return Admin.restore(
            userMapper.toSnapshot(entity),
            new AdminCode(entity.getAdminCode().value()));   // qui gira la validazione
    }

    @Override
    public void copyInto(Admin admin, AdminJpaEntity entity) {
        userMapper.copyInto(admin.snapshot(), entity);
        entity.setAdminCode(new AdminCodeEmbeddable(admin.getAdminCode().value()));
    }


}