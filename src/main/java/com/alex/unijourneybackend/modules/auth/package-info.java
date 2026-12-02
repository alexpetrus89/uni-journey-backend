/**
 * Session login (form, Google, GitHub), login throttling, security configuration.
 * <p>
 * Spring Modulith application module. Other modules may use only the packages marked
 * {@code @NamedInterface}; everything else is internal (verified by ModularityTests).
 */
@ApplicationModule(displayName = "Authentication")
package com.alex.unijourneybackend.modules.auth;

import org.springframework.modulith.ApplicationModule;
