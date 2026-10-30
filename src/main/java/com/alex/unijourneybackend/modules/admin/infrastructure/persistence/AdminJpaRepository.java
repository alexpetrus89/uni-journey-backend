package com.alex.unijourneybackend.modules.admin.infrastructure.persistence;

import java.util.List;
import java.util.Optional;


import org.springframework.data.jpa.repository.JpaRepository;

import com.alex.unijourneybackend.modules.user.infrastructure.persistence.embeddable.UserIdEmbeddable;

public interface AdminJpaRepository extends JpaRepository<AdminJpaEntity, UserIdEmbeddable> {

    Optional<AdminJpaEntity> findByAdminCode_Value(String value);

    Optional<AdminJpaEntity> findByTaxCode_Value(String value);

    List<AdminJpaEntity> findByFirstNameIgnoreCaseAndLastNameIgnoreCase(String firstName, String lastName);

    boolean existsByAdminCode_Value(String value);

    boolean existsByTaxCode_Value(String value);


}