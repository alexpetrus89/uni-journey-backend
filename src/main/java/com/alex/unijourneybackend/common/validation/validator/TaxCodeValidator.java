package com.alex.unijourneybackend.common.validation.validator;


import org.springframework.stereotype.Component;

import com.alex.unijourneybackend.common.validation.annotation.ValidTaxCode;

import jakarta.validation.ConstraintValidator;
import jakarta.validation.ConstraintValidatorContext;

@Component
public class TaxCodeValidator implements ConstraintValidator<ValidTaxCode, String> {

    private static final String TAX_CODE_REGEX = "^[a-zA-Z0-9]{1,16}$";

    @Override
    public boolean isValid(String taxCode, ConstraintValidatorContext context) {
        if (taxCode == null || taxCode.isEmpty())
            return false;
        return taxCode.matches(TAX_CODE_REGEX);
    }


}

