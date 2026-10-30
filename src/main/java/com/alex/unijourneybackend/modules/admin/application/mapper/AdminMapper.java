package com.alex.unijourneybackend.modules.admin.application.mapper;



import org.springframework.stereotype.Component;

import com.alex.unijourneybackend.modules.admin.domain.model.Admin;
import com.alex.unijourneybackend.modules.admin.web.dto.AdminResponse;

@Component
public class AdminMapper {

    public AdminResponse toResponse(Admin admin) {
        return new AdminResponse(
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
