package com.alex.unijourneybackend.modules.student.application.service;

import java.util.Objects;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.alex.unijourneybackend.modules.course.application.port.out.ProfessorStudyPlanPort;
import com.alex.unijourneybackend.modules.course.domain.valueobject.CourseId;
import com.alex.unijourneybackend.modules.professor.application.port.out.ProfessorRepositoryPort;
import com.alex.unijourneybackend.modules.professor.domain.valueobject.ProfessorCode;
import com.alex.unijourneybackend.modules.student.application.port.out.StudentRepositoryPort;

/** The study plan of a professor's own student profile, for the course module (conflict of interest). */
@Service
public class ProfessorStudyPlanAdapter implements ProfessorStudyPlanPort {

    private final ProfessorRepositoryPort professorPort;
    private final StudentRepositoryPort studentPort;

    public ProfessorStudyPlanAdapter(ProfessorRepositoryPort professorPort, StudentRepositoryPort studentPort) {
        this.professorPort = professorPort;
        this.studentPort = studentPort;
    }

    @Override
    @Transactional(readOnly = true)
    public boolean isInOwnStudyPlan(ProfessorCode professorCode, CourseId courseId) {
        Objects.requireNonNull(courseId, "courseId must not be null");
        return professorPort.findByProfessorCode(Objects.requireNonNull(professorCode, "professorCode must not be null"))
            .flatMap(professor -> studentPort.findById(professor.getId()))
            .map(student -> student.hasCourseInStudyPlan(courseId))
            .orElse(false);
    }
}
