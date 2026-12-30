/**
 * Duties the administrators entrust to a professor, each for one degree course: building its curricula, evaluating
 * the requests to move to it. A duty is a permission on a resource, not a role: the session still acts as PROFESSOR.
 * <p>
 * Spring Modulith application module. Other modules may use only the packages marked
 * {@code @NamedInterface}; everything else is internal (verified by ModularityTests).
 */
@ApplicationModule(displayName = "Professor duties")
package com.alex.unijourneybackend.modules.professor_duty;

import org.springframework.modulith.ApplicationModule;
