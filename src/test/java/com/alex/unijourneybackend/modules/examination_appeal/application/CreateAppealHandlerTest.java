package com.alex.unijourneybackend.modules.examination_appeal.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.time.Clock;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import com.alex.unijourneybackend.common.domain.exception.StateConflictException;
import com.alex.unijourneybackend.common.events.domain.model.DomainEvent;
import com.alex.unijourneybackend.modules.course.application.port.out.CourseRepositoryPort;
import com.alex.unijourneybackend.modules.course.domain.enums.CourseType;
import com.alex.unijourneybackend.modules.course.domain.enums.MiurAcronymType;
import com.alex.unijourneybackend.modules.course.domain.model.Course;
import com.alex.unijourneybackend.modules.course.domain.model.CourseModule;
import com.alex.unijourneybackend.modules.degree_course.domain.valueobject.DegreeCourseId;
import com.alex.unijourneybackend.modules.examination_appeal.application.command.create.CreateAppealCommand;
import com.alex.unijourneybackend.modules.examination_appeal.application.command.create.CreateAppealHandler;
import com.alex.unijourneybackend.modules.examination_appeal.application.port.out.ExaminationAppealRepositoryPort;
import com.alex.unijourneybackend.modules.examination_appeal.application.readmodel.AppealViewAssembler;
import com.alex.unijourneybackend.modules.examination_appeal.application.support.ProfessorAppealAccess;
import com.alex.unijourneybackend.modules.examination_appeal.domain.event.ExamAppealScheduledEvent;
import com.alex.unijourneybackend.modules.examination_appeal.domain.model.ExaminationAppeal;
import com.alex.unijourneybackend.modules.professor.domain.model.Professor;
import com.alex.unijourneybackend.modules.professor.domain.valueobject.ProfessorCode;
import com.alex.unijourneybackend.modules.user.domain.valueobject.UserId;

/** Publishing an appeal raises the event the students are notified from. */
class CreateAppealHandlerTest {

    private static final String USERNAME = "prof@example.com";
    private static final ProfessorCode CODE = new ProfessorCode("PROF0001");
    private static final LocalDate TODAY = LocalDate.of(2026, 12, 28);
    private static final LocalDate DATE = LocalDate.of(2027, 1, 20);

    private final ExaminationAppealRepositoryPort appeals = mock(ExaminationAppealRepositoryPort.class);
    private final CourseRepositoryPort courses = mock(CourseRepositoryPort.class);
    private final ProfessorAppealAccess access = mock(ProfessorAppealAccess.class);
    private final List<DomainEvent> published = new ArrayList<>();
    private final CreateAppealHandler handler = new CreateAppealHandler(appeals, courses, access, mock(AppealViewAssembler.class),
        Clock.fixed(TODAY.atStartOfDay().toInstant(ZoneOffset.UTC), ZoneOffset.UTC), published::addAll);

    private final Course course = new Course(MiurAcronymType.values()[0], "Tecnologia", CourseType.values()[0], 12, true, 2, CODE, DegreeCourseId.newId());

    @BeforeEach
    void setUp() {
        when(access.professor(USERNAME)).thenReturn(new Professor(UserId.newId(), CODE));
        when(courses.findById(course.getId())).thenReturn(Optional.of(course));
        when(appeals.save(any())).thenAnswer(inv -> {
            ExaminationAppeal a = inv.getArgument(0);
            return ExaminationAppeal.restore(42L, a.getCourseId(), a.getModuleId(), a.getProfessorCode(), a.getDescription(), a.getDate(), a.getRegisters());
        });
    }

    @Test
    void theEventCarriesTheSavedAppeal() {
        handler.handle(command(null, DATE));

        assertThat(published).singleElement().isInstanceOfSatisfying(ExamAppealScheduledEvent.class, event -> {
            assertThat(event.appealId()).isEqualTo(42L);
            assertThat(event.courseName()).isEqualTo("Tecnologia");
            assertThat(event.moduleName()).isNull();
            assertThat(event.date()).isEqualTo(DATE);
        });
    }

    @Test
    void theAppealOfAModuleNamesIt() {
        CourseModule module = CourseModule.create(1, "Materiali", 6, CODE);
        course.defineModules(List.of(module, CourseModule.create(2, "Meccanica", 6, null)));

        handler.handle(command(module.id().toString(), DATE));

        assertThat(published).singleElement().isInstanceOfSatisfying(ExamAppealScheduledEvent.class,
            event -> assertThat(event.moduleName()).isEqualTo("Materiali"));
    }

    @Test
    void aRefusedAppealRaisesNothing() {
        assertThatThrownBy(() -> handler.handle(command(null, TODAY))).isInstanceOf(StateConflictException.class);

        assertThat(published).isEmpty();
    }

    private CreateAppealCommand command(String moduleId, LocalDate date) {
        return new CreateAppealCommand(USERNAME, course.getId().id().toString(), moduleId, date, null);
    }
}
