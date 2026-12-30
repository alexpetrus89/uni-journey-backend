package com.alex.unijourneybackend.modules.student.web.dto;

import jakarta.validation.constraints.NotBlank;

/** Body of {@code PUT /api/v1/study-plan/slots/{id}}: the course for the slot; without a degree course, one of the student's own. */
public record ChooseElectiveRequest(
    @NotBlank(message = "course must not be blank")
    String course,
    String degreeCourse
) {}
