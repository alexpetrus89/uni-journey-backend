package com.alex.unijourneybackend.modules.degree_course.infrastructure.persistence;

import java.util.Optional;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

import com.alex.unijourneybackend.common.domain.pagination.PageQuery;
import com.alex.unijourneybackend.common.domain.pagination.PageResult;
import com.alex.unijourneybackend.common.infrastructure.persistence.DataAccessGuard;
import com.alex.unijourneybackend.modules.degree_course.application.port.out.DegreeCourseRepositoryPort;
import com.alex.unijourneybackend.modules.degree_course.domain.model.DegreeCourse;
import com.alex.unijourneybackend.modules.degree_course.domain.valueobject.DegreeCourseId;
import com.alex.unijourneybackend.modules.degree_course.infrastructure.persistence.embeddable.DegreeCourseIdEmbeddable;

@Repository
@Transactional(readOnly = true)
public class DegreeCoursePersistenceAdapter implements DegreeCourseRepositoryPort {

    private static final String FIND_ERROR = "Database error while fetching degree courses.";
    @SuppressWarnings("null")   // TypedPropertyPath (Spring Data) carries no null annotations
    private static final Sort BY_NAME = Sort.by(DegreeCourseJpaEntity::getName);

    private final DegreeCourseJpaRepository repository;
    private final DegreeCoursePersistenceMapper mapper;

    public DegreeCoursePersistenceAdapter(DegreeCourseJpaRepository repository, DegreeCoursePersistenceMapper mapper) {
        this.repository = repository;
        this.mapper = mapper;
    }

    @Override
    public PageResult<DegreeCourse> findAll(PageQuery query) {
        return DataAccessGuard.call(FIND_ERROR, () -> {
            Page<DegreeCourseJpaEntity> page =
                repository.findAll(PageRequest.of(query.page(), query.size(), BY_NAME));
            return new PageResult<>(
                page.getContent().stream().map(mapper::toDomain).toList(),
                page.getTotalElements());
        });
    }

    @Override
    public Optional<DegreeCourse> findById(DegreeCourseId id) {
        return DataAccessGuard.call(FIND_ERROR, () -> repository.findById(new DegreeCourseIdEmbeddable(id.id())).map(mapper::toDomain));
    }

    @Override
    public Optional<DegreeCourse> findByName(String name) {
        return DataAccessGuard.call(FIND_ERROR, () -> repository.findByName(name).map(mapper::toDomain));
    }

    @Override
    @Transactional
    public DegreeCourse save(DegreeCourse degreeCourse) {
        return DataAccessGuard.call(
            "Database error while saving degree course '%s'.".formatted(degreeCourse.getName()),
            () -> {
                DegreeCourseJpaEntity entity = repository
                    .findById(new DegreeCourseIdEmbeddable(degreeCourse.getId().id()))
                    .orElseGet(mapper::newEntity);
                mapper.copyInto(degreeCourse, entity);
                repository.saveAndFlush(entity);
                return degreeCourse;
            });
    }

    @Override
    @Transactional
    public void delete(DegreeCourse degreeCourse) {
        DataAccessGuard.run(
            "Database error while deleting degree course '%s'.".formatted(degreeCourse.getName()),
            () -> repository
                .findById(new DegreeCourseIdEmbeddable(degreeCourse.getId().id()))
                .ifPresent(repository::delete));
    }

    @Override
    public boolean existsByName(String name) {
        return DataAccessGuard.call(FIND_ERROR, () -> repository.existsByName(name));
    }


}