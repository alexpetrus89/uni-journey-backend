package com.alex.unijourneybackend.modules.examination.infrastructure.persistence;

import java.util.Collection;
import java.util.List;

import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

import com.alex.unijourneybackend.common.domain.time.AcademicYear;
import com.alex.unijourneybackend.common.infrastructure.persistence.DataAccessGuard;
import com.alex.unijourneybackend.modules.course.domain.valueobject.CourseId;
import com.alex.unijourneybackend.modules.course.domain.valueobject.CourseModuleId;
import com.alex.unijourneybackend.modules.examination.application.port.out.ModuleResultRepositoryPort;
import com.alex.unijourneybackend.modules.examination.domain.model.ModuleResult;
import com.alex.unijourneybackend.modules.examination.domain.valueobject.ExaminationId;
import com.alex.unijourneybackend.modules.student.domain.valueobject.Register;

@Repository
@Transactional(readOnly = true)
public class ModuleResultPersistenceAdapter implements ModuleResultRepositoryPort {

    private static final String FIND_ERROR = "Database error while fetching module results.";

    private final ModuleResultJpaRepository repository;

    public ModuleResultPersistenceAdapter(ModuleResultJpaRepository repository) {
        this.repository = repository;
    }

    @Override
    public List<ModuleResult> findByRegisterAndCourseId(Register register, CourseId courseId) {
        return DataAccessGuard.call(FIND_ERROR, () -> repository
            .findByRegisterAndCourseIdOrderByDateAsc(register.value(), courseId.id()).stream().map(ModuleResultPersistenceAdapter::toDomain).toList());
    }

    @Override
    public List<ModuleResult> findByRegister(Register register) {
        return DataAccessGuard.call(FIND_ERROR, () -> repository
            .findByRegisterOrderByDateAsc(register.value()).stream().map(ModuleResultPersistenceAdapter::toDomain).toList());
    }

    @Override
    public List<ModuleResult> findByCourseId(CourseId courseId) {
        return DataAccessGuard.call(FIND_ERROR, () -> repository
            .findByCourseId(courseId.id()).stream().map(ModuleResultPersistenceAdapter::toDomain).toList());
    }

    @Override
    @Transactional
    public void saveAll(Collection<ModuleResult> results) {
        DataAccessGuard.run("Database error while saving module results.", () -> {
            for (ModuleResult result : results) {
                ModuleResultJpaEntity entity = repository.findById(result.getId()).orElseGet(() -> new ModuleResultJpaEntity(result.getId()));
                entity.setRegister(result.getRegister().value());
                entity.setCourseId(result.getCourseId().id());
                entity.setModuleId(result.getModuleId().id());
                entity.setModuleNameSnapshot(result.getModuleNameSnapshot());
                entity.setCfu(result.getCfu());
                entity.setGrade(result.getGrade());
                entity.setWithHonors(result.isWithHonors());
                entity.setDate(result.getDate());
                entity.setAcademicYear(result.getAcademicYear().startYear());
                entity.setValidThrough(result.getValidThrough().startYear());
                entity.setExaminationId(result.getExaminationId() == null ? null : result.getExaminationId().id());
                repository.save(entity);
            }
            repository.flush();
        });
    }

    private static ModuleResult toDomain(ModuleResultJpaEntity e) {
        return ModuleResult.restore(
            e.getId(),
            new Register(e.getRegister()),
            new CourseId(e.getCourseId()),
            new CourseModuleId(e.getModuleId()),
            e.getModuleNameSnapshot(),
            e.getCfu(),
            e.getGrade(),
            e.isWithHonors(),
            e.getDate(),
            new AcademicYear(e.getAcademicYear()),
            new AcademicYear(e.getValidThrough() == null ? e.getAcademicYear() : e.getValidThrough()),
            e.getExaminationId() == null ? null : new ExaminationId(e.getExaminationId())
        );
    }
}
