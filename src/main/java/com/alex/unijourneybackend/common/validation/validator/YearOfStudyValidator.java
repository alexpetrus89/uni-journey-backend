package com.alex.unijourneybackend.common.validation.validator;




import java.util.Objects;

import com.alex.unijourneybackend.common.validation.CourseValidatable;
import com.alex.unijourneybackend.common.validation.annotation.ValidYearOfStudy;
import com.alex.unijourneybackend.modules.degree_course.application.port.out.DegreeCourseRepositoryPort;

import jakarta.validation.ConstraintValidator;
import jakarta.validation.ConstraintValidatorContext;

public class YearOfStudyValidator implements ConstraintValidator<ValidYearOfStudy, CourseValidatable> {

    private final DegreeCourseRepositoryPort port;

    public YearOfStudyValidator(DegreeCourseRepositoryPort degreeCourseRepository) {
        this.port = degreeCourseRepository;
    }

    @Override
    public boolean isValid(CourseValidatable course, ConstraintValidatorContext context) {
        if (course == null ||
            course.getYearOfStudy() == null ||
            course.getDegreeCourseName() == null ||
            course.getDegreeCourseName().isBlank()) {
            return false;
        }

        return port.findByName(Objects.requireNonNull(course.getDegreeCourseName(), "Degree course name is required"))
            .map(dc -> dc.getGraduationClass())
            .map(type -> switch (type) {
                case BACHELOR -> course.getYearOfStudy() >= 1 && course.getYearOfStudy() <= 3;
                case MASTER -> course.getYearOfStudy() >= 1 && course.getYearOfStudy() <= 2;
                default -> false;
            })
            .orElse(false);
    }


}


