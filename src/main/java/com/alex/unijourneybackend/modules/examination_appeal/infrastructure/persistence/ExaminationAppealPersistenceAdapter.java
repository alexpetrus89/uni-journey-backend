package com.alex.unijourneybackend.modules.examination_appeal.infrastructure.persistence;

import java.time.LocalDate;
import java.util.Collection;
import java.util.List;
import java.util.NoSuchElementException;
import java.util.Optional;
import java.util.Objects;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

import com.alex.unijourneybackend.common.domain.pagination.PageQuery;
import com.alex.unijourneybackend.common.domain.pagination.PageResult;
import com.alex.unijourneybackend.common.infrastructure.persistence.DataAccessGuard;
import com.alex.unijourneybackend.modules.course.domain.valueobject.CourseId;
import com.alex.unijourneybackend.modules.course.domain.valueobject.CourseModuleId;
import com.alex.unijourneybackend.modules.examination_appeal.application.port.out.ExaminationAppealRepositoryPort;
import com.alex.unijourneybackend.modules.examination_appeal.application.query.getprofessorappeals.ProfessorAppealFilter;
import com.alex.unijourneybackend.modules.examination_appeal.domain.model.ExaminationAppeal;
import com.alex.unijourneybackend.modules.professor.domain.valueobject.ProfessorCode;
import com.alex.unijourneybackend.modules.student.domain.valueobject.Register;

@Repository
@Transactional(readOnly = true)
public class ExaminationAppealPersistenceAdapter implements ExaminationAppealRepositoryPort {

    private static final String FIND_ERROR = "Database error while fetching examination appeals.";

    @SuppressWarnings("null")   // TypedPropertyPath (Spring Data) carries no null annotations
    private static final Sort BY_DATE = Sort.by(ExaminationAppealJpaEntity::getDate);

    private final ExaminationAppealJpaRepository repository;
    private final ExaminationAppealPersistenceMapper mapper;

    public ExaminationAppealPersistenceAdapter(
        ExaminationAppealJpaRepository repository,
        ExaminationAppealPersistenceMapper mapper
    ) {
        this.repository = repository;
        this.mapper = mapper;
    }

    @Override
    public PageResult<ExaminationAppeal> findAll(PageQuery query) {
        return DataAccessGuard.call(FIND_ERROR, () -> {
            Page<ExaminationAppealJpaEntity> page =
                repository.findAll(PageRequest.of(query.page(), query.size(), BY_DATE.ascending()));
            return new PageResult<>(page.getContent().stream().map(mapper::toDomain).toList(), page.getTotalElements());
        });
    }

    @Override
    public Optional<ExaminationAppeal> findById(Long id) {
        return DataAccessGuard.call(FIND_ERROR, () -> repository.findById(id).map(mapper::toDomain));
    }

    @Override
    public List<ExaminationAppeal> findAllByIds(Collection<Long> ids) {
        return DataAccessGuard.call(FIND_ERROR, () -> repository.findAllById(ids).stream().map(mapper::toDomain).toList());
    }

    @Override
    public boolean existsFor(CourseId courseId, CourseModuleId moduleId, LocalDate date) {
        return DataAccessGuard.call(FIND_ERROR, () -> moduleId == null
            ? repository.existsByCourseIdAndModuleIdIsNullAndDate(courseId.id(), date)
            : repository.existsByCourseIdAndModuleIdAndDate(courseId.id(), moduleId.id(), date));
    }

    @Override
    public List<ExaminationAppeal> findByCourseIds(List<CourseId> courseIds) {
        return DataAccessGuard.call(FIND_ERROR, () -> repository
            .findByCourseIdIn(courseIds.stream().map(courseId -> Objects.requireNonNull(courseId).id()).toList()).stream().map(mapper::toDomain).toList());
    }

    @Override
    public List<ExaminationAppeal> findAvailableFor(Register register, Collection<CourseId> courseIds, LocalDate today) {
        if (courseIds.isEmpty()) return List.of();
        return DataAccessGuard.call(FIND_ERROR, () -> repository
            .findAvailable(courseIds.stream().map(courseId -> Objects.requireNonNull(courseId).id()).toList(), today, register.value())
            .stream().map(mapper::toDomain).toList());
    }

    @Override
    public List<ExaminationAppeal> findBookedBy(Register register) {
        return DataAccessGuard.call(FIND_ERROR, () -> repository.findBookedBy(register.value()).stream().map(mapper::toDomain).toList());
    }

    @Override
    public PageResult<ExaminationAppeal> findByProfessorCode(
        ProfessorCode professorCode,
        ProfessorAppealFilter filter,
        LocalDate today,
        PageQuery page
    ) {
        String code = professorCode.value();
        return DataAccessGuard.call(FIND_ERROR, () -> {
            Page<ExaminationAppealJpaEntity> result = switch (filter) {
                case UPCOMING -> repository.findByProfessorCodeAndDateAfter(
                    code, today, PageRequest.of(page.page(), page.size(), BY_DATE.ascending()));
                case TO_GRADE -> repository.findToGrade(
                    code, today, PageRequest.of(page.page(), page.size(), BY_DATE.descending()));
                case ALL -> repository.findByProfessorCode(
                    code, PageRequest.of(page.page(), page.size(), BY_DATE.descending()));
            };
            return new PageResult<>(result.getContent().stream().map(mapper::toDomain).toList(), result.getTotalElements());
        });
    }

    @Override
    @Transactional
    public ExaminationAppeal save(ExaminationAppeal appeal) {
        return DataAccessGuard.call("Database error while saving examination appeal.", () -> {
            ExaminationAppealJpaEntity entity = appeal.getId() == null
                ? mapper.newEntity()
                : repository.findById(appeal.getId()).orElseThrow(() -> new NoSuchElementException(
                    "Examination appeal with id '%s' not found.".formatted(appeal.getId())));
            mapper.copyInto(appeal, entity);
            return mapper.toDomain(repository.saveAndFlush(entity));   // l'istanza restituita ha l'id generato
        });
    }

    @Override
    @Transactional
    public void delete(ExaminationAppeal appeal) {
        if (appeal.getId() == null) return;
        DataAccessGuard.run("Database error while deleting examination appeal.",
            () -> repository.findById(appeal.getId()).ifPresent(repository::delete));
    }
}
