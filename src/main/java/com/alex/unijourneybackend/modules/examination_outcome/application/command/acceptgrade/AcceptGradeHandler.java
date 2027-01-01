package com.alex.unijourneybackend.modules.examination_outcome.application.command.acceptgrade;

import java.time.Clock;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.NoSuchElementException;
import java.util.Objects;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.alex.unijourneybackend.common.application.bus.command.CommandHandler;
import com.alex.unijourneybackend.common.domain.exception.StateConflictException;
import com.alex.unijourneybackend.common.events.application.port.out.DomainEventPublisher;
import com.alex.unijourneybackend.modules.course.application.port.out.CourseRepositoryPort;
import com.alex.unijourneybackend.modules.course.domain.model.Course;
import com.alex.unijourneybackend.modules.course.domain.valueobject.CourseId;
import com.alex.unijourneybackend.modules.examination.application.readmodel.BookletEntryViewAssembler;
import com.alex.unijourneybackend.modules.examination.application.port.out.ExaminationRepositoryPort;
import com.alex.unijourneybackend.modules.examination_outcome.application.support.AbstractExaminationApplicationService;
import com.alex.unijourneybackend.modules.examination.domain.model.Examination;
import com.alex.unijourneybackend.common.domain.time.AcademicYear;
import com.alex.unijourneybackend.modules.examination.application.port.out.ModuleResultRepositoryPort;
import com.alex.unijourneybackend.modules.examination.domain.model.IntegratedExamProgress;
import com.alex.unijourneybackend.modules.examination.domain.model.ModuleResult;
import com.alex.unijourneybackend.modules.examination_outcome.application.readmodel.GradeAcceptanceView;
import com.alex.unijourneybackend.modules.examination_appeal.application.port.out.ExaminationAppealRepositoryPort;
import com.alex.unijourneybackend.modules.examination_appeal.domain.model.ExaminationAppeal;
import com.alex.unijourneybackend.modules.examination_outcome.application.port.out.ExaminationOutcomeRepositoryPort;
import com.alex.unijourneybackend.modules.examination_outcome.domain.model.ExaminationOutcome;
import com.alex.unijourneybackend.modules.regulation.application.api.RegulationDirectory;
import com.alex.unijourneybackend.modules.student.application.port.out.StudentRepositoryPort;
import com.alex.unijourneybackend.modules.student.domain.model.Student;
import com.alex.unijourneybackend.modules.student.domain.valueobject.Register;
import com.alex.unijourneybackend.modules.user.application.api.AccountDirectory;
import com.alex.unijourneybackend.modules.user.application.api.AccountSummary;

