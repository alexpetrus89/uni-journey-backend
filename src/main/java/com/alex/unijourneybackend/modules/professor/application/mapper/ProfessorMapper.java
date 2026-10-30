package com.alex.unijourneybackend.modules.professor.application.mapper;

import org.springframework.stereotype.Component;

import com.alex.unijourneybackend.modules.professor.domain.model.Professor;
import com.alex.unijourneybackend.modules.professor.web.dto.ProfessorResponse;

@Component
public class ProfessorMapper {
    public ProfessorResponse toResponse(Professor professor) {
        return new ProfessorResponse(
            professor.getId().toString(),
            professor.getUsername(),
            professor.getFirstName(),
            professor.getLastName(),
            professor.getDob(),
            professor.getAge(),
            professor.getTaxCode().value(),
            professor.getPhoneNumber() == null ? null : professor.getPhoneNumber().value(),
            professor.getProfessorCode().value(),
            professor.getAddress().street(),
            professor.getAddress().city(),
            professor.getAddress().country(),
            professor.getAddress().zipCode()
        );
    }
}
