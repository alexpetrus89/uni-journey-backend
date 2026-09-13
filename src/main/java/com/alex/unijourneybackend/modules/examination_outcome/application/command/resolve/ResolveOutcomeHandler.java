package com.alex.unijourneybackend.modules.examination_outcome.application.command.resolve;

import java.util.NoSuchElementException;
import java.util.Objects;

import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.alex.unijourneybackend.modules.examination_outcome.domain.model.ExaminationOutcome;
import com.alex.unijourneybackend.modules.examination_outcome.port.ExaminationOutcomeRepositoryPort;
import com.alex.unijourneybackend.modules.examination_outcome.web.dto.ExaminationOutcomeDto;
import com.alex.unijourneybackend.modules.examination_outcome.web.mapper.ExaminationOutcomeMapper;
import com.alex.unijourneybackend.modules.student.domain.model.Student;
import com.alex.unijourneybackend.modules.student.domain.service.StudentResolver;

@Service
public class ResolveOutcomeHandler {

    private final ExaminationOutcomeRepositoryPort port;
    private final StudentResolver studentResolver;

    public ResolveOutcomeHandler(ExaminationOutcomeRepositoryPort port, StudentResolver studentResolver) {
        this.port = port;
        this.studentResolver = studentResolver;
    }

    @Transactional
    public ExaminationOutcomeDto handle(ResolveOutcomeCommand command) {
        Objects.requireNonNull(command.id(), "id must not be null");

        Student student = studentResolver.resolveByUsername(command.username());

        ExaminationOutcome outcome = port
            .findById(Objects.requireNonNull(command.id(), "id must not be null"))
            .orElseThrow(() -> new NoSuchElementException("Examination outcome with id '%s' not found.".formatted(command.id())));

        if (!outcome.getRegister().equals(student.getRegister().toString()))
            throw new AccessDeniedException("This outcome does not belong to the authenticated student");

        if (!outcome.isGraded())
            throw new IllegalStateException("This outcome has not been graded yet.");

        if (outcome.isAccepted())
            throw new IllegalStateException("This outcome has already been resolved.");

        outcome.setMessage(command.message());
        outcome.setAccepted(true);

        ExaminationOutcome saved = port.save(outcome);
        return ExaminationOutcomeMapper.toDto(saved);
    }
}
