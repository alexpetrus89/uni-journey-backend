package com.alex.unijourneybackend.common.domain.exception;

import java.util.Map;

public class DuplicateTaxCodeException extends UniJourneyException {

    private static final long serialVersionUID = 1L;

    public DuplicateTaxCodeException(String taxCode) {
        this(taxCode, null);
    }

    public DuplicateTaxCodeException(String taxCode, Throwable cause) {
        super(ErrorCode.TAX_CODE_TAKEN, message(taxCode), Map.of("taxCode", message(taxCode)), cause);
    }

    private static String message(String taxCode) {
        return "Tax code '" + taxCode + "' is already taken by another user";
    }


}
