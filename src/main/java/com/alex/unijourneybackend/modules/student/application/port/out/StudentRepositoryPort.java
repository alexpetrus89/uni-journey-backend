package com.alex.unijourneybackend.modules.student.application.port.out;

import java.time.LocalDate;
import java.util.Collection;
import java.util.List;
import java.util.Optional;


import com.alex.unijourneybackend.common.domain.pagination.PageQuery;
import com.alex.unijourneybackend.common.domain.pagination.PageResult;
import com.alex.unijourneybackend.modules.course.domain.valueobject.CourseId;
import com.alex.unijourneybackend.modules.degree_course.domain.valueobject.DegreeCourseId;
import com.alex.unijourneybackend.modules.student.domain.model.Student;
import com.alex.unijourneybackend.modules.student.domain.valueobject.Register;
import com.alex.unijourneybackend.modules.user.domain.valueobject.UserId;
public interface StudentRepositoryPort {

    /**
     * Retrieves a page of students.
     * @param query The pagination information.
     * @return A page of students.
     */
    PageResult<Student> findAll(PageQuery query);

    /**
     * Retrieves the current career of a student.
     * @param id The account id of the student.
     * @return The current career.
     */
    Optional<Student> findById(UserId id);

    /**
     * All the careers of an account, newest first. {@link #findById} returns the current one: the
     * active career, or the last closed one until the account enrolls again.
     */
    List<Student> findCareers(UserId accountId);

    /**
     * Retrieves the student profile of the account with this username.
     * @param username The account username.
     * @return The student.
     */
    Optional<Student> findByUsername(String username);

    /**
     * The accounts whose current career is active in the given degree course.
     * @param degreeCourseId The degree course.
     * @return The account ids, one per student.
     */
    List<UserId> findActiveAccountIdsByDegreeCourse(DegreeCourseId degreeCourseId);

    /**
     * The current, active careers with the course in their study plan.
     * @param courseId The course.
     * @return One entry per career.
     */
    List<PlannedCourse> findActiveByStudyPlanCourse(CourseId courseId);

    /**
     * A career with a given course in its study plan.
     * @param yearsCountedFrom see {@link Student#getYearsCountedFrom()}
     * @param placement year of the course in the plan when it took another course's slot, else null
     */
    record PlannedCourse(Register register, UserId accountId, LocalDate yearsCountedFrom, Integer placement) {}

    /**
     * Retrieves all students with the given registers.
     */
    List<Student> findByRegisters(Collection<Register> registers);

    /**
     * Creates a new career (the first one of a new student, or a new enrollment), which becomes
     * the current one of the account.
     * @param student The student to create.
     * @return The created student.
     */
    Student create(Student student);


    /**
     * Updates an existing student.
     * @param student The student to update.
     */
    void save(Student student);

    /**
     * Keeps a career open until the end of the transaction: whoever adds something to a career (a booking) asks here first, so that
     * it cannot be closed meanwhile. Many can do so together.
     * @throws com.alex.unijourneybackend.common.domain.exception.StateConflictException if the career is closed
     */
    void requireOpen(Register register);

    /**
     * Takes a career for itself until the end of the transaction, before closing it or writing recognised exams in its
     * booklet: waits for who is in {@link #requireOpen}.
     */
    void lockForClosing(Register register);

    /**
     * Removes a student profile (soft delete: the register stays in the exam history).
     * @param student The profile to remove.
     */
    void delete(Student student);

    /**
     * Checks if a student with the given register exists
     * @param register The register to check.
     * @return true if a student with the given register exists, false otherwise.
    */
    boolean existsByRegister(Register register);

    /**
     * Revives the removed student profile of an account, if there is one (soft-deleted row).
     * @return true if a removed profile was restored: {@link #findById} returns it from now on
     */
    boolean restoreRemoved(UserId id);


}
