/**
 * Forgotten-password flow: reset tokens and the reset e-mail.
 * <p>
 * Spring Modulith application module. Other modules may use only the packages marked
 * {@code @NamedInterface}; everything else is internal (verified by ModularityTests).
 */
@ApplicationModule(displayName = "Password reset")
package com.alex.unijourneybackend.modules.password;

import org.springframework.modulith.ApplicationModule;
