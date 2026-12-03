package com.alex.unijourneybackend.modules.student.infrastructure.persistence;

import java.util.Collection;
import java.util.List;
import java.util.UUID;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface StudentJpaRepository
    extends JpaRepository<StudentJpaEntity, UUID> {

    @Override
    @EntityGraph(attributePaths = "studyPlan")  // evita un select per ogni studente nella lista
    Page<StudentJpaEntity> findAll(Pageable pageable);

    List<StudentJpaEntity> findByRegister_ValueIn(Collection<String> values);

    /** Registers stay unique among removed profiles too (they are referenced by the exam history). */
    @Query(value = "select count(*) > 0 from people.students where register = :register", nativeQuery = true)
    boolean existsByRegisterIncludingRemoved(@Param("register") String register);

    /** Revives a removed (soft-deleted) profile, invisible to JPA queries: true if there was one. */
    @Modifying(flushAutomatically = true)
    @Query(value = "update people.students set deleted = false where id = :id and deleted = true", nativeQuery = true)
    int restoreRemoved(@Param("id") UUID id);


}
