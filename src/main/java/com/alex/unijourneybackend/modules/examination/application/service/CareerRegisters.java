package com.alex.unijourneybackend.modules.examination.application.service;

import java.util.NoSuchElementException;
import java.util.Objects;

import org.springframework.stereotype.Component;

import com.alex.unijourneybackend.modules.student.application.port.out.StudentRepositoryPort;
import com.alex.unijourneybackend.modules.student.domain.model.Student;
import com.alex.unijourneybackend.modules.student.domain.valueobject.Register;

/** The register of one of the authenticated student's careers. */
@Component
public class CareerRegisters {

    private final StudentRepositoryPort studentPort;

    public CareerRegisters(StudentRepositoryPort studentPort) {
        this.studentPort = studentPort;
    }

    /**
     * @param username the student's username
     * @param register one of their careers' registers, null for the current career
     */
    public Register resolve(String username, String register) {
        Student student = studentPort
            .findByUsername(Objects.requireNonNull(username, "username must not be null"))
            .orElseThrow(() -> new NoSuchElementException("Student with username '%s' not found.".formatted(username)));

        return register == null
            ? Objects.requireNonNull(student.getRegister(), "Student register must not be null")
            // another career of the same student (e.g. the bachelor's booklet during the master)
            : studentPort.findCareers(student.getId()).stream()
                .map(career -> career.getRegister())
                .filter(own -> own.value().equals(register))
                .findFirst()
                .orElseThrow(() -> new NoSuchElementException("Career with register '%s' not found.".formatted(register)));
    }
}
