package com.alex.unijourneybackend.common.domain.exception;


public class DuplicateTaxCodeException extends RuntimeException {

    public DuplicateTaxCodeException(String taxCode) {
        super("Tax code '" + taxCode + "' is already taken by another user");
    }


}

