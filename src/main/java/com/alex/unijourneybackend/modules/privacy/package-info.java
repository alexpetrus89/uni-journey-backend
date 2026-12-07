/**
 * Personal data rights (GDPR): the signed-in user downloads everything the application holds
 * about them (art. 15 access, art. 20 portability). It sits on top of the other modules and
 * nothing depends on it.
 * <p>
 * Spring Modulith application module. Other modules may use only the packages marked
 * {@code @NamedInterface}; everything else is internal (verified by ModularityTests).
 */
@ApplicationModule(displayName = "Privacy")
package com.alex.unijourneybackend.modules.privacy;

import org.springframework.modulith.ApplicationModule;
