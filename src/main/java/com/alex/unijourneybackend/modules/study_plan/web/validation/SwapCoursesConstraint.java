package com.alex.unijourneybackend.modules.study_plan.web.validation;

import java.lang.annotation.Documented;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;


import jakarta.validation.Constraint;
import jakarta.validation.Payload;

@Documented
@Constraint(validatedBy = SwapCoursesValidator.class)
@Target({ ElementType.TYPE, ElementType.PARAMETER })
@Retention(RetentionPolicy.RUNTIME)
public @interface SwapCoursesConstraint {
    String message() default "Invalid swap courses input";
    Class<?>[] groups() default {};
    Class<? extends Payload>[] payload() default {};
}
