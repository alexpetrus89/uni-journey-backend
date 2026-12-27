/**
 * Second factor of the administrators: TOTP and recovery codes. The session that has proved it
 * is the auth module's business; this module knows the factors, not the sessions.
 * <p>
 * Spring Modulith application module. Other modules may use only the packages marked
 * {@code @NamedInterface}; everything else is internal (verified by ModularityTests).
 */
@ApplicationModule(displayName = "Multi-factor authentication")
package com.alex.unijourneybackend.modules.mfa;

import org.springframework.modulith.ApplicationModule;
