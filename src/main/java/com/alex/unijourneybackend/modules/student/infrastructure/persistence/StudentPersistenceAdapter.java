package com.alex.unijourneybackend.modules.student.infrastructure.persistence;

import java.util.Collection;
import java.util.List;
import java.util.NoSuchElementException;
import java.util.Optional;
import java.util.Objects;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

import com.alex.unijourneybackend.common.domain.exception.StateConflictException;
import com.alex.unijourneybackend.common.domain.pagination.PageQuery;
import com.alex.unijourneybackend.common.domain.pagination.PageResult;
import com.alex.unijourneybackend.common.infrastructure.persistence.DataAccessGuard;
import com.alex.unijourneybackend.modules.course.domain.valueobject.CourseId;
import com.alex.unijourneybackend.modules.degree_course.domain.valueobject.DegreeCourseId;
import com.alex.unijourneybackend.modules.student.application.port.out.StudentRepositoryPort;
import com.alex.unijourneybackend.modules.student.domain.enums.CareerStatus;
import com.alex.unijourneybackend.modules.student.domain.model.Student;
import com.alex.unijourneybackend.modules.student.domain.valueobject.Register;
import com.alex.unijourneybackend.modules.user.application.api.AccountDirectory;
import com.alex.unijourneybackend.modules.user.domain.valueobject.UserId;

import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;

@Repository
@Transactional(readOnly = true)
public class StudentPersistenceAdapter implements StudentRepositoryPort {

    private static final String FIND_ERROR = "Database error while fetching students.";

    private final StudentJpaRepository repository;
    private final StudentTypeMapper mapper;
    private final AccountDirectory accounts;

    @PersistenceContext
    private EntityManager entityManager;

    public StudentPersistenceAdapter(StudentJpaRepository repository, StudentTypeMapper mapper, AccountDirectory accounts) {
        this.repository = repository;
        this.mapper = mapper;
        this.accounts = accounts;
    }

    @Override
    public PageResult<Student> findAll(PageQuery query) {
        return DataAccessGuard.call(FIND_ERROR, () -> {
            Page<StudentJpaEntity> page = repository.findByCurrentTrue(PageRequest.of(query.page(), query.size()));
            return new PageResult<>(page.getContent().stream().map(mapper::toDomain).toList(), page.getTotalElements());
        });
    }

    @Override
    public Optional<Student> findById(UserId id) {
        return DataAccessGuard.call(
            "Database error while fetching student by id '%s'.".formatted(id),
            () -> repository.findByAccountIdAndCurrentTrue(id.id()).map(mapper::toDomain));
    }

    @Override
    public List<Student> findCareers(UserId accountId) {
        return DataAccessGuard.call(
            "Database error while fetching the careers of student '%s'.".formatted(accountId),
            () -> repository.findByAccountIdOrderByEnrolledOnDescRegister_ValueDesc(accountId.id())
                .stream().map(mapper::toDomain).toList());
    }

    /** The username belongs to the account (user module): resolved to the account id first. */
    @Override
    public Optional<Student> findByUsername(String username) {
        return accounts.findByUsername(username).flatMap(account -> findById(account.id()));
    }

    @Override
    public List<UserId> findActiveAccountIdsByDegreeCourse(DegreeCourseId degreeCourseId) {
        return DataAccessGuard.call(
            "Database error while fetching the students of degree course '%s'.".formatted(degreeCourseId),
            () -> repository.findCurrentAccountIds(degreeCourseId.id(), CareerStatus.ACTIVE)
                .stream().map(UserId::new).toList());
    }

    @Override
    public List<PlannedCourse> findActiveByStudyPlanCourse(CourseId courseId) {
        return DataAccessGuard.call(
            "Database error while fetching the students of course '%s'.".formatted(courseId),
            () -> repository.findCurrentByStudyPlanCourse(courseId.id(), CareerStatus.ACTIVE).stream()
                .map(career -> new PlannedCourse(new Register(career.getRegister()), new UserId(career.getAccountId()),
                    career.getEnrolledOn().minusYears(career.getEntryYear() - 1L), career.getPlacement()))
                .toList());
    }

    @Override
    public List<Student> findByRegisters(Collection<Register> registers) {
        if (registers.isEmpty()) return List.of();
        return DataAccessGuard.call(
            FIND_ERROR, 
            () -> repository
                .findByRegister_ValueIn(registers.stream().map(reg -> Objects.requireNonNull(reg).value()).toList())
                .stream().map(mapper::toDomain).toList()
        );
    }


    @Override
    @Transactional
    public Student create(Student student) {
        return DataAccessGuard.call(
            "Database error while creating the student profile of '%s'.".formatted(student.getId()),
            () -> {
                // the new career becomes the current one
                repository.findByAccountIdOrderByEnrolledOnDescRegister_ValueDesc(student.getId().id())
                    .forEach(career -> career.setCurrent(false));
                repository.flush();
                StudentJpaEntity entity = mapper.newEntity();
                mapper.copyInto(student, entity);
                entity.setCurrent(true);
                entityManager.persist(entity);   // id assigned (the career's): persist, not merge
                entityManager.flush();
                return student; // stessa istanza: gli eventi registrati restano disponibili
            });
    }

    @Override
    @Transactional
    public void save(Student student) {
        DataAccessGuard.run(
            "Database error while saving student '%s'.".formatted(student.getId()),
            () -> {
                StudentJpaEntity entity = repository
                    .findById(student.getCareerId().id())
                    .orElseThrow(() -> new NoSuchElementException("Student with id '%s' not found.".formatted(student.getId())));
                mapper.copyInto(student, entity); // il piano si sincronizza con diff in place
                repository.saveAndFlush(entity);
            });
    }

    @Override
    @Transactional
    public void requireOpen(Register register) {
        boolean open = DataAccessGuard.call(FIND_ERROR, () -> repository.shareOpenCareer(register.value()).isPresent());
        if (!open) throw new StateConflictException("This career is closed.");
    }

    @Override
    @Transactional
    public void lockForClosing(Register register) {
        DataAccessGuard.run(FIND_ERROR, () -> repository.lockCareer(register.value()));
    }

    @Override
    @Transactional
    public void delete(Student student) {
        DataAccessGuard.run(
            "Database error while deleting student with id '%s'.".formatted(student.getId()),
            () -> {
                // the profile goes as a whole: every career of the account
                repository.findByAccountIdOrderByEnrolledOnDescRegister_ValueDesc(student.getId().id()).forEach(entity -> Objects.requireNonNull(entity).markDeleted());
                repository.flush();
            });
    }

    @Override
    public boolean existsByRegister(Register register) {
        return DataAccessGuard.call("Database error while generating student register", () -> repository.existsByRegisterIncludingRemoved(register.value()));
    }

    @Override
    @Transactional
    public boolean restoreRemoved(UserId id) {
        return DataAccessGuard.call("Database error while restoring the student profile '%s'.".formatted(id), () -> repository.restoreRemoved(id.id()) > 0);
    }


}
