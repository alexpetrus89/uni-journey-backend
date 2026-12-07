/**
 * Audit trail: who did what, on what, when, from where, with which outcome.
 * <p>
 * Records arrive through {@link com.alex.unijourneybackend.common.application.audit.AuditTrail}
 * (commands marked {@code Audited}, sign-ins) and from domain events (automatic account locks);
 * administrators search them. The table is append-only: updates are refused by the database and
 * rows can be deleted only once past the retention period.
 * <p>
 * Spring Modulith application module. Other modules may use only the packages marked
 * {@code @NamedInterface}; everything else is internal (verified by ModularityTests).
 */
@ApplicationModule(displayName = "Audit")
package com.alex.unijourneybackend.modules.audit;

import org.springframework.modulith.ApplicationModule;
