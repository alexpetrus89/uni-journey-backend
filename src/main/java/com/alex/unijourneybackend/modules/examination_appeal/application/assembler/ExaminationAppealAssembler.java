package com.alex.unijourneybackend.modules.examination_appeal.application.assembler;

import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

import org.springframework.stereotype.Component;

import com.alex.unijourneybackend.modules.course.application.port.out.CourseRepositoryPort;
import com.alex.unijourneybackend.modules.course.domain.model.Course;
import com.alex.unijourneybackend.modules.course.domain.valueobject.CourseId;
import com.alex.unijourneybackend.modules.degree_course.application.port.out.DegreeCourseRepositoryPort;
import com.alex.unijourneybackend.modules.degree_course.domain.valueobject.DegreeCourseId;
import com.alex.unijourneybackend.modules.examination_appeal.domain.model.ExaminationAppeal;
import com.alex.unijourneybackend.modules.examination_appeal.web.dto.ExaminationAppealDto;
import com.alex.unijourneybackend.modules.professor.application.port.out.ProfessorRepositoryPort;
import com.alex.unijourneybackend.modules.professor.domain.valueobject.ProfessorCode;

@Component
public class ExaminationAppealAssembler {

    private final CourseRepositoryPort coursePort;
    private final DegreeCourseRepositoryPort degreeCoursePort;
    private final ProfessorRepositoryPort professorPort;

    public ExaminationAppealAssembler(
        CourseRepositoryPort coursePort,
        DegreeCourseRepositoryPort degreeCoursePort,
        ProfessorRepositoryPort professorPort
    ) {
        this.coursePort = coursePort;
        this.degreeCoursePort = degreeCoursePort;
        this.professorPort = professorPort;
    }

    public ExaminationAppealDto assemble(ExaminationAppeal appeal) {
        return toDto(appeal, new Lookups());
    }

    public List<ExaminationAppealDto> assembleAll(Collection<ExaminationAppeal> appeals) {
        Lookups lookups = new Lookups();
        return appeals.stream().map(a -> toDto(a, lookups)).toList();
    }

    private ExaminationAppealDto toDto(ExaminationAppeal appeal, Lookups lookups) {
        Course course = lookups.course(appeal.getCourseId());

        ExaminationAppealDto dto = new ExaminationAppealDto();
        dto.setId(appeal.getId());
        dto.setCourse(course.getName());
        dto.setDegreeCourse(lookups.degreeCourseName(course.getDegreeCourseId()));
        dto.setCourseCfu(course.getCfu().toString());
        dto.setProfessorCode(appeal.getProfessorCode().value());
        dto.setProfessorFullName(lookups.professorFullName(appeal.getProfessorCode()));
        dto.setDescription(appeal.getDescription());
        dto.setDate(appeal.getDate());
        return dto;
    }

    /** Cache per singola risposta: un corso, un corso di laurea o un docente si caricano una volta sola. */
    private final class Lookups {
        private final Map<CourseId, Course> courses = new HashMap<>();
        private final Map<DegreeCourseId, String> degreeNames = new HashMap<>();
        private final Map<ProfessorCode, String> professorNames = new HashMap<>();

        Course course(CourseId id) {
            return courses.computeIfAbsent(id, i -> coursePort
                .findById(Objects.requireNonNull(i, "Id cannot be null"))
                .orElseThrow(() -> new IllegalStateException("Course not found: " + i)));
        }

        String degreeCourseName(DegreeCourseId id) {
            return degreeNames
                .computeIfAbsent(id, i -> degreeCoursePort
                    .findById(Objects.requireNonNull(i, "Id cannot be null"))
                    .map(degreeCourse -> Objects.requireNonNull(degreeCourse, "Degree course cannot be null").getName())
                    .orElse(null));
        }

        String professorFullName(ProfessorCode code) {
            return professorNames.computeIfAbsent(code, c -> professorPort.findByProfessorCode(Objects.requireNonNull(c, "Professor code cannot be null"))
                .map(p -> Objects.requireNonNull(p, "Professor cannot be null").getFirstName() + " " + Objects.requireNonNull(p, "Professor cannot be null").getLastName())
                .orElse(null));
        }
    }


}