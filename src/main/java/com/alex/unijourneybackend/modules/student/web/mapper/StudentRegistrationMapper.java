package com.alex.unijourneybackend.modules.student.web.mapper;

import org.springframework.stereotype.Component;

import com.alex.unijourneybackend.modules.student.application.command.register.RegisterStudentCommand;
import com.alex.unijourneybackend.modules.user.web.dto.request.RegistrationRequest;

/** Maps the shared registration payload to the student use case. */
@Component
public class StudentRegistrationMapper {

    public RegisterStudentCommand toCommand(RegistrationRequest r) {
        return new RegisterStudentCommand(
            r.username(),
            r.password(),
            r.confirm(),
            r.firstName(),
            r.lastName(),
            r.dob(),
            r.taxCode(),
            r.street(),
            r.city(),
            r.country(),
            r.zip(),
            r.phone(),
            r.degreeCourse(),
            r.ordering()
        );
    }
}
