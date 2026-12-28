package com.alex.unijourneybackend.modules.course.infrastructure.persistence;

import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

import com.alex.unijourneybackend.common.domain.pagination.PageQuery;
import com.alex.unijourneybackend.common.domain.pagination.PageResult;
import com.alex.unijourneybackend.common.infrastructure.persistence.DataAccessGuard;
import com.alex.unijourneybackend.modules.course.application.port.out.CourseRepositoryPort;
import com.alex.unijourneybackend.modules.course.domain.model.Course;
import com.alex.unijourneybackend.modules.course.domain.valueobject.CourseId;
import com.alex.unijourneybackend.modules.course.infrastructure.persistence.embeddable.CourseIdEmbeddable;
import com.alex.unijourneybackend.modules.degree_course.domain.valueobject.DegreeCourseId;
import com.alex.unijourneybackend.modules.professor.domain.valueobject.ProfessorCode;
import com.alex.unijourneybackend.modules.course.domain.enums.CourseType;

@Repository
@Transactional(readOnly = true)
public class CoursePersistenceAdapter implements CourseRepositoryPort {

    private static final String FIND_ERROR = "Database error while fetching courses.";
    // TypedPropertyPath (Spring Data) carries no null annotations
    private static final Sort DEFAULT_SORT = Sort.by(CourseJpaEntity::getYearOfStudy).ascending()
            .and(Sort.by(CourseJpaEntity::getName).ascending());   // stable order across pages

    private final CourseJpaRepository repository;
    private final CoursePersistenceMapper mapper;

    public CoursePersistenceAdapter(CourseJpaRepository repository, CoursePersistenceMapper mapper) {
        this.repository = repository;
        this.mapper = mapper;
    }

    @Override
    public PageResult<Course> findAll(PageQuery query) {
        return DataAccessGuard.call(FIND_ERROR, () -> toResult(repository.findAll(pageable(query))));
    }

    @Override
    public Optional<Course> findById(CourseId id) {
        return DataAccessGuard.call(FIND_ERROR,
            () -> repository.findById(new CourseIdEmbeddable(id.id())).map(mapper::toDomain));
    }

    @Override
    public Map<CourseId, Course> findAllByIds(Collection<CourseId> ids) {
        if (ids.isEmpty()) return Map.of();
        return DataAccessGuard.call(FIND_ERROR, () -> repository
            .findAllById(ids.stream().distinct().map(id -> new CourseIdEmbeddable(id.id())).toList())
            .stream()
            .map(mapper::toDomain)
            .collect(Collectors.toMap(Course::getId, course -> course)));
    }

    @Override
    public Optional<Course> findByNameAndDegreeCourseId(String courseName, DegreeCourseId degreeCourseId) {
        return DataAccessGuard.call(FIND_ERROR,
            () -> repository.findByNameAndDegreeCourseId(courseName, degreeCourseId.id()).map(mapper::toDomain));
    }

    @Override
    public PageResult<Course> findByType(PageQuery query, CourseType type) {
        if (type == null) return new PageResult<>(List.of(), 0);
        return DataAccessGuard.call(FIND_ERROR, () -> toResult(repository.findByType(type, pageable(query))));
    }

    @Override
    public PageResult<Course> findByDegreeCourseId(PageQuery query, DegreeCourseId degreeCourseId) {
        return DataAccessGuard.call(FIND_ERROR, () -> toResult(repository.findByDegreeCourseId(degreeCourseId.id(), pageable(query))));
    }

    @Override
    public PageResult<Course> findByProfessorCode(ProfessorCode code) {
        return DataAccessGuard.call(FIND_ERROR, () -> {
            List<Course> courses = repository
                .findTaughtBy(code.value())
                .stream()
                .map(mapper::toDomain)
                .toList();
            return new PageResult<>(courses, courses.size());
        });
    }

    @Override
    public Set<CourseId> findCourseIdsByDegreeCourseId(DegreeCourseId degreeCourseId) {
        return DataAccessGuard.call(FIND_ERROR,
            () -> repository
                .findCourseIdsByDegreeCourseId(degreeCourseId.id())
                .stream()
                .map(CourseId::new)
                .collect(Collectors.toSet()));
    }

    @Override
    @Transactional
    public Course save(Course course) {
        return DataAccessGuard.call(
            "Database error while saving course '%s'.".formatted(course.getName()),
            () -> {
                CourseJpaEntity entity = repository
                    .findById(new CourseIdEmbeddable(course.getId().id()))
                    .orElseGet(mapper::newEntity);
                mapper.copyInto(course, entity);
                repository.saveAndFlush(Objects.requireNonNull(entity, "Course entity cannot be null"));
                return course;
            });
    }

    @Override
    @Transactional
    public void delete(Course course) {
        DataAccessGuard.run(
            "Database error while deleting course '%s'.".formatted(course.getName()),
            () -> repository
                .findById(new CourseIdEmbeddable(course.getId().id()))
                .ifPresent(repository::delete));
    }

    @Override
    public boolean existsByName(String name) {
        return DataAccessGuard.call(FIND_ERROR, () -> repository.existsByName(name));
    }

    @Override
    public boolean existsByNameAndDegreeCourseId(String courseName, DegreeCourseId degreeCourseId) {
        return DataAccessGuard.call(FIND_ERROR, () -> repository.existsByNameAndDegreeCourseId(courseName, degreeCourseId.id()));
    }

    private Pageable pageable(PageQuery query) { return PageRequest.of(query.page(), query.size(), DEFAULT_SORT); }

    private PageResult<Course> toResult(Page<CourseJpaEntity> page) {
        return new PageResult<>(page.getContent().stream().map(mapper::toDomain).toList(), page.getTotalElements());
    }


}
