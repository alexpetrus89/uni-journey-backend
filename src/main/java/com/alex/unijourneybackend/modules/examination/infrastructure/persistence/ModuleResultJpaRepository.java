package com.alex.unijourneybackend.modules.examination.infrastructure.persistence;

import java.util.List;
import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;

public interface ModuleResultJpaRepository extends JpaRepository<ModuleResultJpaEntity, UUID> {

    List<ModuleResultJpaEntity> findByRegisterAndCourseIdOrderByDateAsc(String register, UUID courseId);

    List<ModuleResultJpaEntity> findByRegisterOrderByDateAsc(String register);

    List<ModuleResultJpaEntity> findByCourseId(UUID courseId);
}
