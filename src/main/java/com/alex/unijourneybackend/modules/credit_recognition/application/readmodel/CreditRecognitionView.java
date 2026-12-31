package com.alex.unijourneybackend.modules.credit_recognition.application.readmodel;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

import com.alex.unijourneybackend.modules.credit_recognition.domain.enums.CreditRecognitionStatus;

/**
 * A file as its student sees it.
 *
 * @param register     of the new career
 * @param hasEvaluator whether somebody holds the duty now: an open file without waits for the administrators first
 * @param evaluation   null while the file is open
 */
public record CreditRecognitionView(
    UUID id, CreditRecognitionStatus status, String register, String degreeCourse, Instant openedAt, boolean hasEvaluator, Evaluation evaluation
) {

    /** @param note the reasons of a refusal, a comment or null */
    public record Evaluation(Instant at, String note, List<Recognized> recognized) {
        public Evaluation {
            recognized = List.copyOf(recognized);
        }
    }

    /** A course that counts as passed, and the exams it comes from. */
    public record Recognized(String course, int cfu, int grade, boolean honors, List<String> exams) {}
}
