package com.alex.unijourneybackend.modules.user.web.validation;

import java.lang.annotation.Documented;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

import jakarta.validation.Constraint;
import jakarta.validation.Payload;

/**
 * Vincolo di classe su {@code RegistrationRequest}: se {@code role == STUDENT},
 * {@code degreeCourse} e {@code ordering} sono obbligatori. Gli errori sono attribuiti
 * ai singoli campi, cosi' il frontend li mostra sotto l'input corrispondente.
 */
@Documented
@Constraint(validatedBy = StudentDataRequiredValidator.class)
@Target(ElementType.TYPE)
@Retention(RetentionPolicy.RUNTIME)
public @interface StudentDataRequired {
    String message() default "Student data is incomplete";
    Class<?>[] groups() default {};
    Class<? extends Payload>[] payload() default {};
}
