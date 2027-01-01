package com.alex.unijourneybackend.modules.student.application.command.graduate;

import java.time.Clock;
import java.time.LocalDate;
import java.util.NoSuchElementException;
import java.util.Objects;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.alex.unijourneybackend.common.application.bus.command.CommandHandler;
import com.alex.unijourneybackend.modules.student.application.api.ConditionalEnrollments;
import com.alex.unijourneybackend.modules.student.application.port.out.PassedCoursesPort;
import com.alex.unijourneybackend.modules.student.application.port.out.StudentRepositoryPort;
import com.alex.unijourneybackend.modules.student.domain.model.Student;
import com.alex.unijourneybackend.modules.student.domain.valueobject.Graduation;

@Service
public class GraduateStudentHandler implements CommandHandler<GraduateStudentCommand, Void> {

    private final StudentRepositoryPort port;
    private final PassedCoursesPort passedCourses;
    private final ConditionalEnrollments conditional;
    private final Clock clock;

    public GraduateStudentHandler(StudentRepositoryPort port, PassedCoursesPort passedCourses, ConditionalEnrollments conditional, Clock clock) {
        this.port = port;
        this.passedCourses = passedCourses;
        this.conditional = conditional;
        this.clock = clock;
    }

    @Override
    @Transactional
    public Void handle(GraduateStudentCommand command) {
        Student career = port.findById(Objects.requireNonNull(command.id(), "id must not be null"))
            .orElseThrow(() -> new NoSuchElementException("Student with id '%s' not found.".formatted(command.id())));
        conditional.requireVerified(career.getId());
        career.graduate(
            new Graduation(LocalDate.now(clock), command.finalGrade(), command.honors()),
            passedCourses.passedCourseIds(career.getRegister()));
        port.save(career);
        return null;
    }
}
