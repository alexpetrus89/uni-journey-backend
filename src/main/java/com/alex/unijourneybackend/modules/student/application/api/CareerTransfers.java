package com.alex.unijourneybackend.modules.student.application.api;

import com.alex.unijourneybackend.modules.degree_course.domain.valueobject.DegreeCourseId;
import com.alex.unijourneybackend.modules.student.domain.model.Student;
import com.alex.unijourneybackend.modules.student.domain.valueobject.Register;
import com.alex.unijourneybackend.modules.user.domain.valueobject.UserId;

/** Moves a student from a degree course to another, in the caller's transaction. */
public interface CareerTransfers {

    /**
     * Closes the open career with this register. Whoever uses {@code StudentRepositoryPort.requireOpen} on it waits, and then
     * finds it closed.
     *
     * @return the career just closed
     */
    Student close(UserId account, Register register);

    /**
     * Starts a career in another degree course, with its own register and a study plan copied from the curriculum.
     *
     * @param curriculum null in a degree course without curricula
     * @param ordering   the one of the career left
     */
    Student start(UserId account, DegreeCourseId destination, String curriculum, String ordering, int entryYear);
}
