package com.alex.unijourneybackend.modules.examination_outcome.application.support;

import java.util.List;
import java.util.Objects;

import com.alex.unijourneybackend.common.events.application.port.out.DomainEventPublisher;
import com.alex.unijourneybackend.modules.examination_outcome.domain.event.ExamOutcomeAcceptedEvent;
import com.alex.unijourneybackend.modules.student.domain.model.Student;

public abstract class AbstractExaminationApplicationService {

    private final DomainEventPublisher publisher;

    protected AbstractExaminationApplicationService(DomainEventPublisher publisher) {
        this.publisher = Objects.requireNonNull(publisher);
    }

    /**
     * Publishes an examination accepted event.
     *
     * @param username the student's account username (recipient)
     * @param student the student who accepted the grade
     * @param courseName the course the grade is for
     * @param grade the accepted grade
     */
    protected void publishExaminationAcceptedEvent(
        String username,
        Student student,
        String courseName,
        int grade
    ) {
        Objects.requireNonNull(student, "Student must not be null");

        ExamOutcomeAcceptedEvent event = ExamOutcomeAcceptedEvent.create(
            Objects.requireNonNull(username, "username must not be null"),
            student.getId().toString(),
            courseName,
            grade,
            "Grade " + grade + " for \"" + courseName + "\" registered in your booklet."
        );

        publisher.publish(Objects.requireNonNull(List.of(event)));
    }
}