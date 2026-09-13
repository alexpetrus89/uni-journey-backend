package com.alex.unijourneybackend.modules.examination_appeal.application.command.book;

import java.util.NoSuchElementException;
import java.util.Objects;
import java.util.Set;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.alex.unijourneybackend.modules.examination_appeal.domain.model.ExaminationAppeal;
import com.alex.unijourneybackend.modules.examination_appeal.port.ExaminationAppealRepositoryPort;
import com.alex.unijourneybackend.modules.examination_appeal.web.dto.ExaminationAppealDto;
import com.alex.unijourneybackend.modules.examination_appeal.web.mapper.ExaminationAppealMapper;
import com.alex.unijourneybackend.modules.professor.domain.model.Professor;
import com.alex.unijourneybackend.modules.student.domain.model.Student;
import com.alex.unijourneybackend.modules.student.domain.service.StudentResolver;
import com.alex.unijourneybackend.modules.student.web.dto.request.StudentRequest;

@Service
public class BookAppealHandler {

    private final ExaminationAppealRepositoryPort port;
    private final StudentResolver resolver;

    public BookAppealHandler(ExaminationAppealRepositoryPort port, StudentResolver resolver) {
        this.port = port;
        this.resolver = resolver;
    }

    @Transactional
    public ExaminationAppealDto handle(BookAppealCommand command) {
        Objects.requireNonNull(command.appealId(), "appealId must not be null");

        Student student = resolver.resolveByUsername(command.username());

        ExaminationAppeal appeal = port
            .findById(Objects.requireNonNull(command.appealId(), "appealId must not be null"))
            .orElseThrow(() -> new NoSuchElementException(
                "Examination appeal with id '%s' not found.".formatted(command.appealId())));

        appeal.addRegister(student.getRegister());
        ExaminationAppeal saved = port.save(appeal);

        ExaminationAppealDto dto = ExaminationAppealMapper.toDto(saved, Set.<StudentRequest>of());
        Professor professor = saved.getCourse().getProfessor();
        dto.setProfessorFullName(professor != null ? professor.getFirstName() + " " + professor.getLastName() : null);
        return dto;
    }
}
