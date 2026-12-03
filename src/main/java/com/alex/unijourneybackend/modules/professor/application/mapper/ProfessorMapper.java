package com.alex.unijourneybackend.modules.professor.application.mapper;

import org.springframework.stereotype.Component;

import com.alex.unijourneybackend.modules.professor.application.readmodel.ProfessorView;
import com.alex.unijourneybackend.modules.professor.domain.model.Professor;
import com.alex.unijourneybackend.modules.user.application.api.AccountSummary;

@Component
public class ProfessorMapper {

    /** The professor profile joined with the data of its account. */
    public ProfessorView toResponse(Professor professor, AccountSummary account) {
        return new ProfessorView(
            professor.getId().toString(),
            account.username(),
            account.firstName(),
            account.lastName(),
            account.dob(),
            account.age(),
            account.taxCode(),
            account.phone(),
            professor.getProfessorCode().value(),
            account.street(),
            account.city(),
            account.country(),
            account.zip()
        );
    }
}
