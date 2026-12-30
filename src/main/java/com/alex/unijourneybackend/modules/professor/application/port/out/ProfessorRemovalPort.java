package com.alex.unijourneybackend.modules.professor.application.port.out;

import com.alex.unijourneybackend.modules.user.domain.valueobject.UserId;

/** Told when a professor profile is removed, in the same transaction: implemented by the module of the duties. */
public interface ProfessorRemovalPort {

    void professorRemoved(UserId professor);
}
