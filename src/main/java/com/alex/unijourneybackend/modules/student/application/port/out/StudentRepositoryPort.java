package com.alex.unijourneybackend.modules.student.application.port.out;

import java.util.Collection;
import java.util.List;
import java.util.Optional;


import com.alex.unijourneybackend.common.domain.pagination.PageQuery;
import com.alex.unijourneybackend.common.domain.pagination.PageResult;
import com.alex.unijourneybackend.modules.student.domain.model.Student;
import com.alex.unijourneybackend.modules.student.domain.valueobject.Register;
import com.alex.unijourneybackend.modules.user.domain.valueobject.UserId;
public interface StudentRepositoryPort {

    /**
     * Retrieves a page of students.
     * @param query The pagination information.
     * @return A page of students.
     */
    PageResult<Student> findAll(PageQuery query);

    /**
     * Retrieves a student by their ID.
     * @param id The student ID.
     * @return The student.
     */
    Optional<Student> findById(UserId id);

    /**
     * Retrieves a student by their username.
     * @param username The student username.
     * @return The student.
     */
    Optional<Student> findByUsername(String username);

    /**
     * Retrieves all students with the given registers.
     */
    List<Student> findByRegisters(Collection<Register> registers);

    /**
     * Creates a new student.
     * @param student The student to create.
     * @return The created student.
     */
    Student create(Student student);


    /**
     * Updates an existing student.
     * @param student The student to update.
     */
    void save(Student student);

    /**
     * Deletes a student.
     * @param student The student to delete.
     */
    void delete(Student student);

    /**
     * Checks if a student with the given register exists
     * @param register The register to check.
     * @return true if a student with the given register exists, false otherwise.
    */
    boolean existsByRegister(Register register);


}