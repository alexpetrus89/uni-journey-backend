package com.alex.unijourneybackend.modules.examination_outcome.application.support;

import java.util.List;
import java.util.Objects;

import com.alex.unijourneybackend.common.events.application.port.out.DomainEventPublisher;
import com.alex.unijourneybackend.modules.examination_outcome.domain.event.ExamOutcomeResolvedEvent;
import com.alex.unijourneybackend.modules.student.domain.model.Student;

public abstract class AbstractExaminationOutcomeApplicationService {

    private final DomainEventPublisher publisher;

    protected AbstractExaminationOutcomeApplicationService(DomainEventPublisher publisher) {
        this.publisher = Objects.requireNonNull(publisher);
    }

    /**
     * Publishes an outcome resolved event.
     *
     * @param username the student's account username (recipient)
     * @param student the student who resolved the outcome
     * @param courseName the course the outcome is for
     * @param note the student's note, null when there is none
     */
    protected void publishOutcomeResolvedEvent(String username, Student student, String courseName, String note) {
        Objects.requireNonNull(student, "Student must not be null");

        ExamOutcomeResolvedEvent event = ExamOutcomeResolvedEvent.create(
            Objects.requireNonNull(username, "username must not be null"),
            student.getId().toString(),
            courseName,
            note
        );

        publisher.publish(Objects.requireNonNull(List.of(event)));
    }


}