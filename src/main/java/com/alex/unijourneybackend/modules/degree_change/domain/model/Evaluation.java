package com.alex.unijourneybackend.modules.degree_change.domain.model;

import java.time.Instant;
import java.util.List;
import java.util.Objects;

import com.alex.unijourneybackend.modules.credit_recognition.domain.model.Recognition;
import com.alex.unijourneybackend.modules.user.domain.valueobject.UserId;

/**
 * What the professor answered.
 *
 * @param note         the reasons of a refusal; optional for an acceptance
 * @param entryYear    year of course the new career would start from, null for a refusal
 * @param recognitions none for a refusal
 */
public record Evaluation(UserId evaluator, Instant at, String note, Integer entryYear, List<Recognition> recognitions) {

    public Evaluation {
        Objects.requireNonNull(evaluator, "evaluator must not be null");
        Objects.requireNonNull(at, "at must not be null");
        recognitions = List.copyOf(recognitions);
    }
}
