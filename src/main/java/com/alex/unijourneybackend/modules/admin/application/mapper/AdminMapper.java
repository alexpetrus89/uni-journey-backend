package com.alex.unijourneybackend.modules.admin.application.mapper;

import org.springframework.stereotype.Component;

import com.alex.unijourneybackend.modules.admin.application.readmodel.AdminView;
import com.alex.unijourneybackend.modules.admin.domain.model.Admin;
import com.alex.unijourneybackend.modules.user.application.api.AccountSummary;
import com.alex.unijourneybackend.modules.user.domain.valueobject.RoleType;

@Component
public class AdminMapper {

    /** The admin profile joined with the data of its account. */
    public AdminView toResponse(Admin admin, AccountSummary account) {
        return new AdminView(
            admin.getId().toString(),
            account.username(),
            RoleType.ADMIN.name(),
            account.firstName(),
            account.lastName(),
            account.dob(),
            account.age(),
            account.taxCode(),
            account.phone(),
            admin.getAdminCode().value(),
            account.street(),
            account.city(),
            account.country(),
            account.zip()
        );
    }


}
