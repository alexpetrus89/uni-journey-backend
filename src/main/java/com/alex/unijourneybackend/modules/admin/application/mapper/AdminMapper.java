package com.alex.unijourneybackend.modules.admin.application.mapper;



import org.springframework.stereotype.Component;

import com.alex.unijourneybackend.modules.admin.domain.model.Admin;
import com.alex.unijourneybackend.modules.admin.application.readmodel.AdminView;

@Component
public class AdminMapper {

    public AdminView toResponse(Admin admin) {
        return new AdminView(
            admin.getId().toString(),
            admin.getUsername(),
            admin.getRole().name(),
            admin.getFirstName(),
            admin.getLastName(),
            admin.getDob(),
            admin.getAge(),
            admin.getTaxCode().value(),
            admin.getPhoneNumber() == null ? null : admin.getPhoneNumber().value(),
            admin.getAdminCode().value(),
            admin.getAddress().street(),
            admin.getAddress().city(),
            admin.getAddress().country(),
            admin.getAddress().zipCode()
        );
    }


}
