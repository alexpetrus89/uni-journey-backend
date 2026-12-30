package com.alex.unijourneybackend.modules.examination_outcome.application.api;

import com.alex.unijourneybackend.modules.student.domain.valueobject.Register;

/** The passing grades a student has neither accepted nor refused yet. */
public interface PendingGrades {

    boolean existFor(Register register);
}
