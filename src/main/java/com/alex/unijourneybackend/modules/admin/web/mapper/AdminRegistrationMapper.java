package com.alex.unijourneybackend.modules.admin.web.mapper;

import org.mapstruct.Mapper;
import org.mapstruct.Mapping;

import com.alex.unijourneybackend.common.application.mapping.UniJourneyMapperConfig;
import com.alex.unijourneybackend.modules.admin.application.command.register.RegisterAdminCommand;
import com.alex.unijourneybackend.modules.admin.web.dto.NewAdminRequest;

/** Maps the new admin payload (account data + permissions) to the admin use case. */
@Mapper(config = UniJourneyMapperConfig.class)
public interface AdminRegistrationMapper {

    @Mapping(target = "username", source = "account.username")
    @Mapping(target = "firstName", source = "account.firstName")
    @Mapping(target = "lastName", source = "account.lastName")
    @Mapping(target = "dob", source = "account.dob")
    @Mapping(target = "taxCode", source = "account.taxCode")
    @Mapping(target = "street", source = "account.street")
    @Mapping(target = "city", source = "account.city")
    @Mapping(target = "country", source = "account.country")
    @Mapping(target = "zip", source = "account.zip")
    @Mapping(target = "phone", source = "account.phone")
    @Mapping(target = "permissions", source = "permissions")
    RegisterAdminCommand toCommand(NewAdminRequest request);
}