@Service
public class AcceptGradeHandler
    extends AbstractExaminationApplicationService
    implements CommandHandler<AcceptGradeCommand, GradeAcceptanceView> {

    private static final String BOOKLET_MESSAGE = "Grade registered in the booklet.";
    private static final String MODULE_MESSAGE = "Module grade registered: the course is recorded once every module is passed.";

    private final ExaminationRepositoryPort examinationPort;
    private final ExaminationOutcomeRepositoryPort outcomePort;
    private final ExaminationAppealRepositoryPort appealPort;
    private final CourseRepositoryPort coursePort;
    private final StudentRepositoryPort studentPort;
    private final BookletEntryViewAssembler assembler;
    private final AccountDirectory accounts;
    private final ModuleResultRepositoryPort moduleResultPort;
    private final RegulationDirectory regulations;
    private final Clock clock;

    public AcceptGradeHandler(
        ExaminationRepositoryPort examinationPort,
        ExaminationOutcomeRepositoryPort outcomePort,
        ExaminationAppealRepositoryPort appealPort,
        CourseRepositoryPort coursePort,
        StudentRepositoryPort studentPort,
        BookletEntryViewAssembler assembler,
        DomainEventPublisher publisher,
        AccountDirectory accounts,
        ModuleResultRepositoryPort moduleResultPort,
        RegulationDirectory regulations,
        Clock clock
    ) {
        super(publisher);
        this.moduleResultPort = moduleResultPort;
        this.regulations = regulations;
        this.clock = clock;
        this.accounts = accounts;
        this.examinationPort = examinationPort;
        this.outcomePort = outcomePort;
        this.appealPort = appealPort;
        this.coursePort = coursePort;
        this.studentPort = studentPort;
        this.assembler = assembler;
    }

    @Override
    @Transactional
    public GradeAcceptanceView handle(AcceptGradeCommand command) {
        Objects.requireNonNull(command.outcomeId(), "outcomeId must not be null");

        Student student = studentPort
            .findByUsername(Objects.requireNonNull(command.username(), "username must not be null"))
            .orElseThrow(() -> new NoSuchElementException("Student with username '%s' not found.".formatted(command.username())));
        Register register = Objects.requireNonNull(student.getRegister(), "Student register must not be null");

        // the same course may be entering the booklet now, recognised from another career
        studentPort.requireOpen(register);

        ExaminationOutcome outcome = outcomePort
            .findById(Objects.requireNonNull(command.outcomeId(), "outcomeId must not be null"))
            .orElseThrow(() -> new NoSuchElementException("Examination outcome with id '%s' not found.".formatted(command.outcomeId())));

        outcome.assertOwnedBy(register);
        outcome.assertCanBeAccepted();

        ExaminationAppeal appeal = appealPort
            .findById(Objects.requireNonNull(outcome.getAppealId(), "Appeal ID cannot be null for outcome " + outcome.getId()))
            .orElseThrow(() -> new NoSuchElementException("Examination appeal with id '%s' not found.".formatted(outcome.getAppealId())));

        CourseId courseId = Objects.requireNonNull(appeal.getCourseId(), "Course ID cannot be null for appeal " + appeal.getId());

        Course course = coursePort
            .findById(courseId)
            .orElseThrow(() -> new NoSuchElementException("Course not found for appeal " + appeal.getId()));

        if (examinationPort.existsByRegisterAndCourseId(register, courseId))
            throw new StateConflictException("This course is already registered in the booklet.");

        AccountSummary account = accounts.requireById(student.getId());   // names frozen in the booklet
        if (appeal.isForModule())
            return acceptModule(command, student, account, outcome, appeal, course);

        Examination examination = Objects.requireNonNull(Examination.of(
            course, register, account.firstName(), account.lastName(), outcome.getGrade(), outcome.isWithHonors(), appeal.getDate()), "Examination could not be created.");
        examinationPort.save(examination);

        outcome.resolve(BOOKLET_MESSAGE);
        outcomePort.save(outcome);

        publishExaminationAcceptedEvent(command.username(), student, examination.getCourseNameSnapshot(), examination.getGrade());
        return GradeAcceptanceView.recorded(assembler.assemble(examination, course));
    }

    /**
     * A module of an integrated course: the grade becomes a module result of the academic year
     * of the appeal. When every module counts in that year, the course goes in the booklet
     * with the CFU-weighted grade of its modules.
     */
    private GradeAcceptanceView acceptModule(
        AcceptGradeCommand command, Student student, AccountSummary account,
        ExaminationOutcome outcome, ExaminationAppeal appeal, Course course
    ) {
        Register register = student.getRegister();
        AcademicYear year = AcademicYear.of(appeal.getDate());
        List<ModuleResult> results = new ArrayList<>(moduleResultPort.findByRegisterAndCourseId(register, course.getId()));

        if (IntegratedExamProgress.of(course, results).isModulePassed(appeal.getModuleId(), year))
            throw new StateConflictException("This module is already passed in the academic year " + year + ".");

        // the rules of the year in which the student began, not today's: nobody's modules lapse earlier than promised
        AcademicYear validThrough = regulations.inForceOn(student.getYearsCountedFrom()).moduleValidThrough(year);
        ModuleResult result = ModuleResult.of(
            course, appeal.getModuleId(), register, outcome.getGrade(), outcome.isWithHonors(), appeal.getDate(), validThrough);
        results.add(result);
        IntegratedExamProgress progress = IntegratedExamProgress.of(course, results);

        if (!progress.isCompleteIn(year)) {
            moduleResultPort.saveAll(List.of(result));
            outcome.resolve(MODULE_MESSAGE);
            outcomePort.save(outcome);
            return GradeAcceptanceView.inProgress(assembler.partial(course, progress, year, LocalDate.now(clock)));
        }

        Examination examination = progress.record(register, account.firstName(), account.lastName(), year);
        examinationPort.save(examination);
        List<ModuleResult> recorded = progress.results().stream().filter(r -> r.isRecordedIn(examination)).toList();
        moduleResultPort.saveAll(recorded);

        outcome.resolve(BOOKLET_MESSAGE);
        outcomePort.save(outcome);

        publishExaminationAcceptedEvent(command.username(), student, examination.getCourseNameSnapshot(), examination.getGrade());
        return GradeAcceptanceView.recorded(assembler.assemble(examination, course, recorded));
    }


}
