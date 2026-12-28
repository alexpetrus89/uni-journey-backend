package com.alex.unijourneybackend.modules.examination.application.port.out;

import java.util.List;
import java.util.Optional;
import java.util.Set;


import com.alex.unijourneybackend.common.domain.pagination.PageQuery;
import com.alex.unijourneybackend.common.domain.pagination.PageResult;
import com.alex.unijourneybackend.modules.course.domain.valueobject.CourseId;
import com.alex.unijourneybackend.modules.examination.domain.model.Examination;
import com.alex.unijourneybackend.modules.examination.domain.valueobject.ExaminationId;
import com.alex.unijourneybackend.modules.student.domain.valueobject.Register;

public interface ExaminationRepositoryPort {

    /**
     * Retrieves a page of examinations.
     * @param query the pagination query
     * @return a page of examinations
     */
    PageResult<Examination> findAll(PageQuery query);

    /**
     * Retrieves an examination by id.
     * @param id the examination id
     * @return Optional containing the examination if found
     */
    Optional<Examination> findById(ExaminationId id);

    /**
     * Retrieves all examinations for the given student register.
     * @param register the student register
     * @return list of examinations
     */
    List<Examination> findByRegister(Register register);


    /**
     * Saves an examination.
     * @param examination the examination to save
     * @return the saved examination
     */
    Examination save(Examination examination);

    /**
     * Deletes an examination.
     * @param examination the examination to delete
     */
    void delete(Examination examination);

    /**
     * Checks if an examination exists for the given student register and course id.
     * @param register the student register
     * @param courseId the course id
     * @return true if the examination exists, false otherwise
     */
    boolean existsByRegisterAndCourseId(Register register, CourseId courseId);

    /**
     * The registers of the students who have passed the course.
     * @param courseId the course id
     * @return the registers
     */
    Set<Register> findRegistersByCourseId(CourseId courseId);


}
