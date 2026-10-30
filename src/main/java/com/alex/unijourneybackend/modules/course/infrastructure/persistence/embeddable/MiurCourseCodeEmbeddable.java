package com.alex.unijourneybackend.modules.course.infrastructure.persistence.embeddable;

import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;

@Embeddable
public record MiurCourseCodeEmbeddable(

    @Column(name = "miur_course_code", unique = true, nullable = false)
    String value

) {}
