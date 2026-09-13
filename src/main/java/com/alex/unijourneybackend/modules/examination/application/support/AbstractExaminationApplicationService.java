package com.alex.unijourneybackend.modules.examination.application.support;

import java.time.Instant;
import java.util.List;

import com.alex.unijourneybackend.infrastructure.events.DomainEventPublisher;
import com.alex.unijourneybackend.modules.notification.domain.event.ExamOutcomeAcceptedEvent;
import com.alex.unijourneybackend.modules.student.domain.model.Student;

public abstract class AbstractExaminationApplicationService {

    private final DomainEventPublisher publisher;

    protected AbstractExaminationApplicationService(DomainEventPublisher publisher) {
        this.publisher = publisher;
    }


    /**
     * Publishes an examination accepted event (grade registered in the booklet).
     * @param student    the student who accepted the grade
     * @param courseName the course the grade is for
     * @param grade      the accepted grade
     */
    protected void publishExaminationAcceptedEvent(Student student, String courseName, int grade) {

        ExamOutcomeAcceptedEvent event = new ExamOutcomeAcceptedEvent(
            student.getUsername(),
            student.getId().toString(),
            courseName,
            grade,
            "Grade " + grade + " for \"" + courseName + "\" registered in your booklet.",
            "EXAMINATION_ACCEPTED",
            Instant.now()
        );

        publisher.publish(List.of(event));
    }


}
