package com.alex.unijourneybackend.modules.admin.infrastructure.persistence;

import com.alex.unijourneybackend.modules.admin.infrastructure.persistence.embeddable.AdminCodeEmbeddable;
import com.alex.unijourneybackend.modules.user.infrastructure.persistence.UserJpaEntity;

import jakarta.persistence.Embedded;
import jakarta.persistence.Entity;
import jakarta.persistence.PrimaryKeyJoinColumn;
import jakarta.persistence.Table;

@Entity
@Table(name = "ADMINS", schema = "people")
@PrimaryKeyJoinColumn(name = "id")
public class AdminJpaEntity extends UserJpaEntity {

    @Embedded
    private AdminCodeEmbeddable adminCode;

    protected AdminJpaEntity() { }   // per Hibernate e per AdminTypeMapper (stesso package)

    public AdminCodeEmbeddable getAdminCode() { return adminCode; }
    public void setAdminCode(AdminCodeEmbeddable adminCode) { this.adminCode = adminCode; }


}