package com.alex.unijourneybackend.modules.professor.application.mapper;

import org.mapstruct.Mapper;
import org.mapstruct.Mapping;

import com.alex.unijourneybackend.common.application.mapping.UniJourneyMapperConfig;
import com.alex.unijourneybackend.modules.professor.application.readmodel.ProfessorView;
import com.alex.unijourneybackend.modules.professor.domain.model.Professor;
import com.alex.unijourneybackend.modules.user.application.api.AccountSummary;
import com.alex.unijourneybackend.modules.user.domain.valueobject.UserId;

@Mapper(config = UniJourneyMapperConfig.class)
public interface ProfessorMapper {

    /** The professor profile joined with the data of its account. */
    @Mapping(target = "id", source = "professor.id")
    @Mapping(target = "username", source = "account.username")
    @Mapping(target = "professorCode", source = "professor.professorCode.value")
    ProfessorView toResponse(Professor professor, AccountSummary account);

    default String id(UserId id) { return id.toString(); }
}
