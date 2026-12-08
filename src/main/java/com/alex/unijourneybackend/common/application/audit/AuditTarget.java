package com.alex.unijourneybackend.common.application.audit;

import java.util.Objects;

/**
 * What an audited action acts on: a type (ACCOUNT, APPEAL, OUTCOME, ...) and an optional id.
 * Never put secrets here (passwords, reset tokens): audit records are readable by administrators.
 */
public record AuditTarget(String type, String id) {

    public AuditTarget {
        Objects.requireNonNull(type, "type must not be null");
        if (type.isBlank()) throw new IllegalArgumentException("type must not be blank");
    }

    public static AuditTarget of(String type, Object id) {
        return new AuditTarget(type, id == null ? null : String.valueOf(id));
    }


}
