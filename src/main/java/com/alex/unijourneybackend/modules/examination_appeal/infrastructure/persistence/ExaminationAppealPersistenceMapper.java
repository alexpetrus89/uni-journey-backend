package com.alex.unijourneybackend.modules.examination_appeal.infrastructure.persistence;

import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;

import org.springframework.stereotype.Component;

import com.alex.unijourneybackend.modules.course.domain.valueobject.CourseId;
import com.alex.unijourneybackend.modules.course.infrastructure.persistence.embeddable.CourseIdEmbeddable;
import com.alex.unijourneybackend.modules.examination_appeal.domain.model.ExaminationAppeal;
import com.alex.unijourneybackend.modules.professor.domain.valueobject.ProfessorCode;
import com.alex.unijourneybackend.modules.professor.infrastructure.persistence.embeddable.ProfessorCodeEmbeddable;
import com.alex.unijourneybackend.modules.student.domain.valueobject.Register;

@Component
public class ExaminationAppealPersistenceMapper {

    public ExaminationAppealJpaEntity newEntity() { return new ExaminationAppealJpaEntity(); }

    public ExaminationAppeal toDomain(ExaminationAppealJpaEntity e) {
        return ExaminationAppeal.restore(
            e.getId(),
            new CourseId(e.getCourseId().id()),
            new ProfessorCode(e.getProfessorCode().value()),
            e.getDescription(),
            e.getDate(),
            e.getRegisters().stream().map(Register::new).collect(Collectors.toSet()));
    }

    public void copyInto(ExaminationAppeal a, ExaminationAppealJpaEntity e) {
        // corso e snapshot del docente non cambiano dopo la creazione
        if (e.getCourseId() == null) {
            e.setCourseId(new CourseIdEmbeddable(a.getCourseId().id()));
            e.setProfessorCode(new ProfessorCodeEmbeddable(a.getProfessorCode().value()));
        }
        e.setDescription(a.getDescription());
        e.setDate(a.getDate());

        Set<String> wanted = a
            .getRegisters()
            .stream()
            .map(register -> Objects.requireNonNull(register).value())
            .collect(Collectors.toSet());
        // diff in place: nessuna riga cancellata e reinserita inutilmente
        e.getRegisters().retainAll(wanted);
        e.getRegisters().addAll(wanted);
    }


}