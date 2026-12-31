package com.alex.unijourneybackend.modules.degree_change.web.dto;

import java.util.List;
import java.util.Set;
import java.util.UUID;

import com.alex.unijourneybackend.modules.course.domain.valueobject.CourseId;
import com.alex.unijourneybackend.modules.degree_change.domain.model.DegreeChangeRequest;
import com.alex.unijourneybackend.modules.credit_recognition.domain.model.Recognition;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/** The professor's answer to a request that is accepted. */
public record AcceptanceRequest(
    @NotNull @Min(1) Integer entryYear,
    @Size(max = DegreeChangeRequest.TEXT_MAX_LENGTH) String note,
    @NotNull @Size(max = 100) List<@NotNull @Valid Match> recognitions
) {

    /** A course of the new plan and the exams it is recognised from. */
    public record Match(@NotNull UUID courseId, @NotEmpty @Size(max = 20) Set<@NotNull UUID> examIds) {}

    public List<Recognition> toRecognitions() {
        return recognitions.stream().map(match -> new Recognition(new CourseId(match.courseId()), match.examIds())).toList();
    }
}
