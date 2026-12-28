package com.alex.unijourneybackend.modules.examination.infrastructure.persistence;

import java.util.List;
import java.util.Set;
import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import com.alex.unijourneybackend.modules.examination.infrastructure.persistence.embeddable.ExaminationIdEmbeddable;

public interface ExaminationJpaRepository
    extends JpaRepository<ExaminationJpaEntity, ExaminationIdEmbeddable> {

    List<ExaminationJpaEntity> findByRegisterOrderByDateDesc(String register);


    boolean existsByRegisterAndCourseId(String register, UUID courseId);

    @Query("select e.register from ExaminationJpaEntity e where e.courseId = :courseId")
    Set<String> findRegistersByCourseId(@Param("courseId") UUID courseId);


}