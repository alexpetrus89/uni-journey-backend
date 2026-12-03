package com.alex.unijourneybackend.modules.examination_outcome.application;

import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyCollection;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Set;
import java.util.UUID;

import org.junit.jupiter.api.Test;

import com.alex.unijourneybackend.common.domain.exception.ConflictOfInterestException;
import com.alex.unijourneybackend.common.events.application.port.out.DomainEventPublisher;
import com.alex.unijourneybackend.modules.course.application.port.out.CourseRepositoryPort;
import com.alex.unijourneybackend.modules.course.domain.valueobject.CourseId;
import com.alex.unijourneybackend.modules.examination_appeal.application.support.ProfessorAppealAccess;
import com.alex.unijourneybackend.modules.examination_appeal.domain.model.ExaminationAppeal;
import com.alex.unijourneybackend.modules.examination_outcome.application.command.record.RecordOutcomeCommand;
import com.alex.unijourneybackend.modules.examination_outcome.application.command.record.RecordOutcomeHandler;
import com.alex.unijourneybackend.modules.examination_outcome.application.port.out.ExaminationOutcomeRepositoryPort;
import com.alex.unijourneybackend.modules.examination_outcome.application.readmodel.AppealOutcomeRowAssembler;
import com.alex.unijourneybackend.modules.professor.domain.model.Professor;
import com.alex.unijourneybackend.modules.professor.domain.valueobject.ProfessorCode;
import com.alex.unijourneybackend.modules.student.application.port.out.StudentRepositoryPort;
import com.alex.unijourneybackend.modules.student.domain.model.StudyPlan;
import com.alex.unijourneybackend.modules.student.domain.model.Student;
import com.alex.unijourneybackend.modules.student.domain.valueobject.Register;
import com.alex.unijourneybackend.modules.degree_course.domain.valueobject.DegreeCourseId;
import com.alex.unijourneybackend.modules.user.application.api.AccountDirectory;
import com.alex.unijourneybackend.modules.user.domain.valueobject.UserId;

/** A professor who is also a student cannot record a result for their own register. */
class RecordOutcomeConflictOfInterestTest {

    private static final LocalDate APPEAL_DAY = LocalDate.of(2026, 12, 1);
    private static final Register REGISTER = new Register("100001");
    private static final ProfessorCode CODE = new ProfessorCode("PROF0001");

    @Test
    void theProfessorCannotGradeTheirOwnRegister() {
        UserId account = UserId.newId();
        ExaminationAppeal appeal = ExaminationAppeal.restore(
            1L, new CourseId(UUID.randomUUID()), CODE, "Appello", APPEAL_DAY, Set.of(REGISTER));

        ProfessorAppealAccess access = mock(ProfessorAppealAccess.class);
        Professor professor = new Professor(account, CODE);
        when(access.professor("prof@example.com")).thenReturn(professor);
        when(access.managedAppeal(professor, 1L)).thenReturn(appeal);

        StudentRepositoryPort students = mock(StudentRepositoryPort.class);
        Student ownStudentProfile = new Student(account, REGISTER, DegreeCourseId.newId(), new StudyPlan("ORD270", Set.of()));
        when(students.findByRegisters(anyCollection())).thenReturn(List.of(ownStudentProfile));

        ExaminationOutcomeRepositoryPort outcomes = mock(ExaminationOutcomeRepositoryPort.class);
        RecordOutcomeHandler handler = new RecordOutcomeHandler(
            outcomes, students, mock(CourseRepositoryPort.class), access, mock(AppealOutcomeRowAssembler.class),
            mock(DomainEventPublisher.class), Clock.fixed(Instant.parse("2026-12-03T10:00:00Z"), ZoneOffset.UTC),
            mock(AccountDirectory.class));

        assertThatThrownBy(() -> handler.handle(new RecordOutcomeCommand("prof@example.com", 1L, REGISTER.value(), true, 28, false)))
            .isInstanceOf(ConflictOfInterestException.class);
        verify(outcomes, never()).save(any());
    }
}
