package com.alex.unijourneybackend.modules.degree_course.infrastructure.persistence;

import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;

import com.alex.unijourneybackend.modules.degree_course.infrastructure.persistence.embeddable.DegreeCourseIdEmbeddable;

public interface DegreeCourseJpaRepository extends JpaRepository<DegreeCourseJpaEntity, DegreeCourseIdEmbeddable> {

    Optional<DegreeCourseJpaEntity> findByName(String name);

    boolean existsByName(String name);


}