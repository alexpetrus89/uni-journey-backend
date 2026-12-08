package com.alex.unijourneybackend.common.application.audit;

/**
 * Output port: appends records to the audit trail (implemented by the audit module).
 * <p>
 * A record is written in its own transaction, so a failed use case still leaves its FAILURE
 * record and a rolled back one doesn't take its record with it.
 */
public interface AuditTrail {

    void append(AuditRecord entry);


}
