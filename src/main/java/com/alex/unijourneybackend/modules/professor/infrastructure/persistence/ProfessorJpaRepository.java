package com.alex.unijourneybackend.modules.professor.infrastructure.persistence;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;

import com.alex.unijourneybackend.modules.user.infrastructure.persistence.embeddable.UserIdEmbeddable;

public interface ProfessorJpaRepository
    extends JpaRepository<ProfessorJpaEntity, UserIdEmbeddable> {


    Optional<ProfessorJpaEntity> findByProfessorCode_Value(String value);

    Optional<ProfessorJpaEntity> findByUsername(String username);

    Optional<ProfessorJpaEntity> findByTaxCode_Value(String value);

    List<ProfessorJpaEntity> findByFirstNameIgnoreCaseAndLastNameIgnoreCase(String firstName, String lastName);

    boolean existsByProfessorCode_Value(String value);

    boolean existsByTaxCode_Value(String value);


}



