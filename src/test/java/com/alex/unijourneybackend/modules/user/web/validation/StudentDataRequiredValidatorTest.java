package com.alex.unijourneybackend.modules.user.web.validation;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.RETURNS_DEEP_STUBS;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

import java.time.LocalDate;

import org.junit.jupiter.api.Test;

import com.alex.unijourneybackend.modules.user.domain.valueobject.RoleType;
import com.alex.unijourneybackend.modules.user.web.dto.request.RegistrationRequest;

import jakarta.validation.ConstraintValidatorContext;

class StudentDataRequiredValidatorTest {

    private final StudentDataRequiredValidator validator = new StudentDataRequiredValidator();

    private static RegistrationRequest request(RoleType role, String degreeCourse, String ordering) {
        return new RegistrationRequest("mario@example.com", "Secret#2026", "Secret#2026", "Mario", "Rossi",
            LocalDate.of(2000, 1, 1), "RSSMRA00A01H501U", "Via Roma 1", "Roma", "IT", "00100",
            "+393331234567", role, degreeCourse, null, ordering, null, null);
    }

    @Test
    void studentWithoutDegreeCourseAndOrderingIsInvalidOnBothFields() {
        ConstraintValidatorContext context = mock(ConstraintValidatorContext.class, RETURNS_DEEP_STUBS);

        assertThat(validator.isValid(request(RoleType.STUDENT, " ", null), context)).isFalse();
        verify(context).buildConstraintViolationWithTemplate("Degree course is mandatory for students");
        verify(context).buildConstraintViolationWithTemplate("Study plan ordering is mandatory for students");
    }

    @Test
    void completeStudentIsValid() {
        ConstraintValidatorContext context = mock(ConstraintValidatorContext.class, RETURNS_DEEP_STUBS);

        assertThat(validator.isValid(request(RoleType.STUDENT, "Ingegneria Informatica", "ORD270"), context)).isTrue();
    }

    @Test
    void professorDoesNotNeedStudentData() {
        ConstraintValidatorContext context = mock(ConstraintValidatorContext.class, RETURNS_DEEP_STUBS);

        assertThat(validator.isValid(request(RoleType.PROFESSOR, null, null), context)).isTrue();
        verify(context, never()).disableDefaultConstraintViolation();
    }
}
