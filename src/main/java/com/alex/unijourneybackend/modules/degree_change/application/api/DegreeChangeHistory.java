package com.alex.unijourneybackend.modules.degree_change.application.api;

import java.time.Instant;
import java.util.List;

import com.alex.unijourneybackend.modules.user.domain.valueobject.UserId;

/** The requests of an account, for the export of its personal data. */
public interface DegreeChangeHistory {

    List<Entry> ofAccount(UserId account);

    record Entry(
        String register, String degreeCourse, String status, String motivation, String notes, Instant submittedAt, List<String> attachments,
        String answer, List<String> recognizedCourses
    ) {
        public Entry {
            attachments = List.copyOf(attachments);
            recognizedCourses = List.copyOf(recognizedCourses);
        }
    }
}
