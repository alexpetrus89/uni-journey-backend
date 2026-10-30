package com.alex.unijourneybackend.modules.examination.application.port.out;

import java.util.List;
import java.util.Optional;

import org.springframework.lang.NonNull;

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
    @NonNull PageResult<Examination> findAll(@NonNull PageQuery query);

    /**
     * Retrieves an examination by id.
     * @param id the examination id
     * @return Optional containing the examination if found
     */
    @NonNull Optional<Examination> findById(@NonNull ExaminationId id);

    /**
     * Retrieves all examinations for the given student register.
     * @param register the student register
     * @return list of examinations
     */
    @NonNull List<Examination> findByRegister(@NonNull Register register);

    /**
     * Retrieves all examinations for the given course id.
     * @param courseId the course id
     * @return list of examinations
     */
    @NonNull List<Examination> findByCourseId(@NonNull CourseId courseId);

    /**
     * Saves an examination.
     * @param examination the examination to save
     * @return the saved examination
     */
    @NonNull Examination save(@NonNull Examination examination);

    /**
     * Deletes an examination.
     * @param examination the examination to delete
     */
    void delete(@NonNull Examination examination);

    /**
     * Checks if an examination exists for the given student register and course id.
     * @param register the student register
     * @param courseId the course id
     * @return true if the examination exists, false otherwise
     */
    boolean existsByRegisterAndCourseId(@NonNull Register register, @NonNull CourseId courseId);


}
