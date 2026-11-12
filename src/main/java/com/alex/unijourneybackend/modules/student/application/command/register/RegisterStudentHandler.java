package com.alex.unijourneybackend.modules.student.application.command.register;

import java.util.NoSuchElementException;
import java.util.Objects;
import java.util.Set;

import org.springframework.retry.annotation.Backoff;
import org.springframework.retry.annotation.Retryable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.alex.unijourneybackend.common.application.bus.command.CommandHandler;
import com.alex.unijourneybackend.common.application.events.PendingDomainEventsPublisher;
import com.alex.unijourneybackend.common.domain.exception.DataAccessServiceException;
import com.alex.unijourneybackend.modules.course.application.port.out.CourseRepositoryPort;
import com.alex.unijourneybackend.modules.course.domain.valueobject.CourseId;
import com.alex.unijourneybackend.modules.degree_course.application.port.out.DegreeCourseRepositoryPort;
import com.alex.unijourneybackend.modules.degree_course.domain.model.DegreeCourse;
import com.alex.unijourneybackend.modules.degree_course.domain.valueobject.DegreeCourseId;
import com.alex.unijourneybackend.modules.student.application.factory.StudentFactory;
import com.alex.unijourneybackend.modules.student.application.port.out.StudentRepositoryPort;
import com.alex.unijourneybackend.modules.student.domain.model.Student;
import com.alex.unijourneybackend.modules.student.domain.service.RegisterGenerator;
import com.alex.unijourneybackend.modules.student.domain.valueobject.Register;
import com.alex.unijourneybackend.modules.user.application.command.support.AbstractRegistrationApplicationService;
import com.alex.unijourneybackend.modules.user.web.dto.response.RegistrationResponse;
import com.alex.unijourneybackend.modules.user.web.factory.RegistrationResponseFactory;

@Service
public class RegisterStudentHandler
    extends AbstractRegistrationApplicationService
    implements CommandHandler<RegisterStudentCommand, RegistrationResponse> {

    private static final int MAX_STUDENT_REGISTER_GENERATION_ATTEMPTS = 5;

    private final StudentRepositoryPort port;
    private final DegreeCourseRepositoryPort degreeCoursePort;
    private final CourseRepositoryPort coursePort;
    private final StudentFactory factory;
    private final RegisterGenerator generator;

    public RegisterStudentHandler(
        StudentRepositoryPort port,
        DegreeCourseRepositoryPort degreeCoursePort,
        CourseRepositoryPort coursePort,
        StudentFactory factory,
        RegisterGenerator generator,
        PendingDomainEventsPublisher publisher,
        RegistrationResponseFactory responseFactory
    ) {
        super(publisher, responseFactory);
        this.port = port;
        this.degreeCoursePort = degreeCoursePort;
        this.coursePort = coursePort;
        this.factory = factory;
        this.generator = generator;
    }


    @Override
    @Transactional(rollbackFor = DataAccessServiceException.class)
    @Retryable(
        retryFor = DataAccessServiceException.class,
        maxAttempts = 3,
        backoff = @Backoff(delay = 1000)
    )
    public RegistrationResponse handle(RegisterStudentCommand command) {

        DegreeCourse degreeCourse = degreeCoursePort
            .findByName(Objects.requireNonNull(command.degreeCourse(), "Degree course cannot be null"))
            .orElseThrow(() -> new NoSuchElementException("Degree course '%s' not found.".formatted(command.degreeCourse())));

        DegreeCourseId degreeCourseId = Objects.requireNonNull(degreeCourse.getId(), "Degree course id cannot be null");
        Set<CourseId> courseIds = coursePort.findCourseIdsByDegreeCourseId(degreeCourseId);

        Register register = generateUniqueRegister();
        Student student = factory.create(command, degreeCourseId, courseIds, register);
        Objects.requireNonNull(student, "Created student cannot be null");
        Student savedStudent = port.create(student);
        publishPendingDomainEvents(savedStudent);
        return buildRegistrationResponse(savedStudent, savedStudent.getRegister().value());
    }


    private Register generateUniqueRegister() {
        for (int attempt = 0; attempt < MAX_STUDENT_REGISTER_GENERATION_ATTEMPTS; attempt++) {
            Register candidate = generator.generate();
            Objects.requireNonNull(candidate, "Generated register cannot be null");

            if (!port.existsByRegister(candidate)) return candidate;
        }

        throw new DataAccessServiceException("Unable to generate a unique student code after multiple attempts.");
    }


}
