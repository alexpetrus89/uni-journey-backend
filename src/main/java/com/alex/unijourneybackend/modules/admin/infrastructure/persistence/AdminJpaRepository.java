package com.alex.unijourneybackend.modules.admin.infrastructure.persistence;

import java.util.Optional;
import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface AdminJpaRepository extends JpaRepository<AdminJpaEntity, UUID> {

    /** Admin codes stay unique among removed profiles too (unique constraint on the table). */
    @Query(value = "select count(*) > 0 from people.admins where admin_code = :code", nativeQuery = true)
    boolean existsByAdminCodeIncludingRemoved(@Param("code") String code);

    /** The live super admin's account id (at most one, V22). */
    @Query("select a.id from AdminJpaEntity a where a.superAdmin = true")
    Optional<UUID> findSuperAdminId();

    /** Revives a removed (soft-deleted) profile, invisible to JPA queries: 1 if there was one. */
    @Modifying(flushAutomatically = true)
    @Query(value = "update people.admins set deleted = false where id = :id and deleted = true", nativeQuery = true)
    int restoreRemoved(@Param("id") UUID id);


}
