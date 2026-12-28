package com.alex.unijourneybackend.modules.course.application.port.out;

import java.util.Collection;
import java.util.Map;
import java.util.Optional;
import java.util.Set;


import com.alex.unijourneybackend.common.domain.pagination.PageQuery;
import com.alex.unijourneybackend.common.domain.pagination.PageResult;
import com.alex.unijourneybackend.modules.course.domain.model.Course;
import com.alex.unijourneybackend.modules.course.domain.valueobject.CourseId;
import com.alex.unijourneybackend.modules.degree_course.domain.valueobject.DegreeCourseId;
import com.alex.unijourneybackend.modules.professor.domain.valueobject.ProfessorCode;
import com.alex.unijourneybackend.modules.course.domain.enums.CourseType;

public interface CourseRepositoryPort {

    /**
     * Retrieves a page of courses.
     * @param query the pagination query
     * @return a page of courses
     */
    PageResult<Course> findAll(PageQuery query);

    /**
     * Retrieves a course by id.
     * @param id the course id
     * @return Optional containing the course if found
     */
    Optional<Course> findById(CourseId id);

    /**
     * Retrieves several courses with one query: for lists, where a {@link #findById} per row
     * would send one query per course.
     * @param ids the course ids
     * @return the courses found, by id (missing ids are simply absent from the map)
     */
    Map<CourseId, Course> findAllByIds(Collection<CourseId> ids);

    /**
     * Retrieves a course by name and degree course id.
     * @param courseName the course name
     * @param degreeCourseId the degree course id
     * @return Optional containing the course if found
     */
    Optional<Course> findByNameAndDegreeCourseId(String courseName, DegreeCourseId degreeCourseId);

    /**
     * Retrieves all courses of a given type.
     * @param type the course type
     * @return page of matching courses
     */
    PageResult<Course> findByType(PageQuery query, CourseType type);

    /**
     * Retrieves all courses associated with a degree course.
     * @param name the name of the degree course
     * @return page of matching courses
     */
    PageResult<Course> findByDegreeCourseId(PageQuery query, DegreeCourseId degreeCourseId);

    /**
     * Retrieves all courses a professor teaches, as a whole or through one of their modules.
     * @param code the professor code
     * @return page of matching courses
     */
    PageResult<Course> findByProfessorCode(ProfessorCode professorCode);

    /**
     * Retrieves all course ids associated with a degree course.
     * @param degreeCourseId the degree course id
     * @return set of course ids
     */
    Set<CourseId> findCourseIdsByDegreeCourseId(DegreeCourseId degreeCourseId);

    /**
     * Saves a course.
     * @param course the course to save
     * @return the saved course
     */
    Course save(Course course);

    /**
     * Deletes a course.
     * @param course the course to delete
     */
    void delete(Course course);

    /**
     * Checks if a course exists by name.
     * @param name the course name
     * @return true if exists
     */
    boolean existsByName(String name);

    /**
     * Checks if a course exists by name and degree course id.
     * @param courseName the course name
     * @param degreeCourseId the degree course id
     * @return true if exists
     */
    boolean existsByNameAndDegreeCourseId(String courseName, DegreeCourseId degreeCourseId);


}
