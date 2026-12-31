/**
 * The university this installation serves: name, contacts, logo, colour, language, and the notices on its pages. One
 * installation is one university, so there is one profile and no other table refers to it.
 * <p>
 * Spring Modulith application module. Other modules may use only the packages marked
 * {@code @NamedInterface}; everything else is internal (verified by ModularityTests).
 */
@ApplicationModule(displayName = "Institution")
package com.alex.unijourneybackend.modules.institution;

import org.springframework.modulith.ApplicationModule;
