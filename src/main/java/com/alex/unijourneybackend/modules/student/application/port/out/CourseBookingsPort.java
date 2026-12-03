package com.alex.unijourneybackend.modules.student.application.port.out;

import com.alex.unijourneybackend.modules.course.domain.model.Course;
import com.alex.unijourneybackend.modules.student.domain.model.Student;

/**
 * Exam bookings of a student, as the study plan needs them. Implemented by the appeal module,
 * which depends on students: the study plan never depends on appeals.
 */
public interface CourseBookingsPort {

    /**
     * Cancels the student's bookings for the still-cancellable appeals of a course that left the
     * study plan.
     *
     * @param username the student's account username (recipient of the notifications)
     * @return the number of cancelled bookings
     */
    int cancelOpenBookings(Student student, String username, Course course);

}
