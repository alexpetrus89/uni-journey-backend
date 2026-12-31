/**
 * Exams of a career that count in another one of the same student: which can, with what grade, and how they enter the booklet. It also
 * holds the files on the credits already earned, which open by themselves when a student enrols in a second master.
 * <p>
 * Spring Modulith application module. Other modules may use only the packages marked
 * {@code @NamedInterface}; everything else is internal (verified by ModularityTests).
 */
@ApplicationModule(displayName = "Recognition of credits")
package com.alex.unijourneybackend.modules.credit_recognition;

import org.springframework.modulith.ApplicationModule;
