package com.alex.unijourneybackend.modules.examination_appeal.application.port.out;

import java.time.LocalDate;
import java.util.Collection;
import java.util.List;
import java.util.Optional;


import com.alex.unijourneybackend.common.domain.pagination.PageQuery;
import com.alex.unijourneybackend.common.domain.pagination.PageResult;
import com.alex.unijourneybackend.modules.course.domain.valueobject.CourseId;
import com.alex.unijourneybackend.modules.course.domain.valueobject.CourseModuleId;
import com.alex.unijourneybackend.modules.examination_appeal.application.query.getprofessorappeals.ProfessorAppealFilter;
import com.alex.unijourneybackend.modules.examination_appeal.domain.model.ExaminationAppeal;
import com.alex.unijourneybackend.modules.professor.domain.valueobject.ProfessorCode;
import com.alex.unijourneybackend.modules.student.domain.valueobject.Register;

public interface ExaminationAppealRepositoryPort {

    /**
     * Retrieves a page of examination appeals.
     * @param query the pagination query
     * @return a page of examination appeals
     */
    PageResult<ExaminationAppeal> findAll(PageQuery query);

    /**
     * Retrieves all examination appeals with the given ids.
     * @param ids the ids of the appeals
     * @return the list of appeals
     */
    List<ExaminationAppeal> findAllByIds(Collection<Long> ids);

    /**
     * Retrieves an examination appeal by id.
     * @param id the examination appeal id
     * @return Optional containing the examination appeal if found
     */
    Optional<ExaminationAppeal> findById(Long id);

    /**
     * Retrieves all examination appeals for the given course ids.
     * @param courseIds list of course ids
     * @return list of examination appeals
     */
    List<ExaminationAppeal> findByCourseIds(List<CourseId> courseIds);

    /**
     * Checks whether the course (or the module of an integrated course) already has an appeal on a date.
     * @param courseId the course id
     * @param moduleId the module, null for a course examined as a whole
     * @param date     the date of the appeal
     * @return true if such an appeal exists
     */
    boolean existsFor(CourseId courseId, CourseModuleId moduleId, LocalDate date);

    /**
     * Retrieves all examination appeals available for the given register and course ids.
     * @param register the register
     * @param courseIds the course ids
     * @param today the reference date
     * @return list of examination appeals
     */
    List<ExaminationAppeal> findAvailableFor(
        Register register,
        Collection<CourseId> courseIds,
        LocalDate today
    );

    /**
     * Retrieves all examination appeals booked by the given register.
     * @param register the register
     * @return list of examination appeals
     */
    List<ExaminationAppeal> findBookedBy(Register register);

    /**
     * Retrieves all examination appeals managed by the given professor, most recent first.
     * @param professorCode the professor code
     * @return list of examination appeals
     */
    PageResult<ExaminationAppeal> findByProfessorCode(
        ProfessorCode professorCode,
        ProfessorAppealFilter filter,
        LocalDate today,
        PageQuery page
    );

    /**
     * Saves an examination appeal.
     * @param appeal the examination appeal to save
     * @return the saved examination appeal
     */
    ExaminationAppeal save(ExaminationAppeal appeal);

    /**
     * Deletes an examination appeal.
     * @param appeal the examination appeal to delete
     */
    void delete(ExaminationAppeal appeal);


}
