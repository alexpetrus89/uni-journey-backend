package com.alex.unijourneybackend.modules.student.application.port.out;

import com.alex.unijourneybackend.modules.student.domain.model.Student;

/**
 * What happens elsewhere when a student who has careers already enrols in another degree course, in the same transaction. Implemented by the
 * recognition of credits, which depends on students. A change of degree course is not an enrollment.
 */
public interface EnrollmentPort {

    /** @param career the new one, just started */
    void enrolledAgain(Student career);
}
