package com.alex.unijourneybackend.modules.examination.infrastructure.persistence;

import java.util.List;
import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;

import com.alex.unijourneybackend.modules.examination.infrastructure.persistence.embeddable.ExaminationIdEmbeddable;

public interface ExaminationJpaRepository
    extends JpaRepository<ExaminationJpaEntity, ExaminationIdEmbeddable> {

    List<ExaminationJpaEntity> findByRegisterOrderByDateDesc(String register);

    List<ExaminationJpaEntity> findByCourseId_Id(UUID courseId);

    boolean existsByRegisterAndCourseId_Id(String register, UUID courseId);


}