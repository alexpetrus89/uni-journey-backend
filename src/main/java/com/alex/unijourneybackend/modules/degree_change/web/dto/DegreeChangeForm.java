package com.alex.unijourneybackend.modules.degree_change.web.dto;

import java.util.UUID;

import com.alex.unijourneybackend.modules.degree_change.domain.model.DegreeChangeRequest;
import com.alex.unijourneybackend.modules.degree_change.domain.model.DegreeChangeRequest.Form;
import com.alex.unijourneybackend.modules.degree_course.domain.valueobject.DegreeCourseId;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/**
 * The form of a request to change degree course. A draft may still lack the reasons, not the destination.
 *
 * @param curriculum needed when the destination has curricula
 */
public record DegreeChangeForm(
    @NotNull(message = "Degree course is required")
    UUID destinationId,

    @Size(max = 100, message = "Curriculum must be at most {max} characters")
    String curriculum,

    @Size(max = DegreeChangeRequest.TEXT_MAX_LENGTH, message = "Reasons must be at most {max} characters")
    String motivation,

    @Size(max = DegreeChangeRequest.TEXT_MAX_LENGTH, message = "Notes must be at most {max} characters")
    String notes
) {
    public Form toForm() {
        return new Form(new DegreeCourseId(destinationId), curriculum, motivation, notes);
    }
}
