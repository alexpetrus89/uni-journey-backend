package com.alex.unijourneybackend.modules.study_plan.application.support;

import java.time.Instant;
import java.util.List;
import java.util.Objects;

import com.alex.unijourneybackend.common.application.events.PendingDomainEventsPublisher;
import com.alex.unijourneybackend.modules.student.domain.model.Student;
import com.alex.unijourneybackend.modules.study_plan.domain.event.StudyPlanUpdatedEvent;


public abstract class AbstractUpdatedApplicationService {

    private final PendingDomainEventsPublisher publisher;

    protected AbstractUpdatedApplicationService(PendingDomainEventsPublisher publisher) {
        this.publisher = publisher;
    }


    /**
     * Publishes a study plan updated event.
     *
     * @param user the user whose study plan was updated
     */
    protected void publishStudyPlanUpdatedEvent(Student student, String courseRemoved, String courseAdded) {

        StudyPlanUpdatedEvent event = new StudyPlanUpdatedEvent(
            student.getUsername(),
            student.getId().toString(),
            courseRemoved,
            courseAdded,
            Instant.now()
        );

        publisher.publish(Objects.requireNonNull(List.of(event)));
    }


}



