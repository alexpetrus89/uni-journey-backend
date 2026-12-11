package com.alex.unijourneybackend.modules.admin.application.mapper;

import org.mapstruct.Mapper;
import org.mapstruct.Mapping;

import com.alex.unijourneybackend.common.application.mapping.UniJourneyMapperConfig;
import com.alex.unijourneybackend.modules.admin.application.readmodel.AdminView;
import com.alex.unijourneybackend.modules.admin.domain.model.Admin;
import com.alex.unijourneybackend.modules.user.application.api.AccountSummary;
import com.alex.unijourneybackend.modules.user.domain.valueobject.UserId;

@Mapper(config = UniJourneyMapperConfig.class)
public interface AdminMapper {

    /** The admin profile joined with the data of its account. */
    @Mapping(target = "id", source = "admin.id")
    @Mapping(target = "username", source = "account.username")
    @Mapping(target = "role", constant = "ADMIN")
    @Mapping(target = "adminCode", source = "admin.adminCode.value")
    @Mapping(target = "superAdmin", source = "admin.superAdmin")
    @Mapping(target = "permissions", source = "admin.permissions")
    AdminView toResponse(Admin admin, AccountSummary account);

    default String id(UserId id) { return id.toString(); }
}
