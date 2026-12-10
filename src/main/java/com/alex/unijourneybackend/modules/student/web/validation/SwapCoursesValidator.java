package com.alex.unijourneybackend.modules.student.web.validation;

import java.util.Objects;

import org.springframework.stereotype.Component;

import com.alex.unijourneybackend.modules.course.application.port.out.CourseRepositoryPort;
import com.alex.unijourneybackend.modules.course.domain.model.Course;
import com.alex.unijourneybackend.modules.degree_course.application.port.out.DegreeCourseRepositoryPort;
import com.alex.unijourneybackend.modules.degree_course.domain.model.DegreeCourse;
import com.alex.unijourneybackend.modules.student.web.dto.SwapCoursesRequest;

import jakarta.validation.ConstraintValidator;
import jakarta.validation.ConstraintValidatorContext;

@Component
public class SwapCoursesValidator implements ConstraintValidator<SwapCoursesConstraint, SwapCoursesRequest> {

    private static final String COURSE_TO_ADD = "courseToAdd";
    private static final String COURSE_TO_REMOVE = "courseToRemove";
    private static final String DEGREE_COURSE_OF_COURSE_TO_ADD = "degreeCourseOfCourseToAdd";
    private static final String DEGREE_COURSE_OF_COURSE_TO_REMOVE = "degreeCourseOfCourseToRemove";

    private final CourseRepositoryPort courseRepositoryPort;
    private final DegreeCourseRepositoryPort degreeCourseRepositoryPort;

    public SwapCoursesValidator(CourseRepositoryPort courseRepositoryPort, DegreeCourseRepositoryPort degreeCourseRepositoryPort) {
        this.courseRepositoryPort = courseRepositoryPort;
        this.degreeCourseRepositoryPort = degreeCourseRepositoryPort;
    }

    @Override
    public boolean isValid(SwapCoursesRequest request, ConstraintValidatorContext context) {
        if (request == null) return false;

        context.disableDefaultConstraintViolation();

        boolean valid = true;

        valid &= checkSameCourse(request, context);
        valid &= checkCoursesExist(request, context);

        return valid;
    }


    // private methods
    private boolean checkSameCourse(SwapCoursesRequest request, ConstraintValidatorContext context) {
        if (request.courseToAdd() != null &&
            request.courseToRemove() != null &&
            request.courseToAdd().equalsIgnoreCase(request.courseToRemove())) {

            context
                .buildConstraintViolationWithTemplate("You cannot replace a course with itself")
                .addPropertyNode(COURSE_TO_ADD)
                .addConstraintViolation();
            return false;
        }
        return true;
    }

    private boolean checkCoursesExist(SwapCoursesRequest request, ConstraintValidatorContext context) {
        if (request.courseToAdd() == null || request.courseToRemove() == null ||
            request.degreeCourseOfCourseToAdd() == null || request.degreeCourseOfCourseToRemove() == null)
            return false; // skip further checks if data is incomplete

        String courseToAddName = Objects.requireNonNull(request.courseToAdd(), "course to add must not be null");
        String courseToRemoveName = Objects.requireNonNull(request.courseToRemove(), "course to remove must not be null");
        String degreeCourseOfCourseToAddName = Objects.requireNonNull(request.degreeCourseOfCourseToAdd(), "degree course of course to add must not be null");
        String degreeCourseOfCourseToRemoveName = Objects.requireNonNull(request.degreeCourseOfCourseToRemove(), "degree course of course to remove must not be null");

        DegreeCourse degreeCourseOfCourseToRemove = degreeCourseRepositoryPort
            .findByName(degreeCourseOfCourseToRemoveName)
            .orElse(null);
        DegreeCourse degreeCourseOfCourseToAdd = degreeCourseRepositoryPort
            .findByName(degreeCourseOfCourseToAddName)
            .orElse(null);

        if (degreeCourseOfCourseToRemove == null || degreeCourseOfCourseToAdd == null) {
            context
                .buildConstraintViolationWithTemplate("Degree course not found")
                .addPropertyNode(DEGREE_COURSE_OF_COURSE_TO_REMOVE)
                .addPropertyNode(DEGREE_COURSE_OF_COURSE_TO_ADD)
                .addConstraintViolation();
            return false;
        }

        var courseToRemoveOpt = courseRepositoryPort.findByNameAndDegreeCourseId(courseToRemoveName, Objects.requireNonNull(degreeCourseOfCourseToRemove.getId()));
        var courseToAddOpt = courseRepositoryPort.findByNameAndDegreeCourseId(courseToAddName, Objects.requireNonNull(degreeCourseOfCourseToAdd.getId()));

        boolean valid = true;

        if (courseToAddOpt.isEmpty()) {
            context
                .buildConstraintViolationWithTemplate("Course to add not found")
                .addPropertyNode(COURSE_TO_ADD)
                .addConstraintViolation();
            valid = false;
        }

        if (courseToRemoveOpt.isEmpty()) {
            context
                .buildConstraintViolationWithTemplate("Course to remove not found")
                .addPropertyNode(COURSE_TO_REMOVE)
                .addConstraintViolation();
            valid = false;
        }

        if (courseToAddOpt.isPresent() && courseToRemoveOpt.isPresent())
            valid &= checkCfu(courseToAddOpt.get(), courseToRemoveOpt.get(), context);

        return valid;
    }

    private boolean checkCfu(Course courseToAdd, Course courseToRemove, ConstraintValidatorContext context) {
        if (!courseToAdd.getCfu().equals(courseToRemove.getCfu())) {
            context
                .buildConstraintViolationWithTemplate("The new course must have the same number of CFU as the course to be replaced")
                .addPropertyNode(COURSE_TO_ADD)
                .addConstraintViolation();
            return false;
        }
        return true;
    }


}
