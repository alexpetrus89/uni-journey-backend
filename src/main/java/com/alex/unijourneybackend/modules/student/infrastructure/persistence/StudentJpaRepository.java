package com.alex.unijourneybackend.modules.student.infrastructure.persistence;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.lang.NonNull;

import com.alex.unijourneybackend.modules.user.infrastructure.persistence.embeddable.UserIdEmbeddable;

public interface StudentJpaRepository
    extends JpaRepository<StudentJpaEntity, UserIdEmbeddable> {

    @Override
    @NonNull
    @EntityGraph(attributePaths = "studyPlan")  // evita un select per ogni studente nella lista
    Page<StudentJpaEntity> findAll(@NonNull Pageable pageable);

    Optional<StudentJpaEntity> findByRegister_Value(String value);

    List<StudentJpaEntity> findByRegister_ValueIn(Collection<String> values);

    Optional<StudentJpaEntity> findByUsername(String username);

    List<StudentJpaEntity> findByFirstNameIgnoreCaseAndLastNameIgnoreCase(String firstName, String lastName);

    boolean existsByRegister_Value(String value);

    boolean existsByTaxCode_Value(String value);


}