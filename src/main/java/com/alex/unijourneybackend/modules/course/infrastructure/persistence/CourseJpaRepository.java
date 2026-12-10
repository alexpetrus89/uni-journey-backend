package com.alex.unijourneybackend.modules.course.infrastructure.persistence;

import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import com.alex.unijourneybackend.modules.course.infrastructure.persistence.embeddable.CourseIdEmbeddable;
import com.alex.unijourneybackend.modules.course.domain.enums.CourseType;

public interface CourseJpaRepository
    extends JpaRepository<CourseJpaEntity, CourseIdEmbeddable> {

    Optional<CourseJpaEntity> findByNameAndDegreeCourseId(String name, UUID degreeCourseId);

    Page<CourseJpaEntity> findByType(CourseType type, Pageable pageable);

    Page<CourseJpaEntity> findByDegreeCourseId(UUID degreeCourseId, Pageable pageable);

    List<CourseJpaEntity> findByProfessorCode(String professorCode);

    /** Courses the professor teaches as a whole or through one of their modules. */
    @Query("select distinct c from CourseJpaEntity c left join c.modules m where c.professorCode = :code or m.professorCode = :code")
    List<CourseJpaEntity> findTaughtBy(@Param("code") String professorCode);

    @Query("select c.id.id from CourseJpaEntity c where c.degreeCourseId = :degreeCourseId")
    Set<UUID> findCourseIdsByDegreeCourseId(@Param("degreeCourseId") UUID degreeCourseId);

    boolean existsByName(String name);

    boolean existsByNameAndDegreeCourseId(String name, UUID degreeCourseId);


}