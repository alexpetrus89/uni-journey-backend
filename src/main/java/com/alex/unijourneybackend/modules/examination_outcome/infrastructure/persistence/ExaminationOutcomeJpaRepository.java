package com.alex.unijourneybackend.modules.examination_outcome.infrastructure.persistence;

import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;

public interface ExaminationOutcomeJpaRepository extends JpaRepository<ExaminationOutcomeJpaEntity, Long> {

    List<ExaminationOutcomeJpaEntity> findByRegister(String register);

    List<ExaminationOutcomeJpaEntity> findByAppealId(Long appealId);

    void deleteByRegister(String register);


}