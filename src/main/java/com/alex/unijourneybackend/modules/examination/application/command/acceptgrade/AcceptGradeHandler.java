package com.alex.unijourneybackend.modules.examination.application.command.acceptgrade;

import java.util.NoSuchElementException;
import java.util.Objects;

import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.alex.unijourneybackend.modules.examination.domain.model.Examination;
import com.alex.unijourneybackend.modules.examination.port.ExaminationRepositoryPort;
import com.alex.unijourneybackend.modules.examination.web.dto.response.ExaminationResponse;
import com.alex.unijourneybackend.modules.examination.web.mapper.ExaminationMapper;
import com.alex.unijourneybackend.modules.examination_outcome.domain.model.ExaminationOutcome;
import com.alex.unijourneybackend.modules.examination_outcome.port.ExaminationOutcomeRepositoryPort;
import com.alex.unijourneybackend.modules.student.domain.model.Student;
import com.alex.unijourneybackend.modules.student.domain.service.StudentResolver;

@Service
public class AcceptGradeHandler {

    private static final String ALREADY_RESOLVED = "This outcome has already been resolved.";

    private final ExaminationRepositoryPort examinationPort;
    private final ExaminationOutcomeRepositoryPort outcomePort;
    private final StudentResolver resolver;

    public AcceptGradeHandler(
        ExaminationRepositoryPort examinationPort,
        ExaminationOutcomeRepositoryPort outcomePort,
        StudentResolver resolver
    ) {
        this.examinationPort = examinationPort;
        this.outcomePort = outcomePort;
        this.resolver = resolver;
    }

    @Transactional
    public ExaminationResponse handle(AcceptGradeCommand command) {
        Objects.requireNonNull(command.outcomeId(), "outcomeId must not be null");

        Student student = resolver.resolveByUsername(command.username());

        ExaminationOutcome outcome = outcomePort
            .findById(Objects.requireNonNull(command.outcomeId(), "outcomeId must not be null"))
            .orElseThrow(() -> new NoSuchElementException(
                "Examination outcome with id '%s' not found.".formatted(command.outcomeId())));

        if (!outcome.getRegister().equals(student.getRegister().toString()))
            throw new AccessDeniedException("This outcome does not belong to the authenticated student");

        if (!outcome.isGraded())
            throw new IllegalStateException("This outcome has not been graded yet.");

        if (outcome.isAccepted())
            throw new IllegalStateException(ALREADY_RESOLVED);

        if (!outcome.isPresent() || outcome.getGrade() < 18)
            throw new IllegalStateException("Only a passing grade (>= 18) can be accepted.");

        Examination examination = Examination.of(
            outcome.getAppeal().getCourse(),
            student,
            outcome.getGrade(),
            outcome.isWithHonors(),
            outcome.getAppeal().getDate()
        );
        Examination saved = examinationPort.save(Objects.requireNonNull(examination, "examination must not be null"));

        outcome.setMessage("Grade registered in the booklet.");
        outcome.setAccepted(true);
        outcomePort.save(outcome);

        return ExaminationMapper.toResponse(saved);
    }
}
