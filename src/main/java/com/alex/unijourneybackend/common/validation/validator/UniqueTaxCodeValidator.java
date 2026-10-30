package com.alex.unijourneybackend.common.validation.validator;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;

import com.alex.unijourneybackend.common.domain.exception.DataAccessServiceException;
import com.alex.unijourneybackend.common.validation.annotation.UniqueTaxCode;
import com.alex.unijourneybackend.modules.user.application.port.in.UserAvailabilityService;

import jakarta.validation.ConstraintValidator;
import jakarta.validation.ConstraintValidatorContext;

@Component
public class UniqueTaxCodeValidator implements ConstraintValidator<UniqueTaxCode, String> {

    private static final Logger logger = LoggerFactory.getLogger(UniqueTaxCodeValidator.class);

    private final UserAvailabilityService availabilityService;

    public UniqueTaxCodeValidator(UserAvailabilityService availabilityService) {
        this.availabilityService = availabilityService;
    }


    @Override
    public boolean isValid(String taxCode, ConstraintValidatorContext context) {
        if (!StringUtils.hasText(taxCode))
            return false;
        try {
            if(availabilityService.isTaxCodeTaken(taxCode)) {
                reject(context, "Error with tax code", "taxCodeAlreadyTaken");
                return false;
            }
            return true;
        } catch (DataAccessServiceException e) {
            logger.error("Error checking tax code availability", e);
            return false;
        }
    }


    private void reject(ConstraintValidatorContext context, String message, String fieldName) {
        context.disableDefaultConstraintViolation();
        context.buildConstraintViolationWithTemplate(message)
            .addPropertyNode(fieldName)
            .addConstraintViolation();
    }


}
