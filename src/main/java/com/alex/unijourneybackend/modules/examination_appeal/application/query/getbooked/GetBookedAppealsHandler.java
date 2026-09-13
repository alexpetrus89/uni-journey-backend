package com.alex.unijourneybackend.modules.examination_appeal.application.query.getbooked;

import java.util.List;
import java.util.NoSuchElementException;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.alex.unijourneybackend.modules.examination_appeal.domain.model.ExaminationAppeal;
import com.alex.unijourneybackend.modules.examination_appeal.port.ExaminationAppealRepositoryPort;
import com.alex.unijourneybackend.modules.examination_appeal.web.dto.ExaminationAppealDto;
import com.alex.unijourneybackend.modules.examination_appeal.web.mapper.ExaminationAppealMapper;
import com.alex.unijourneybackend.modules.professor.domain.model.Professor;
import com.alex.unijourneybackend.modules.student.domain.model.Student;
import com.alex.unijourneybackend.modules.student.domain.service.StudentResolver;
import com.alex.unijourneybackend.modules.student.domain.valueobject.Register;
import com.alex.unijourneybackend.modules.student.web.dto.request.StudentRequest;
import com.alex.unijourneybackend.modules.study_plan.domain.model.StudyPlan;
import com.alex.unijourneybackend.modules.study_plan.port.StudyPlanRepositoryPort;

@Service
public class GetBookedAppealsHandler {

    private final ExaminationAppealRepositoryPort appealPort;
    private final StudyPlanRepositoryPort studyPlanPort;
    private final StudentResolver studentResolver;

    public GetBookedAppealsHandler(
        ExaminationAppealRepositoryPort appealPort,
        StudyPlanRepositoryPort studyPlanPort,
        StudentResolver studentResolver
    ) {
        this.appealPort = appealPort;
        this.studyPlanPort = studyPlanPort;
        this.studentResolver = studentResolver;
    }

    @Transactional(readOnly = true)
    public List<ExaminationAppealDto> handle(GetBookedAppealsQuery query) {
        Student student = studentResolver.resolveByUsername(query.username());
        String register = student.getRegister().toString();

        StudyPlan studyPlan = studyPlanPort
            .findByStudentId(Objects.requireNonNull(student.getId(), "Student ID must not be null"))
            .orElseThrow(() -> new NoSuchElementException("Study plan not found for register: " + register));

        List<UUID> courseIds = studyPlan
            .getCourses()
            .stream()
            .map(course -> Objects.requireNonNull(course.getId().getId(), "Course ID must not be null"))
            .toList();


        Register studentRegister = new Register(register);

        return appealPort
            .findByCourseIds(Objects.requireNonNull(courseIds, "Course IDs must not be null"))
            .stream()
            .filter(appeal -> appeal.getRegisters().contains(studentRegister))
            .map(this::toDto)
            .toList();
    }

    private ExaminationAppealDto toDto(ExaminationAppeal appeal) {
        ExaminationAppealDto dto = ExaminationAppealMapper.toDto(appeal, Set.<StudentRequest>of());
        Professor professor = appeal.getCourse().getProfessor();
        dto.setProfessorFullName(professor != null ? professor.getFirstName() + " " + professor.getLastName() : null);
        return dto;
    }
}
