package com.alex.unijourneybackend.modules.examination_appeal.infrastructure.persistence;

import java.time.LocalDate;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface ExaminationAppealJpaRepository
    extends JpaRepository<ExaminationAppealJpaEntity, Long> {

    Optional<ExaminationAppealJpaEntity> findByCourseId_IdAndDate(UUID courseId, LocalDate date);

    List<ExaminationAppealJpaEntity> findByCourseId_IdIn(Collection<UUID> courseIds);

    List<ExaminationAppealJpaEntity> findByDateBefore(LocalDate date);

    List<ExaminationAppealJpaEntity> findByProfessorCode_ValueOrderByDateDesc(String professorCode);

    @Query("""
        select a from ExaminationAppealJpaEntity a
        where a.courseId.id in :courseIds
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

