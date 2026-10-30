package com.alex.unijourneybackend.modules.examination.infrastructure.persistence;

import java.util.List;
import java.util.Optional;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

import com.alex.unijourneybackend.common.domain.pagination.PageQuery;
import com.alex.unijourneybackend.common.domain.pagination.PageResult;
import com.alex.unijourneybackend.common.infrastructure.persistence.DataAccessGuard;
import com.alex.unijourneybackend.modules.course.domain.valueobject.CourseId;
import com.alex.unijourneybackend.modules.examination.application.port.out.ExaminationRepositoryPort;
import com.alex.unijourneybackend.modules.examination.domain.model.Examination;
import com.alex.unijourneybackend.modules.examination.domain.valueobject.ExaminationId;
import com.alex.unijourneybackend.modules.examination.infrastructure.persistence.embeddable.ExaminationIdEmbeddable;
import com.alex.unijourneybackend.modules.student.domain.valueobject.Register;

@Repository
@Transactional(readOnly = true)
public class ExaminationPersistenceAdapter implements ExaminationRepositoryPort {

    private static final String FIND_ERROR = "Database error while fetching examinations.";

    private final ExaminationJpaRepository repository;
    private final ExaminationPersistenceMapper mapper;

    public ExaminationPersistenceAdapter(ExaminationJpaRepository repository, ExaminationPersistenceMapper mapper) {
        this.repository = repository;
        this.mapper = mapper;
    }

    @Override
    @SuppressWarnings("null")
    public PageResult<Examination> findAll(PageQuery query) {
        return DataAccessGuard.call(FIND_ERROR, () -> {
            Page<ExaminationJpaEntity> page =
                repository.findAll(PageRequest.of(query.page(), query.size(), Sort.by(Sort.Direction.DESC, "date")));
            return new PageResult<>(page.getContent().stream().map(mapper::toDomain).toList(), page.getTotalElements());
        });
    }

    @Override
    @SuppressWarnings("null")
    public Optional<Examination> findById(ExaminationId id) {
        return DataAccessGuard.call(FIND_ERROR, () -> repository.findById(new ExaminationIdEmbeddable(id.id())).map(mapper::toDomain));
    }

    @Override
    @SuppressWarnings("null")
    public List<Examination> findByRegister(Register register) {
        return DataAccessGuard.call(FIND_ERROR, () -> repository.findByRegisterOrderByDateDesc(register.value()).stream().map(mapper::toDomain).toList());
    }

    @Override
    @SuppressWarnings("null")
    public List<Examination> findByCourseId(CourseId courseId) {
        return DataAccessGuard.call(FIND_ERROR, () -> repository.findByCourseId_Id(courseId.id()).stream().map(mapper::toDomain).toList());
    }

    @Override
    @SuppressWarnings("null")
    public boolean existsByRegisterAndCourseId(Register register, CourseId courseId) {
        return DataAccessGuard.call(FIND_ERROR, () -> repository.existsByRegisterAndCourseId_Id(register.value(), courseId.id()));
    }

    @Override
    @Transactional
    @SuppressWarnings("null")
    public Examination save(Examination examination) {
        return DataAccessGuard.call("Database error while saving examination.", () -> {
            ExaminationJpaEntity entity = repository
                .findById(new ExaminationIdEmbeddable(examination.getId().id()))
                .orElseGet(mapper::newEntity);
            mapper.copyInto(examination, entity);
            repository.saveAndFlush(entity);
            return examination;
        });
    }

    @Override
    @Transactional
    @SuppressWarnings("null")
    public void delete(Examination examination) {
        DataAccessGuard.run("Database error while deleting examination.",
            () -> repository
                .findById(new ExaminationIdEmbeddable(examination.getId().id()))
                .ifPresent(repository::delete));
    }


}