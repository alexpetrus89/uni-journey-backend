package com.alex.unijourneybackend.modules.course.application.readmodel;

import java.util.Collection;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.function.Function;
import java.util.stream.Collectors;

import org.springframework.stereotype.Component;

import com.alex.unijourneybackend.common.domain.pagination.PageQuery;
import com.alex.unijourneybackend.modules.course.domain.model.Course;
import com.alex.unijourneybackend.modules.professor.application.port.out.ProfessorRepositoryPort;
import com.alex.unijourneybackend.modules.professor.domain.model.Professor;
import com.alex.unijourneybackend.modules.professor.domain.valueobject.ProfessorCode;
import com.alex.unijourneybackend.modules.user.application.api.AccountDirectory;
import com.alex.unijourneybackend.modules.user.application.api.AccountSummary;
import com.alex.unijourneybackend.modules.user.domain.valueobject.UserId;

/** Builds what the administrator sees of courses and professors; the professors are loaded with one query per response. */
@Component
public class CourseAssignmentAssembler {

    private final ProfessorRepositoryPort professorPort;
    private final AccountDirectory accounts;

    public CourseAssignmentAssembler(ProfessorRepositoryPort professorPort, AccountDirectory accounts) {
        this.professorPort = professorPort;
        this.accounts = accounts;
    }

    /** Every professor with a live profile, by last and first name. */
    public List<AssignableProfessorView> assignableProfessors() {
        List<Professor> professors = professorPort.findAll(PageQuery.unpaged()).content();
        Map<UserId, AccountSummary> byId = accounts.findAllById(professors.stream().map(Professor::getId).toList());
        return professors.stream()
            .filter(professor -> byId.containsKey(professor.getId()))
            .map(professor -> {
                AccountSummary account = Objects.requireNonNull(byId.get(professor.getId()));
                return new AssignableProfessorView(
                    professor.getProfessorCode().value(), account.firstName(), account.lastName(), account.username());
            })
            .sorted(Comparator.comparing(AssignableProfessorView::lastName, String.CASE_INSENSITIVE_ORDER)
                .thenComparing(AssignableProfessorView::firstName, String.CASE_INSENSITIVE_ORDER)
                .thenComparing(AssignableProfessorView::professorCode))
            .toList();
    }

    public List<CourseAssignmentView> assemble(Collection<Course> courses) {
        Map<String, AssignableProfessorView> live = assignableProfessors().stream()
            .collect(Collectors.toMap(AssignableProfessorView::professorCode, Function.identity()));
        return courses.stream()
            .map(course -> new CourseAssignmentView(
                course.getId().toString(),
                course.getName(),
                course.getType().name(),
                course.getCfu(),
                course.getYearOfStudy(),
                professor(course.getProfessorCode(), live),
                course.getModules().stream()
                    .map(module -> new CourseAssignmentView.Module(
                        module.id().toString(), module.name(), module.cfu(), professor(module.professorCode(), live)))
                    .toList()))
            .toList();
    }

    private static CourseAssignmentView.Professor professor(ProfessorCode code, Map<String, AssignableProfessorView> live) {
        if (code == null) return null;
        AssignableProfessorView view = live.get(code.value());
        return view == null
            ? new CourseAssignmentView.Professor(code.value(), null, null, false)
            : new CourseAssignmentView.Professor(code.value(), view.firstName(), view.lastName(), true);
    }
}
