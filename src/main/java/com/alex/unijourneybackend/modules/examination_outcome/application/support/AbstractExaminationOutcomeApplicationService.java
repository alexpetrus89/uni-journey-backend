package com.alex.unijourneybackend.modules.examination_outcome.application.support;

import java.time.Instant;
import java.util.List;

import com.alex.unijourneybackend.infrastructure.events.DomainEventPublisher;
import com.alex.unijourneybackend.modules.notification.domain.event.ExamOutcomeResolvedEvent;
import com.alex.unijourneybackend.modules.student.domain.model.Student;

public abstract class AbstractExaminationOutcomeApplicationService {

    private final DomainEventPublisher publisher;

    protected AbstractExaminationOutcomeApplicationService(DomainEventPublisher publisher) {
        this.publisher = publisher;
    }


    /**
     * Publishes an outcome resolved event (refuse / confirm insufficient-absent).
     * @param student    the student who resolved the outcome
     * @param courseName the course the outcome is for
     * @param message    the resolution message (e.g. "Refused by the student")
     */
    protected void publishOutcomeResolvedEvent(Student student, String courseName, String message) {

        ExamOutcomeResolvedEvent event = new ExamOutcomeResolvedEvent(
            student.getUsername(),
            student.getId().toString(),
            courseName,
            message,
            "EXAM_OUTCOME_RESOLVED",
            Instant.now()
        );

        publisher.publish(List.of(event));
    }


}
