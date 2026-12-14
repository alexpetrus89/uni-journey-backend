package com.alex.unijourneybackend.modules.user.web.validation;

import org.springframework.util.StringUtils;

import com.alex.unijourneybackend.modules.user.domain.valueobject.RoleType;
import com.alex.unijourneybackend.modules.user.web.dto.request.RegistrationRequest;

import jakarta.validation.ConstraintValidator;
import jakarta.validation.ConstraintValidatorContext;

public class StudentDataRequiredValidator implements ConstraintValidator<StudentDataRequired, RegistrationRequest> {

    @Override
    public boolean isValid(RegistrationRequest request, ConstraintValidatorContext context) {
        if (request == null || request.role() != RoleType.STUDENT)
            return true;

        context.disableDefaultConstraintViolation();
        boolean valid = true;

        if (!StringUtils.hasText(request.degreeCourse())) {
            reject(context, "degreeCourse", "Degree course is mandatory for students");
            valid = false;
        }
        if (!StringUtils.hasText(request.ordering())) {
            reject(context, "ordering", "Study plan ordering is mandatory for students");
            valid = false;
        }
        return valid;
    }

    private static void reject(ConstraintValidatorContext context, String field, String message) {
        context
            .buildConstraintViolationWithTemplate(message)
            .addPropertyNode(field)
            .addConstraintViolation();
    }


}
