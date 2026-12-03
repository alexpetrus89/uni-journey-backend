package com.alex.unijourneybackend.modules.examination_appeal.application.support;

import java.util.List;
import java.util.Objects;

import com.alex.unijourneybackend.common.events.application.port.out.DomainEventPublisher;
import com.alex.unijourneybackend.modules.examination_appeal.domain.event.ExamAppealBookedEvent;
import com.alex.unijourneybackend.modules.examination_appeal.domain.event.ExamAppealBookingCancelledEvent;
import com.alex.unijourneybackend.modules.student.domain.model.Student;

public abstract class AbstractExaminationAppealApplicationService {

    private final DomainEventPublisher publisher;

    protected AbstractExaminationAppealApplicationService(DomainEventPublisher publisher) {
        this.publisher = Objects.requireNonNull(publisher);
    }

    /**
     * Publishes an appeal booked event.
     * @param username the student's account username (recipient)
     */
    protected void publishAppealBookedEvent(String username, Student student, String courseName) {
        Objects.requireNonNull(student, "Student must not be null");

        ExamAppealBookedEvent event = ExamAppealBookedEvent.create(
            Objects.requireNonNull(username, "username must not be null"),
            student.getId().toString(),
            courseName,
            "Appeal for \"" + courseName + "\" booked successfully."
        );

        publisher.publish(Objects.requireNonNull(List.of(event)));
    }

    /**
     * Publishes an appeal booking cancelled event.
     * @param username the student's account username (recipient)
     */
    protected void publishAppealBookingCancelledEvent(String username, Student student, String courseName) {
        Objects.requireNonNull(student, "Student must not be null");

        ExamAppealBookingCancelledEvent event =
            ExamAppealBookingCancelledEvent.create(
                Objects.requireNonNull(username, "username must not be null"),
                student.getId().toString(),
                courseName,
                "Booking for \"" + courseName + "\" cancelled."
            );

        publisher.publish(Objects.requireNonNull(List.of(event)));
    }


}