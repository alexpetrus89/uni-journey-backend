package com.alex.unijourneybackend.modules.examination_appeal.application.support;

import java.time.Instant;
import java.util.List;
import java.util.Objects;

import com.alex.unijourneybackend.common.events.application.port.out.DomainEventPublisher;
import com.alex.unijourneybackend.modules.notification.domain.event.ExamAppealBookedEvent;
import com.alex.unijourneybackend.modules.notification.domain.event.ExamAppealBookingCancelledEvent;
import com.alex.unijourneybackend.modules.student.domain.model.Student;

public abstract class AbstractExaminationAppealApplicationService {

    private final DomainEventPublisher publisher;

    protected AbstractExaminationAppealApplicationService(DomainEventPublisher publisher) {
        this.publisher = publisher;
    }


    /**
     * Publishes an appeal booked event.
     * @param student the student who booked the appeal
     * @param courseName the course the appeal is for
     */
    protected void publishAppealBookedEvent(Student student, String courseName) {

        ExamAppealBookedEvent event = new ExamAppealBookedEvent(
            student.getUsername(),
            student.getId().toString(),
            courseName,
            "Appeal for \"" + courseName + "\" booked successfully.",
            "EXAM_APPEAL_BOOKED",
            Instant.now()
        );

        publisher.publish(Objects.requireNonNull(List.of(event)));
    }


    /**
     * Publishes an appeal booking cancelled event.
     * @param student    the student who cancelled the booking
     * @param courseName the course the appeal is for
     */
    protected void publishAppealBookingCancelledEvent(Student student, String courseName) {

        ExamAppealBookingCancelledEvent event = new ExamAppealBookingCancelledEvent(
            student.getUsername(),
            student.getId().toString(),
            courseName,
            "Booking for \"" + courseName + "\" cancelled.",
            "EXAM_APPEAL_BOOKING_CANCELLED",
            Instant.now()
        );

        publisher.publish(Objects.requireNonNull(List.of(event)));
    }


}
