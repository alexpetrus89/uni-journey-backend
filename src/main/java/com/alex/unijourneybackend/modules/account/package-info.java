/**
 * Accounts as administrators manage them: one account, many profiles (student, professor, admin).
 * It sits on top of the user module and of the profile modules; none of them depends on it.
 * <p>
 * Spring Modulith application module. Other modules may use only the packages marked
 * {@code @NamedInterface}; everything else is internal (verified by ModularityTests).
 */
@ApplicationModule(displayName = "Accounts")
package com.alex.unijourneybackend.modules.account;

import org.springframework.modulith.ApplicationModule;
