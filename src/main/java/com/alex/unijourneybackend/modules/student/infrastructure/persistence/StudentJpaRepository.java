package com.alex.unijourneybackend.modules.student.infrastructure.persistence;

import java.time.LocalDate;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import com.alex.unijourneybackend.modules.student.domain.enums.CareerStatus;

public interface StudentJpaRepository
    extends JpaRepository<StudentJpaEntity, UUID> {

    /** The current career of every account: one row per student. */
    @EntityGraph(attributePaths = "studyPlan")  // evita un select per ogni studente nella lista
    Page<StudentJpaEntity> findByCurrentTrue(Pageable pageable);

    /** The career the account works with (the active one, or the last closed one). */
    Optional<StudentJpaEntity> findByAccountIdAndCurrentTrue(UUID accountId);

    /** All the careers of the account, newest first. */
    @EntityGraph(attributePaths = "studyPlan")
    List<StudentJpaEntity> findByAccountIdOrderByEnrolledOnDescRegister_ValueDesc(UUID accountId);


    /** The accounts whose current career is active in the degree course. */
    @Query("select s.accountId from StudentJpaEntity s where s.current = true and s.status = :status and s.degreeCourseId = :degreeCourseId")
    List<UUID> findCurrentAccountIds(@Param("degreeCourseId") UUID degreeCourseId, @Param("status") CareerStatus status);

    /** Register, account and enrollment of the current careers in this state with the course in their study plan. */
    @Query("""
        select s.register.value as register, s.accountId as accountId, s.enrolledOn as enrolledOn, s.entryYear as entryYear, value(placed) as placement
        from StudentJpaEntity s join s.studyPlan p left join p.placements placed on key(placed) = :courseId
        where s.current = true and s.status = :status and :courseId member of p.courseIds
        """)
    List<CareerAccount> findCurrentByStudyPlanCourse(@Param("courseId") UUID courseId, @Param("status") CareerStatus status);

    interface CareerAccount {
        String getRegister();
        UUID getAccountId();
        LocalDate getEnrolledOn();
        int getEntryYear();
        Integer getPlacement();
    }

    List<StudentJpaEntity> findByRegister_ValueIn(Collection<String> values);

    /** Registers stay unique among removed profiles too (they are referenced by the exam history). */
    @Query(value = "select count(*) > 0 from people.students where register = :register", nativeQuery = true)
    boolean existsByRegisterIncludingRemoved(@Param("register") String register);

    /** Shared lock: after waiting for who was closing the career, the condition is checked again and the row is not found. */
    @Query(value = "select id from people.students where register = :register and status = 'ACTIVE' and not deleted for share", nativeQuery = true)
    Optional<UUID> shareOpenCareer(@Param("register") String register);

    @Query(value = "select id from people.students where register = :register for update", nativeQuery = true)
    Optional<UUID> lockCareer(@Param("register") String register);

    /** Revives the removed (soft-deleted) careers of an account, invisible to JPA queries. */
    @Modifying(flushAutomatically = true)
    @Query(value = "update people.students set deleted = false where account_id = :accountId and deleted = true", nativeQuery = true)
    int restoreRemoved(@Param("accountId") UUID accountId);


}
