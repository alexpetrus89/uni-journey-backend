package com.alex.unijourneybackend.modules.examination_appeal.application.command.book;

import java.time.Clock;
import java.time.LocalDate;
import java.util.List;
import java.util.NoSuchElementException;
import java.util.Objects;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.alex.unijourneybackend.common.application.bus.command.CommandHandler;
import com.alex.unijourneybackend.common.domain.exception.StateConflictException;
import com.alex.unijourneybackend.common.domain.time.AcademicYear;
import com.alex.unijourneybackend.common.events.application.port.out.DomainEventPublisher;
import com.alex.unijourneybackend.modules.course.application.port.out.CourseRepositoryPort;
import com.alex.unijourneybackend.modules.course.domain.model.Course;
import com.alex.unijourneybackend.modules.examination.application.port.out.ExaminationRepositoryPort;
import com.alex.unijourneybackend.modules.examination.application.port.out.ModuleResultRepositoryPort;
import com.alex.unijourneybackend.modules.examination_appeal.application.port.out.ExaminationAppealRepositoryPort;
import com.alex.unijourneybackend.modules.examination_appeal.application.readmodel.AppealView;
import com.alex.unijourneybackend.modules.examination_appeal.application.readmodel.AppealViewAssembler;
import com.alex.unijourneybackend.modules.examination_appeal.application.support.AbstractExaminationAppealApplicationService;
import com.alex.unijourneybackend.modules.examination_appeal.application.support.ExamAccess;
import com.alex.unijourneybackend.modules.examination_appeal.application.support.MissingPrerequisites;
import com.alex.unijourneybackend.modules.examination_appeal.domain.exception.ExamNotOpenException;
import com.alex.unijourneybackend.modules.examination_appeal.domain.exception.PrerequisitesMissingException;
import com.alex.unijourneybackend.modules.examination_appeal.domain.model.ExaminationAppeal;
import com.alex.unijourneybackend.modules.professor.application.port.out.ProfessorRepositoryPort;
import com.alex.unijourneybackend.modules.student.application.api.ConditionalEnrollments;
import com.alex.unijourneybackend.modules.student.application.port.out.StudentRepositoryPort;
import com.alex.unijourneybackend.modules.student.domain.model.Student;

@Service
public class BookAppealHandler
    extends AbstractExaminationAppealApplicationService
    implements CommandHandler<BookAppealCommand, AppealView> {

    private final ExaminationAppealRepositoryPort port;
    private final ExaminationRepositoryPort examinationPort;
    private final StudentRepositoryPort studentPort;
    private final AppealViewAssembler assembler;
    private final Clock clock;
    private final CourseRepositoryPort coursePort;
    private final ExamAccess access;
    private final MissingPrerequisites prerequisites;
    private final ConditionalEnrollments conditional;
    private final ProfessorRepositoryPort professorPort;
    private final ModuleResultRepositoryPort moduleResultPort;

    public BookAppealHandler(
        ExaminationAppealRepositoryPort port,
        ExaminationRepositoryPort examinationPort,
        StudentRepositoryPort studentPort,
        AppealViewAssembler assembler,
        Clock clock,
        DomainEventPublisher publisher,
        ProfessorRepositoryPort professorPort,
        ModuleResultRepositoryPort moduleResultPort,
        CourseRepositoryPort coursePort,
        ExamAccess access,
        MissingPrerequisites prerequisites,
        ConditionalEnrollments conditional
    ) {
        super(publisher);
        this.prerequisites = prerequisites;
        this.conditional = conditional;
        this.coursePort = coursePort;
        this.access = access;
        this.moduleResultPort = moduleResultPort;
        this.professorPort = professorPort;
        this.port = port;
        this.examinationPort = examinationPort;
        this.studentPort = studentPort;
        this.assembler = assembler;
        this.clock = clock;
    }

    @Override
    @Transactional
    public AppealView handle(BookAppealCommand command) {
        Objects.requireNonNull(command.appealId(), "appeal  Id must not be null");

        Student student = studentPort.findByUsername(Objects.requireNonNull(command.username(), "username must not be null"))
            .orElseThrow(() -> new NoSuchElementException("Student with username '%s' not found.".formatted(command.username())));
        student.assertActive();   // a closed career books nothing
        conditional.requireVerified(student.getId());   // nor one entered with a degree nobody has verified
        studentPort.requireOpen(student.getRegister());   // nor one that is being closed now: a change of degree course cancels the bookings it finds


        ExaminationAppeal appeal = port
            .findById(Objects.requireNonNull(command.appealId(), "appeal Id must not be null"))
            .orElseThrow(() -> new NoSuchElementException("Examination appeal with id '%s' not found.".formatted(command.appealId())));

        // conflict of interest: the same person as professor of this appeal
        appeal.assertNotManagedByBooker(professorPort.findById(student.getId()).map(professor -> Objects.requireNonNull(professor).getProfessorCode()));

        if (!student.hasCourseInStudyPlan(appeal.getCourseId()))
            throw new StateConflictException("The course of this appeal is not in the student's study plan.");

        if (examinationPort.existsByRegisterAndCourseId(
            Objects.requireNonNull(student.getRegister()),
            Objects.requireNonNull(appeal.getCourseId())))
            throw new StateConflictException("The student has already passed this course.");

        // a module passed in the academic year of the appeal counts until 31 August: no retake
        if (appeal.isForModule()) {
            AcademicYear year = AcademicYear.of(appeal.getDate());
            boolean modulePassed = moduleResultPort.findByRegisterAndCourseId(student.getRegister(), appeal.getCourseId()).stream()
                .anyMatch(result -> result.getModuleId().equals(appeal.getModuleId()) && result.isValidIn(year));
            if (modulePassed)
                throw new StateConflictException("The student has already passed this module in the academic year " + year + ".");
        }

        assertOpen(student, appeal);
        List<String> missing = prerequisites.of(student, List.of(appeal.getCourseId())).getOrDefault(appeal.getCourseId(), List.of());
        if (!missing.isEmpty()) throw new PrerequisitesMissingException(missing);

        LocalDate today = LocalDate.now(clock);
        appeal.book(student.getRegister(), today);      // data futura e non già prenotato

        AppealView view = assembler.forStudent(port.save(appeal), student, today);
        publishAppealBookedEvent(command.username(), student, view.course());
        return view;
    }

    /** Not an exam of a later year, nor one whose lectures are not over on the day of the appeal. */
    private void assertOpen(Student student, ExaminationAppeal appeal) {
        Course course = coursePort.findById(appeal.getCourseId())
            .orElseThrow(() -> new NoSuchElementException("Course with id '%s' not found.".formatted(appeal.getCourseId())));
        LocalDate opensOn = access.opensOn(student, course, appeal.getModuleId());
        if (appeal.getDate().isBefore(opensOn)) throw new ExamNotOpenException(opensOn);
    }
}
