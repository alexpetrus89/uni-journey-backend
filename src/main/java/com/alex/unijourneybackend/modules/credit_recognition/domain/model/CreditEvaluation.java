package com.alex.unijourneybackend.modules.credit_recognition.domain.model;

import java.time.Instant;
import java.util.List;
import java.util.Objects;

import com.alex.unijourneybackend.common.domain.guard.Guard;
import com.alex.unijourneybackend.modules.user.domain.valueobject.UserId;

/**
 * What the professor answered.
 *
 * @param note         the reasons of a refusal; optional when something is recognised
 * @param recognitions none for a refusal
 */
public record CreditEvaluation(UserId evaluator, Instant at, String note, List<Recognition> recognitions) {

    public static final int NOTE_MAX_LENGTH = 2000;

    public CreditEvaluation {
        Objects.requireNonNull(evaluator, "evaluator must not be null");
        Objects.requireNonNull(at, "at must not be null");
        note = note == null || note.isBlank() ? null : note.trim();
        Guard.isTrue(note == null || note.length() <= NOTE_MAX_LENGTH, "note must be at most " + NOTE_MAX_LENGTH + " characters");
        recognitions = List.copyOf(recognitions);
    }
}
