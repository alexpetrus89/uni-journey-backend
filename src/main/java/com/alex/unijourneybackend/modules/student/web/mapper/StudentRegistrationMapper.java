package com.alex.unijourneybackend.modules.student.web.mapper;

import org.mapstruct.Mapper;

import com.alex.unijourneybackend.common.application.mapping.UniJourneyMapperConfig;
import com.alex.unijourneybackend.modules.student.application.command.register.RegisterStudentCommand;
import com.alex.unijourneybackend.modules.user.domain.valueobject.ExternalDegree;
import com.alex.unijourneybackend.modules.user.web.dto.request.ExternalDegreeRequest;
import com.alex.unijourneybackend.modules.user.web.dto.request.RegistrationRequest;

/** Maps the shared registration payload to the student use case. */
@Mapper(config = UniJourneyMapperConfig.class)
public interface StudentRegistrationMapper {

    RegisterStudentCommand toCommand(RegistrationRequest request);

    default ExternalDegree toDomain(ExternalDegreeRequest request) { return ExternalDegreeRequest.toDomain(request); }
}
