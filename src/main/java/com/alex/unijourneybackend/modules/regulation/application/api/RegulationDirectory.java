package com.alex.unijourneybackend.modules.regulation.application.api;

import java.time.LocalDate;

import com.alex.unijourneybackend.common.domain.time.AcademicYear;
import com.alex.unijourneybackend.modules.regulation.domain.model.Regulation;

/**
 * The regulation to apply. Which year to ask for is part of the rule: that of the lectures for the calendar, that of the
 * enrollment for what a student was promised, the current one for what is decided today.
 */
public interface RegulationDirectory {

    Regulation inForceIn(AcademicYear year);

    default Regulation inForceOn(LocalDate day) { return inForceIn(AcademicYear.of(day)); }
}
