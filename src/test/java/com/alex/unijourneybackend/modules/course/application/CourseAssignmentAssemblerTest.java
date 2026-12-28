package com.alex.unijourneybackend.modules.course.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.Set;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import com.alex.unijourneybackend.common.domain.pagination.PageResult;
import com.alex.unijourneybackend.modules.course.application.readmodel.AssignableProfessorView;
import com.alex.unijourneybackend.modules.course.application.readmodel.CourseAssignmentAssembler;
import com.alex.unijourneybackend.modules.course.application.readmodel.CourseAssignmentView;
import com.alex.unijourneybackend.modules.course.domain.enums.CourseType;
import com.alex.unijourneybackend.modules.course.domain.enums.MiurAcronymType;
import com.alex.unijourneybackend.modules.course.domain.model.Course;
import com.alex.unijourneybackend.modules.course.domain.model.CourseModule;
import com.alex.unijourneybackend.modules.degree_course.domain.valueobject.DegreeCourseId;
import com.alex.unijourneybackend.modules.professor.application.port.out.ProfessorRepositoryPort;
import com.alex.unijourneybackend.modules.professor.domain.model.Professor;
import com.alex.unijourneybackend.modules.professor.domain.valueobject.ProfessorCode;
import com.alex.unijourneybackend.modules.user.application.api.AccountDirectory;
import com.alex.unijourneybackend.modules.user.application.api.AccountSummary;
import com.alex.unijourneybackend.modules.user.domain.valueobject.RoleType;
import com.alex.unijourneybackend.modules.user.domain.valueobject.UserId;

class CourseAssignmentAssemblerTest {

    private static final UserId ROSSI = UserId.newId();
    private static final UserId BIANCHI = UserId.newId();

    private final ProfessorRepositoryPort professors = mock(ProfessorRepositoryPort.class);
    private final AccountDirectory accounts = mock(AccountDirectory.class);
    private final CourseAssignmentAssembler assembler = new CourseAssignmentAssembler(professors, accounts);

    @BeforeEach
    void setUp() {
        when(professors.findAll(any())).thenReturn(new PageResult<>(List.of(
            new Professor(ROSSI, new ProfessorCode("PROF0001")), new Professor(BIANCHI, new ProfessorCode("PROF0002"))), 2));
        when(accounts.findAllById(any())).thenReturn(Map.of(ROSSI, account(ROSSI, "Mario", "Rossi"), BIANCHI, account(BIANCHI, "Anna", "Bianchi")));
    }

    private static AccountSummary account(UserId id, String firstName, String lastName) {
        return new AccountSummary(id, lastName.toLowerCase() + "@unijourney.test", firstName, lastName, LocalDate.of(1970, 1, 1), 56,
            "TAXCODE", null, "Via Roma 1", "Bari", "Italy", "70100", Set.of(RoleType.PROFESSOR));
    }

    @Test
    void professorsAreSortedByLastName() {
        assertThat(assembler.assignableProfessors()).extracting(AssignableProfessorView::lastName).containsExactly("Bianchi", "Rossi");
    }

    @Test
    void aRemovedProfessorIsToldApartFromNobody() {
        Course course = new Course(MiurAcronymType.values()[0], "Tecnologia", CourseType.values()[0], 12, true, 2,
            new ProfessorCode("GONE0001"), DegreeCourseId.newId());
        course.defineModules(List.of(
            CourseModule.create(1, "Meccanica", 6, new ProfessorCode("PROF0001")), CourseModule.create(2, "Materiali", 6, null)));

        CourseAssignmentView view = assembler.assemble(List.of(course)).getFirst();

        assertThat(view.professor()).isEqualTo(new CourseAssignmentView.Professor("GONE0001", null, null, false));
        assertThat(view.modules().getFirst().professor()).isEqualTo(new CourseAssignmentView.Professor("PROF0001", "Mario", "Rossi", true));
        assertThat(view.modules().getLast().professor()).isNull();
    }
}
