package com.alex.unijourneybackend.modules.examination_appeal.infrastructure.persistence;

import java.time.LocalDate;
import java.util.Collection;
import java.util.List;
import java.util.UUID;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface ExaminationAppealJpaRepository
    extends JpaRepository<ExaminationAppealJpaEntity, Long> {

    boolean existsByCourseIdAndModuleIdIsNullAndDate(UUID courseId, LocalDate date);

    boolean existsByCourseIdAndModuleIdAndDate(UUID courseId, UUID moduleId, LocalDate date);

    List<ExaminationAppealJpaEntity> findByCourseIdIn(Collection<UUID> courseIds);


    Page<ExaminationAppealJpaEntity> findByProfessorCode(String professorCode, Pageable pageable);

    Page<ExaminationAppealJpaEntity> findByProfessorCodeAndDateAfter(String professorCode, LocalDate today, Pageable pageable);

    @Query("""
        select a from ExaminationAppealJpaEntity a
        where a.professorCode = :professorCode
            and a.date <= :today
            and a.registers is not empty
        """)
    Page<ExaminationAppealJpaEntity> findToGrade(
        @Param("professorCode") String professorCode,
        @Param("today") LocalDate today,
        Pageable pageable);

    @Query("""
        select a from ExaminationAppealJpaEntity a
        where a.courseId in :courseIds
            and a.date > :today
            and :register not member of a.registers
        order by a.date
        """)
    List<ExaminationAppealJpaEntity> findAvailable(
        @Param("courseIds") Collection<UUID> courseIds,
        @Param("today") LocalDate today,
        @Param("register") String register);

    @Query("select a from ExaminationAppealJpaEntity a where :register member of a.registers order by a.date")
    List<ExaminationAppealJpaEntity> findBookedBy(@Param("register") String register);


}

