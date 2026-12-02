/**
 * Turns domain events into persisted, e-mailed and WebSocket notifications.
 * <p>
 * Spring Modulith application module. Other modules may use only the packages marked
 * {@code @NamedInterface}; everything else is internal (verified by ModularityTests).
 */
@ApplicationModule(displayName = "Notifications")
package com.alex.unijourneybackend.modules.notification;

import org.springframework.modulith.ApplicationModule;
