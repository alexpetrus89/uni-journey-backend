package com.alex.unijourneybackend.common.validation.annotation;

import java.lang.annotation.Documented;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

import com.alex.unijourneybackend.common.validation.validator.UniqueTaxCodeValidator;

import jakarta.validation.Constraint;
import jakarta.validation.Payload;

@Documented
@Constraint(validatedBy = UniqueTaxCodeValidator.class)
@Target({ ElementType.FIELD, ElementType.PARAMETER })
@Retention(RetentionPolicy.RUNTIME)
public @interface UniqueTaxCode {
    String message() default "An error occurred with this tax code, please try again";
    Class<?>[] groups() default {};
    Class<? extends Payload>[] payload() default {};
}
