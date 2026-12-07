package com.alex.unijourneybackend.modules.notification.infrastructure.persistence;

import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;


public interface NotificationJpaRepository extends JpaRepository<NotificationJpaEntity, Long> {

    List<NotificationJpaEntity> findByUserIdOrderByCreatedAtDesc(UUID userId);

    Page<NotificationJpaEntity> findByUserIdAndReadFalseAndExpiresAtAfterOrderByCreatedAtDesc(UUID userId, LocalDateTime now, Pageable pageable);

    boolean existsByEventKeyAndUserId(String eventKey, UUID userId);

    @Modifying
    @Query("delete from NotificationJpaEntity n where n.expiresAt < :now")
    int deleteExpired(@Param("now") LocalDateTime now); // un solo DELETE, non uno per riga


}