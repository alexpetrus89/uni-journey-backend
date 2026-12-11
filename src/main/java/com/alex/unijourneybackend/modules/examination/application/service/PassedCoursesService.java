package com.alex.unijourneybackend.modules.examination.application.service;

import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.alex.unijourneybackend.modules.course.domain.valueobject.CourseId;
import com.alex.unijourneybackend.modules.examination.application.port.out.ExaminationRepositoryPort;
import com.alex.unijourneybackend.modules.examination.domain.model.Examination;
import com.alex.unijourneybackend.modules.student.application.port.out.PassedCoursesPort;
import com.alex.unijourneybackend.modules.student.domain.valueobject.Register;

/** The booklet as the student careers see it: which courses a register has passed. */
@Service
public class PassedCoursesService implements PassedCoursesPort {

    private final ExaminationRepositoryPort port;

    public PassedCoursesService(ExaminationRepositoryPort port) {
        this.port = port;
    }

    @Override
    @Transactional(readOnly = true)
    public Set<CourseId> passedCourseIds(Register register) {
        return port.findByRegister(Objects.requireNonNull(register, "register must not be null")).stream()
            .map(exam -> exam.getCourseId())
            .filter(Objects::nonNull)   // a deleted course leaves only its name in the booklet
            .collect(Collectors.toUnmodifiableSet());
    }
}
