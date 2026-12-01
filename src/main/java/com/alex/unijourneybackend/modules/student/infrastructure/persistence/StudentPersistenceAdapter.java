package com.alex.unijourneybackend.modules.student.infrastructure.persistence;

import java.util.NoSuchElementException;
import java.util.Collection;
import java.util.List;
import java.util.Optional;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

import com.alex.unijourneybackend.common.domain.pagination.PageQuery;
import com.alex.unijourneybackend.common.domain.pagination.PageResult;
import com.alex.unijourneybackend.common.infrastructure.persistence.DataAccessGuard;
import com.alex.unijourneybackend.modules.user.infrastructure.persistence.UserUniqueConstraints;
import com.alex.unijourneybackend.modules.student.application.port.out.StudentRepositoryPort;
import com.alex.unijourneybackend.modules.student.domain.model.Student;
import com.alex.unijourneybackend.modules.student.domain.valueobject.Register;
import com.alex.unijourneybackend.modules.user.domain.valueobject.UserId;
import com.alex.unijourneybackend.modules.user.infrastructure.persistence.embeddable.UserIdEmbeddable;

@Repository
@Transactional(readOnly = true)
public class StudentPersistenceAdapter implements StudentRepositoryPort {

    private static final String FIND_ERROR = "Database error while fetching students.";

    private final StudentJpaRepository repository;
    private final StudentTypeMapper mapper;

    public StudentPersistenceAdapter(StudentJpaRepository repository, StudentTypeMapper mapper) {
        this.repository = repository;
        this.mapper = mapper;
    }

    @Override
    @SuppressWarnings("null")
    public PageResult<Student> findAll(PageQuery query) {
        return DataAccessGuard.call(FIND_ERROR, () -> {
            Page<StudentJpaEntity> page = repository.findAll(PageRequest.of(query.page(), query.size()));
            return new PageResult<>(
                page.getContent().stream().map(mapper::toDomain).toList(),
                page.getTotalElements());
        });
    }

    @Override
    @SuppressWarnings("null")
    public Optional<Student> findById(UserId id) {
        return DataAccessGuard.call(
            "Database error while fetching student by id '%s'.".formatted(id),
            () -> repository.findById(UserIdEmbeddable.of(id.id())).map(mapper::toDomain));
    }

    @Override
    @SuppressWarnings("null")
    public Optional<Student> findByUsername(String username) {
        return DataAccessGuard.call(FIND_ERROR, () -> repository.findByUsername(username).map(mapper::toDomain));
    }

    @Override
    @SuppressWarnings("null")
    public List<Student> findByRegisters(Collection<Register> registers) {
        if (registers.isEmpty()) return List.of();
        return DataAccessGuard.call(FIND_ERROR, () -> repository
            .findByRegister_ValueIn(registers.stream().map(Register::value).toList())
            .stream().map(mapper::toDomain).toList());
    }


    @Override
    @Transactional
    @SuppressWarnings("null")
    public Student create(Student student) {
        return DataAccessGuard.call(
            "Database error while registering student '%s'.".formatted(student.getUsername()),
            () -> {
                StudentJpaEntity entity = repository
                    .findById(UserIdEmbeddable.of(student.getId().id()))
                    .orElseGet(mapper::newEntity);
                mapper.copyInto(student, entity);
                repository.saveAndFlush(entity);
                return student; // stessa istanza: gli eventi registrati restano disponibili
            },
            UserUniqueConstraints.translatorFor(student));
    }

    @Override
    @Transactional
    @SuppressWarnings("null")
    public void save(Student student) {
    DataAccessGuard.run(
        "Database error while saving student '%s'.".formatted(student.getUsername()),
        () -> {
            StudentJpaEntity entity = repository
                .findById(UserIdEmbeddable.of(student.getId().id()))
                .orElseThrow(() -> new NoSuchElementException("Student with id '%s' not found.".formatted(student.getId())));
            mapper.copyInto(student, entity); // il piano si sincronizza con diff in place
            repository.saveAndFlush(entity);
        },
        UserUniqueConstraints.translatorFor(student));
    }

    @Override
    @Transactional
    @SuppressWarnings("null")
    public void delete(Student student) {
        DataAccessGuard.run(
            "Database error while deleting student with id '%s'.".formatted(student.getId()),
            () -> repository.findById(UserIdEmbeddable.of(student.getId().id())).ifPresent(repository::delete));
    }

    @Override
    @SuppressWarnings("null")
    public boolean existsByRegister(Register register) {
        return DataAccessGuard.call("Database error while generating student register",
            () -> repository.existsByRegister_Value(register.value()));
    }


}