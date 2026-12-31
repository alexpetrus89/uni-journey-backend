package com.alex.unijourneybackend.modules.credit_recognition.web.dto;

import java.util.List;
import java.util.Set;
import java.util.UUID;

import com.alex.unijourneybackend.modules.course.domain.valueobject.CourseId;
import com.alex.unijourneybackend.modules.credit_recognition.domain.model.CreditEvaluation;
import com.alex.unijourneybackend.modules.credit_recognition.domain.model.Recognition;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/** The professor's answer when at least an exam counts. */
public record RecognizeCreditsRequest(
    @Size(max = CreditEvaluation.NOTE_MAX_LENGTH) String note,
    @NotEmpty @Size(max = 100) List<@NotNull @Valid CourseMatch> recognitions
) {

    /** A course of the study plan and the exams it is recognised from. */
    public record CourseMatch(@NotNull UUID courseId, @NotEmpty @Size(max = 20) Set<@NotNull UUID> examIds) {}

    public List<Recognition> toRecognitions() {
        return recognitions.stream().map(match -> new Recognition(new CourseId(match.courseId()), match.examIds())).toList();
    }
}
