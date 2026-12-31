package com.alex.unijourneybackend.modules.credit_recognition.application.api;

import java.time.Instant;
import java.util.List;

import com.alex.unijourneybackend.modules.user.domain.valueobject.UserId;

/** The files on the credits already earned of an account, for the export of its personal data. */
public interface CreditRecognitionHistory {

    List<Entry> ofAccount(UserId account);

    record Entry(String register, String degreeCourse, String status, Instant openedAt, String answer, List<String> recognizedCourses) {
        public Entry {
            recognizedCourses = List.copyOf(recognizedCourses);
        }
    }
}
