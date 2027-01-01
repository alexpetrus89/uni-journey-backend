package com.alex.unijourneybackend.common.validation.validator;


import org.springframework.stereotype.Component;

import com.alex.unijourneybackend.common.validation.annotation.ValidTaxCode;

import jakarta.validation.ConstraintValidator;
import jakarta.validation.ConstraintValidatorContext;

/** Shape only: an Italian tax code, or the kind, country and number of a foreign document ({@code PASSPORT FR 12AB34567}). */
@Component
public class TaxCodeValidator implements ConstraintValidator<ValidTaxCode, String> {

    private static final String TAX_CODE_REGEX = "[a-zA-Z0-9]{16}|(PASSPORT|NATIONAL_ID) (?!IT)[A-Z]{2} [A-Za-z0-9]{4,20}";

    @Override
    public boolean isValid(String taxCode, ConstraintValidatorContext context) {
        if (taxCode == null || taxCode.isEmpty())
            return false;
        return taxCode.matches(TAX_CODE_REGEX);
    }


}

