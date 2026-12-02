/**
 * User aggregate shared by all roles: identity, credentials, password history.
 * <p>
 * Spring Modulith application module. Other modules may use only the packages marked
 * {@code @NamedInterface}; everything else is internal (verified by ModularityTests).
 */
@ApplicationModule(displayName = "Users")
package com.alex.unijourneybackend.modules.user;

import org.springframework.modulith.ApplicationModule;
