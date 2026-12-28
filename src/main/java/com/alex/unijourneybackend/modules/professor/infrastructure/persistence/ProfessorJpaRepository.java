package com.alex.unijourneybackend.modules.professor.infrastructure.persistence;

import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface ProfessorJpaRepository
    extends JpaRepository<ProfessorJpaEntity, UUID> {


    Optional<ProfessorJpaEntity> findByProfessorCode_Value(String value);

    List<ProfessorJpaEntity> findByProfessorCode_ValueIn(Collection<String> values);

    /** Professor codes stay unique among removed profiles too (courses and appeals reference them). */
    @Query(value = "select count(*) > 0 from people.professors where professor_code = :code", nativeQuery = true)
    boolean existsByProfessorCodeIncludingRemoved(@Param("code") String code);

    /** Revives a removed (soft-deleted) profile, invisible to JPA queries: 1 if there was one. */
    @Modifying(flushAutomatically = true)
    @Query(value = "update people.professors set deleted = false where id = :id and deleted = true", nativeQuery = true)
    int restoreRemoved(@Param("id") UUID id);


}
