package com.alex.unijourneybackend.modules.user.domain.valueobject;

import com.alex.unijourneybackend.common.domain.guard.Guard;

/** The Italian tax code (codice fiscale). */
public record TaxCode(String value) implements PersonalId {

    public static final int LENGTH = 16;

    public TaxCode {
        Guard.notNull(value, "tax code must not be null");
        Guard.isTrue(value.matches("\\w{" + LENGTH + "}"), "tax code must be a string of exactly " + LENGTH + " characters and digits");
    }

    @Override public String toString() { return value; }


}
