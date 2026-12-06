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

import com.alex.unijourneybackend.common.domain.pagination.PageQuery;
import com.alex.unijourneybackend.common.domain.pagination.PageResult;
import com.alex.unijourneybackend.common.infrastructure.persistence.DataAccessGuard;
import com.alex.unijourneybackend.modules.student.application.port.out.StudentRepositoryPort;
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
            Page<StudentJpaEntity> page = repository.findAll(PageRequest.of(query.page(), query.size()));
            return new PageResult<>(
                page.getContent().stream().map(mapper::toDomain).toList(),
                page.getTotalElements());
        });
    }

    @Override
    public Optional<Student> findById(UserId id) {
        return DataAccessGuard.call(
            "Database error while fetching student by id '%s'.".formatted(id),
            () -> repository.findById(id.id()).map(mapper::toDomain));
    }

    /** The username belongs to the account (user module): resolved to the account id first. */
    @Override
    public Optional<Student> findByUsername(String username) {
        return accounts.findByUsername(username).flatMap(account -> findById(account.id()));
    }

    @Override
    @SuppressWarnings("null")
    public List<Student> findByRegisters(Collection<Register> registers) {
        if (registers.isEmpty()) return List.of();
        return DataAccessGuard.call(FIND_ERROR, () -> repository
            .findByRegister_ValueIn(registers.stream().map(reg -> Objects.requireNonNull(reg).value()).toList())
            .stream().map(mapper::toDomain).toList());
    }


    @Override
    @Transactional
    public Student create(Student student) {
        return DataAccessGuard.call(
            "Database error while creating the student profile of '%s'.".formatted(student.getId()),
            () -> {
                StudentJpaEntity entity = mapper.newEntity();
                mapper.copyInto(student, entity);
                entityManager.persist(entity);   // id assigned (the account's): persist, not merge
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
                    .findById(student.getId().id())
                    .orElseThrow(() -> new NoSuchElementException("Student with id '%s' not found.".formatted(student.getId())));
                mapper.copyInto(student, entity); // il piano si sincronizza con diff in place
                repository.saveAndFlush(entity);
            });
    }

    @Override
    @Transactional
    public void delete(Student student) {
        DataAccessGuard.run(
            "Database error while deleting student with id '%s'.".formatted(student.getId()),
            () -> repository.findById(student.getId().id()).ifPresent(entity -> {
                    entity.markDeleted();
                    repository.saveAndFlush(entity);
                }));
    }

    @Override
    public boolean existsByRegister(Register register) {
        return DataAccessGuard.call("Database error while generating student register",
            () -> repository.existsByRegisterIncludingRemoved(register.value()));
    }

    @Override
    @Transactional
    public boolean restoreRemoved(UserId id) {
        return DataAccessGuard.call("Database error while restoring the student profile '%s'.".formatted(id),
            () -> repository.restoreRemoved(id.id()) > 0);
    }


}
