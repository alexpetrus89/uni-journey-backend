package com.alex.unijourneybackend.modules.credit_recognition.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assertions.tuple;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.atLeastOnce;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.time.Clock;
import java.time.LocalDate;
import java.util.List;
import java.util.NoSuchElementException;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.boot.jdbc.test.autoconfigure.AutoConfigureTestDatabase;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.ComponentScan;
import org.springframework.context.annotation.FilterType;
import org.springframework.context.annotation.Import;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.postgresql.PostgreSQLContainer;
import jakarta.persistence.EntityManager;

import com.alex.unijourneybackend.common.domain.exception.DomainValidationException;
import com.alex.unijourneybackend.common.domain.exception.StateConflictException;
import com.alex.unijourneybackend.common.events.application.port.out.DomainEventPublisher;
import com.alex.unijourneybackend.common.events.domain.model.DomainEvent;
import com.alex.unijourneybackend.modules.course.domain.valueobject.CourseId;
import com.alex.unijourneybackend.modules.course.infrastructure.persistence.CoursePersistenceAdapter;
import com.alex.unijourneybackend.modules.course.infrastructure.persistence.CoursePersistenceMapper;
import com.alex.unijourneybackend.modules.credit_recognition.application.readmodel.CreditRecognitionView;
import com.alex.unijourneybackend.modules.credit_recognition.application.readmodel.CreditSheet;
import com.alex.unijourneybackend.modules.credit_recognition.application.service.CreditRecognitionDesk;
import com.alex.unijourneybackend.modules.credit_recognition.application.service.CreditRecognitionOpening;
import com.alex.unijourneybackend.modules.credit_recognition.application.service.CreditRecognitionService;
import com.alex.unijourneybackend.modules.credit_recognition.application.service.ExamRecognitionService;
import com.alex.unijourneybackend.modules.credit_recognition.domain.enums.CreditRecognitionStatus;
import com.alex.unijourneybackend.modules.credit_recognition.domain.event.CreditRecognitionEvaluatedEvent;
import com.alex.unijourneybackend.modules.credit_recognition.domain.event.CreditRecognitionOpenedEvent;
import com.alex.unijourneybackend.modules.credit_recognition.domain.model.Recognition;
import com.alex.unijourneybackend.modules.credit_recognition.infrastructure.persistence.JdbcCreditRecognitionRepository;
import com.alex.unijourneybackend.modules.curriculum.application.service.CurriculumCatalogService;
import com.alex.unijourneybackend.modules.curriculum.infrastructure.persistence.JdbcCurriculumRepository;
import com.alex.unijourneybackend.modules.degree_course.domain.valueobject.DegreeCourseId;
import com.alex.unijourneybackend.modules.degree_course.infrastructure.persistence.DegreeCoursePersistenceAdapter;
import com.alex.unijourneybackend.modules.degree_course.infrastructure.persistence.DegreeCoursePersistenceMapper;
import com.alex.unijourneybackend.modules.examination.application.port.out.ExaminationRepositoryPort;
import com.alex.unijourneybackend.modules.examination.application.service.PassedCoursesService;
import com.alex.unijourneybackend.modules.examination.infrastructure.persistence.ExaminationPersistenceAdapter;
import com.alex.unijourneybackend.modules.examination.infrastructure.persistence.ExaminationPersistenceMapper;
import com.alex.unijourneybackend.modules.examination.infrastructure.persistence.ModuleResultPersistenceAdapter;
import com.alex.unijourneybackend.modules.examination_appeal.application.service.AppealBookingService;
import com.alex.unijourneybackend.modules.examination_appeal.infrastructure.persistence.ExaminationAppealPersistenceAdapter;
import com.alex.unijourneybackend.modules.examination_appeal.infrastructure.persistence.ExaminationAppealPersistenceMapper;
import com.alex.unijourneybackend.modules.examination_outcome.application.service.PendingGradesService;
import com.alex.unijourneybackend.modules.examination_outcome.infrastructure.persistence.ExaminationOutcomePersistenceAdapter;
import com.alex.unijourneybackend.modules.examination_outcome.infrastructure.persistence.ExaminationOutcomePersistenceMapper;
import com.alex.unijourneybackend.modules.professor.application.port.out.ProfessorRepositoryPort;
import com.alex.unijourneybackend.modules.professor_duty.application.api.ProfessorDuties;
import com.alex.unijourneybackend.modules.professor_duty.domain.model.Duty;
import com.alex.unijourneybackend.modules.student.application.factory.StudentFactory;
import com.alex.unijourneybackend.modules.student.application.port.out.StudentRepositoryPort;
import com.alex.unijourneybackend.modules.student.application.readmodel.CareerViewAssembler;
import com.alex.unijourneybackend.modules.student.application.service.DegreeDeclarations;
import com.alex.unijourneybackend.modules.student.application.service.ElectiveCourses;
import com.alex.unijourneybackend.modules.student.application.service.ElectivePlacesService;
import com.alex.unijourneybackend.modules.student.application.service.StudentProfileService;
import com.alex.unijourneybackend.modules.student.domain.model.Student;
import com.alex.unijourneybackend.modules.student.domain.valueobject.Register;
import com.alex.unijourneybackend.modules.student.infrastructure.generator.RegisterGeneratorImpl;
import com.alex.unijourneybackend.modules.student.infrastructure.persistence.JdbcDegreeDeclarationRepository;
import com.alex.unijourneybackend.modules.student.infrastructure.persistence.StudentPersistenceAdapter;
import com.alex.unijourneybackend.modules.student.infrastructure.persistence.StudentTypeMapper;
import com.alex.unijourneybackend.modules.student.infrastructure.persistence.StudyPlanPersistenceMapper;
import com.alex.unijourneybackend.modules.user.application.api.AccountDirectory;
import com.alex.unijourneybackend.modules.user.application.api.AccountManagement;
import com.alex.unijourneybackend.modules.user.application.api.AccountSummary;
import com.alex.unijourneybackend.modules.user.domain.valueobject.RoleType;
import com.alex.unijourneybackend.modules.user.domain.valueobject.UserId;

/** On a real Postgres with the dev seed; each test is rolled back. Requires Docker. */
@Testcontainers
@DataJpaTest(properties = {
    "spring.cloud.vault.enabled=false",
    "spring.config.on-not-found=ignore",
    "DB_URL=jdbc:postgresql://replaced-by-service-connection/unused",
    "spring.flyway.locations=classpath:db/migration,classpath:db/seed"
})
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
@Import({ CreditRecognitionOpening.class, CreditRecognitionService.class, CreditRecognitionDesk.class, JdbcCreditRecognitionRepository.class,
    ExamRecognitionService.class, ElectivePlacesService.class, ElectiveCourses.class, PassedCoursesService.class,
    StudentProfileService.class, StudentFactory.class, RegisterGeneratorImpl.class, AppealBookingService.class,
    ExaminationAppealPersistenceAdapter.class, ExaminationAppealPersistenceMapper.class, PendingGradesService.class,
    ExaminationOutcomePersistenceAdapter.class, ExaminationOutcomePersistenceMapper.class, CoursePersistenceAdapter.class,
    CoursePersistenceMapper.class, ExaminationPersistenceAdapter.class, ExaminationPersistenceMapper.class, ModuleResultPersistenceAdapter.class, StudentPersistenceAdapter.class,
    StudentTypeMapper.class, StudyPlanPersistenceMapper.class, DegreeCoursePersistenceAdapter.class, DegreeCoursePersistenceMapper.class,
    CareerViewAssembler.class, JdbcDegreeDeclarationRepository.class, CurriculumCatalogService.class, JdbcCurriculumRepository.class })
@ComponentScan(basePackageClasses = CreditRecognitionDesk.class, useDefaultFilters = false,
    includeFilters = @ComponentScan.Filter(type = FilterType.REGEX, pattern = ".*EarnedCredits"))
class CreditRecognitionIntegrationTest {

    /** Marta Leone (V1027), graduated in INGEGNERIA DELLE TELECOMUNICAZIONI MAGISTRALE. */
    private static final UserId MARTA = new UserId(UUID.fromString("77777777-0000-4000-8000-000000000018"));
    private static final String USERNAME = "marta@unijourney.test";
    private static final UserId PROFESSOR = new UserId(UUID.fromString("66666666-0000-4000-8000-000000000004"));
    private static final String EVALUATOR = "professor@unijourney.test";
    private static final String ELECTRONICS = "INGEGNERIA ELETTRONICA MAGISTRALE";
    private static final String SIGNALS = "elaborazione avanzata dei segnali";

    @Container
    @ServiceConnection
    static final PostgreSQLContainer POSTGRES = new PostgreSQLContainer("postgres:18.7-alpine");

    @TestConfiguration
    static class ClockConfig {
        @Bean
        Clock clock() {
            return Clock.systemUTC();
        }
    }

    @Autowired private StudentProfileService profiles;
    @Autowired private CreditRecognitionService service;
    @Autowired private CreditRecognitionDesk desk;
    @Autowired private StudentRepositoryPort students;
    @Autowired private ExaminationRepositoryPort booklet;
    @Autowired private JdbcTemplate jdbc;
    @Autowired private EntityManager entityManager;
    @MockitoBean private DegreeDeclarations declarations;
    @MockitoBean private AccountDirectory accounts;
    @MockitoBean private AccountManagement management;
    @MockitoBean private ProfessorDuties duties;
    @MockitoBean private ProfessorRepositoryPort professors;
    @MockitoBean private DomainEventPublisher events;

    private DegreeCourseId electronics;

    @BeforeEach
    void people() {
        account(MARTA, USERNAME);
        account(PROFESSOR, EVALUATOR);
        electronics = degreeCourse(ELECTRONICS);
        when(duties.professorsOf(any(), any())).thenReturn(List.of());
        when(duties.professorsOf(Duty.CREDIT_RECOGNITIONS, electronics)).thenReturn(List.of(PROFESSOR));
        when(duties.degreeCoursesOf(EVALUATOR, Duty.CREDIT_RECOGNITIONS)).thenReturn(List.of(electronics));
        when(duties.isEntrusted(EVALUATOR, Duty.CREDIT_RECOGNITIONS, electronics)).thenReturn(true);
    }

    @Test
    void theEnrollmentOpensTheFileByItself() {
        Student career = enroll(ELECTRONICS, null);

        assertThat(service.mine(USERNAME)).singleElement().satisfies(file -> {
            assertThat(file.status()).isEqualTo(CreditRecognitionStatus.OPEN);
            assertThat(file.register()).isEqualTo(career.getRegister().value());
            assertThat(file.degreeCourse()).isEqualTo(ELECTRONICS);
            assertThat(file.hasEvaluator()).isTrue();
            assertThat(file.evaluation()).isNull();
        });
        assertThat(published()).singleElement().isInstanceOfSatisfying(CreditRecognitionOpenedEvent.class,
            event -> assertThat(event.degreeCourse()).isEqualTo(ELECTRONICS));
        assertThat(booklet.findByRegister(career.getRegister())).as("nothing counts before the answer").isEmpty();
    }

    @Test
    void nothingInCommonOpensNothing() {
        enroll("INGEGNERIA GESTIONALE MAGISTRALE", null);
        assertThat(service.mine(USERNAME)).isEmpty();
        verifyNoInteractions(events);
    }

    @Test
    void withoutAnEvaluatorTheFileOpensAndWaits() {
        when(duties.professorsOf(Duty.CREDIT_RECOGNITIONS, electronics)).thenReturn(List.of(MARTA));
        enroll(ELECTRONICS, null);
        assertThat(service.mine(USERNAME)).singleElement().satisfies(file -> assertThat(file.hasEvaluator()).as("nobody but the student").isFalse());
    }

    @Test
    void theProfessorSeesTheExamsOfTheMasterOnlyAndTheOneProposed() {
        enroll(ELECTRONICS, null);
        CreditSheet sheet = sheet();

        assertThat(sheet.exams()).as("not those of the bachelor's, nor the internship and the final exam").hasSize(11)
            .allSatisfy(exam -> assertThat(exam.degreeCourse()).isEqualTo("INGEGNERIA DELLE TELECOMUNICAZIONI MAGISTRALE"));
        assertThat(sheet.plan()).hasSize(11).noneSatisfy(course -> assertThat(course.elective()).isTrue());
        assertThat(sheet.plan().stream().filter(course -> !course.proposed().isEmpty()).map(CreditSheet.PlannedCourse::name))
            .containsExactlyInAnyOrder(SIGNALS, "attività a scelta dello studente");
        assertThat(sheet.mayRecognize()).isTrue();
        assertThat(sheet.mayReject()).isTrue();
    }

    @Test
    void whatIsRecognisedEntersTheBookletWithItsGrade() {
        Student career = enroll(ELECTRONICS, null);
        long appeal = bookedAppeal(career.getRegister());

        CreditSheet answered = desk.recognize(EVALUATOR, id(), "Welcome back", List.of(match(sheet(), SIGNALS, SIGNALS)));
        entityManager.clear();

        assertThat(answered.mayRecognize()).isFalse();
        assertThat(answered.mayReject()).isFalse();
        assertThat(booklet.findByRegister(career.getRegister())).singleElement().satisfies(exam -> {
            assertThat(exam.getCourseNameSnapshot()).isEqualTo(SIGNALS);
            assertThat(exam.getGrade()).isEqualTo(25);
            assertThat(exam.getRecognizedFrom()).contains(SIGNALS);
        });
        assertThat(service.mine(USERNAME).getFirst()).satisfies(file -> {
            assertThat(file.status()).isEqualTo(CreditRecognitionStatus.RECOGNIZED);
            assertThat(file.evaluation().note()).isEqualTo("Welcome back");
            assertThat(file.evaluation().recognized()).containsExactly(
                new CreditRecognitionView.Recognized(SIGNALS, 9, 25, false, List.of(SIGNALS)));
        });
        assertThat(jdbc.queryForObject("select count(*) from academic.examination_appeal_registers where examination_appeal_id = ?", Integer.class, appeal))
            .as("the booking").isZero();
        assertThat(published()).last().isInstanceOfSatisfying(CreditRecognitionEvaluatedEvent.class, event -> {
            assertThat(event.username()).isEqualTo(USERNAME);
            assertThat(event.recognized()).isTrue();
        });
        assertThat(service.ofAccount(MARTA)).singleElement()
            .satisfies(entry -> assertThat(entry.recognizedCourses()).containsExactly(SIGNALS));

        UUID id = id();
        assertThatThrownBy(() -> desk.reject(EVALUATOR, id, "No")).as("one answer").isInstanceOf(StateConflictException.class);
    }

    /** The exam in common had two modules: the new plan asks for what is in one of them. */
    @Test
    void aModuleOfAnIntegratedExamCountsAloneWithItsGrade() {
        UUID passed = course(SIGNALS, degreeCourse("INGEGNERIA DELLE TELECOMUNICAZIONI MAGISTRALE")).id();
        module(passed, 1, "filtri", 3, 22);
        UUID radar = module(passed, 2, "segnali radar", 6, 27);
        jdbc.update("update academic.courses set name = 'segnali radar', cfu = 6 where id = ?", course(SIGNALS, electronics).id());

        Student career = enroll(ELECTRONICS, null);
        assertThat(sheet().plan()).filteredOn(course -> course.name().equals("segnali radar")).singleElement()
            .satisfies(course -> assertThat(course.proposed()).containsExactly(radar));
        desk.recognize(EVALUATOR, id(), null, List.of(match(sheet(), "segnali radar", SIGNALS + " (segnali radar)")));
        entityManager.flush();
        entityManager.clear();

        assertThat(booklet.findByRegister(career.getRegister())).singleElement().satisfies(exam -> {
            assertThat(exam.getGrade()).isEqualTo(27);
            assertThat(exam.getRecognizedFrom()).contains(SIGNALS + " (segnali radar)");
        });
        assertThat(jdbc.queryForObject("select module_result_id from academic.credit_recognition_exams", UUID.class)).isEqualTo(radar);
    }

    /** With the result of who passed the course. */
    private UUID module(UUID course, int position, String name, int cfu, int grade) {
        UUID module = UUID.randomUUID();
        jdbc.update("insert into academic.course_modules (id, course_id, position, name, cfu) values (?, ?, ?, ?, ?)", module, course, position, name, cfu);
        return jdbc.queryForObject("""
            insert into academic.module_results (id, register, course_id, module_id, module_name_snapshot, cfu, grade, with_honors, result_date,
                                                 academic_year, examination_id)
            select gen_random_uuid(), register, course_id, ?, ?, ?, ?, false, examination_date, extract(year from examination_date), id
            from academic.examinations where course_id = ? and register = '100019' returning id""", UUID.class, module, name, cfu, grade, course);
    }

    @Test
    void anElectiveRecognisedFillsItsPlaceInThePlan() {
        // the first curriculum of a degree course like the others, with a place for one of two courses
        CourseId photonics = course("fotonica e optoelettronica", electronics);
        CourseId sonar = course("sistemi radar e sonar", electronics);
        UUID curriculum = UUID.randomUUID();
        jdbc.update("insert into academic.curricula (id, degree_course_id, name, position) values (?, ?, 'Segnali', 1)", curriculum, electronics.id());
        jdbc.update("insert into academic.curriculum_courses (curriculum_id, course_id, degree_course_id, year_of_study) values (?, ?, ?, 1)", curriculum,
            course(SIGNALS, electronics).id(), electronics.id());
        UUID slot = UUID.randomUUID();
        jdbc.update("insert into academic.curriculum_slots (id, curriculum_id, position, year_of_study, semester, cfu) values (?, ?, 1, 2, 1, 6)", slot, curriculum);
        for (CourseId option : List.of(photonics, sonar))
            jdbc.update("insert into academic.curriculum_slot_options (slot_id, course_id) values (?, ?)", slot, option.id());

        Student career = enroll(ELECTRONICS, "Segnali");
        assertThat(sheet().plan()).extracting(CreditSheet.PlannedCourse::name, CreditSheet.PlannedCourse::elective, CreditSheet.PlannedCourse::yearOfStudy)
            .containsExactly(tuple(SIGNALS, false, 1), tuple("fotonica e optoelettronica", true, 2), tuple("sistemi radar e sonar", true, 2));

        List<Recognition> both = List.of(match(sheet(), "fotonica e optoelettronica", "comunicazioni ottiche"),
            match(sheet(), "sistemi radar e sonar", "sistemi satellitari"));
        UUID id = id();
        assertThatThrownBy(() -> desk.recognize(EVALUATOR, id, null, both)).isInstanceOf(StateConflictException.class).hasMessageContaining("no place left");
        entityManager.clear();

        desk.recognize(EVALUATOR, id, null, both.subList(0, 1));
        entityManager.flush();
        entityManager.clear();
        assertThat(students.findById(MARTA).orElseThrow().getStudyPlan().getCourseIds()).contains(photonics);
        assertThat(booklet.findByRegister(career.getRegister())).extracting(exam -> exam.getCourseId()).containsExactly(photonics);
    }

    @Test
    void aGradeStillToAcceptForTheCourseComesFirst() {
        Student career = enroll(ELECTRONICS, null);
        long appeal = bookedAppeal(career.getRegister());
        jdbc.update("""
            insert into academic.examination_outcomes (accepted, examination_appeal_id, grade, graded, present, register, with_honors)
            values (false, ?, 28, true, true, ?, false)""", appeal, career.getRegister().value());
        UUID id = id();
        List<Recognition> same = List.of(match(sheet(), SIGNALS, SIGNALS));
        assertThatThrownBy(() -> desk.recognize(EVALUATOR, id, null, same)).isInstanceOf(StateConflictException.class).hasMessageContaining("new grade");
    }

    @Test
    void aRefusalGivesItsReasonsAndLeavesTheBookletAlone() {
        Student career = enroll(ELECTRONICS, null);
        UUID id = id();
        List<Recognition> none = List.of();
        assertThatThrownBy(() -> desk.recognize(EVALUATOR, id, null, none)).isInstanceOf(DomainValidationException.class);
        assertThatThrownBy(() -> desk.reject(EVALUATOR, id, " ")).isInstanceOf(DomainValidationException.class);

        desk.reject(EVALUATOR, id, "The programme has changed");
        assertThat(service.mine(USERNAME).getFirst()).satisfies(file -> {
            assertThat(file.status()).isEqualTo(CreditRecognitionStatus.REJECTED);
            assertThat(file.evaluation().note()).isEqualTo("The programme has changed");
            assertThat(file.evaluation().recognized()).isEmpty();
        });
        assertThat(booklet.findByRegister(career.getRegister())).isEmpty();
    }

    @Test
    void withoutTheDutyOrForOneselfTheFileDoesNotExist() {
        enroll(ELECTRONICS, null);
        UUID id = id();
        List<Recognition> same = List.of(match(sheet(), SIGNALS, SIGNALS));
        assertThat(desk.list(EVALUATOR)).singleElement().satisfies(row -> assertThat(row.file().id()).isEqualTo(id));

        when(duties.isEntrusted(EVALUATOR, Duty.CREDIT_RECOGNITIONS, electronics)).thenReturn(false);
        when(duties.isEntrusted(EVALUATOR, Duty.DEGREE_CHANGES, electronics)).thenReturn(true);
        when(duties.isEntrusted(USERNAME, Duty.CREDIT_RECOGNITIONS, electronics)).thenReturn(true);
        when(duties.degreeCoursesOf(USERNAME, Duty.CREDIT_RECOGNITIONS)).thenReturn(List.of(electronics));
        assertThat(desk.list(USERNAME)).isEmpty();
        for (String other : List.of(EVALUATOR, USERNAME)) {
            assertThatThrownBy(() -> desk.sheet(other, id)).isInstanceOf(NoSuchElementException.class);
            assertThatThrownBy(() -> desk.recognize(other, id, null, same)).isInstanceOf(NoSuchElementException.class);
            assertThatThrownBy(() -> desk.reject(other, id, "No")).isInstanceOf(NoSuchElementException.class);
        }
    }

    @Test
    void onceTheCareerIsOverTheFileCanOnlyBeRejected() {
        Student career = enroll(ELECTRONICS, null);
        UUID id = id();
        List<Recognition> same = List.of(match(sheet(), SIGNALS, SIGNALS));
        jdbc.update("update people.students set status = 'TRANSFERRED', transferred_on = current_date where register = ?", career.getRegister().value());
        entityManager.clear();

        assertThat(sheet().mayRecognize()).isFalse();
        assertThatThrownBy(() -> desk.recognize(EVALUATOR, id, null, same)).isInstanceOf(StateConflictException.class);
        assertThat(desk.reject(EVALUATOR, id, "The career is over").file().file().status()).isEqualTo(CreditRecognitionStatus.REJECTED);
    }

    @Test
    void theDatabaseRefusesAnAnswerWithoutWhoGaveIt() {
        enroll(ELECTRONICS, null);
        assertThatThrownBy(() -> jdbc.update("update academic.credit_recognitions set status = 'RECOGNIZED'"))
            .isInstanceOf(DataIntegrityViolationException.class);
    }

    private Student enroll(String degreeCourse, String curriculum) {
        Student career = profiles.enrollInNewCareer(MARTA, degreeCourse, curriculum, "ORD270", null);
        entityManager.flush();
        entityManager.clear();
        return career;
    }

    private UUID id() {
        return service.mine(USERNAME).getFirst().id();
    }

    private CreditSheet sheet() {
        return desk.sheet(EVALUATOR, id());
    }

    private static Recognition match(CreditSheet sheet, String course, String exam) {
        return new Recognition(
            sheet.plan().stream().filter(candidate -> candidate.name().equals(course)).map(found -> new CourseId(found.id())).findFirst().orElseThrow(),
            sheet.exams().stream().filter(candidate -> candidate.name().equals(exam)).map(CreditSheet.Exam::id).collect(Collectors.toSet()));
    }

    /** An appeal of next month for the course in common, with the student's booking. */
    private long bookedAppeal(Register register) {
        long appeal = jdbc.queryForObject("""
            insert into academic.examination_appeals (course_id, date, professor_unique_code)
            select id, current_date + 30, professor_code from academic.courses where id = ? returning examination_appeal_id""",
            Long.class, course(SIGNALS, electronics).id());
        jdbc.update("insert into academic.examination_appeal_registers values (?, ?)", appeal, register.value());
        return appeal;
    }

    private List<DomainEvent> published() {
        ArgumentCaptor<List<DomainEvent>> sent = ArgumentCaptor.captor();
        verify(events, atLeastOnce()).publish(sent.capture());
        return sent.getAllValues().stream().flatMap(List::stream).toList();
    }

    private DegreeCourseId degreeCourse(String name) {
        return new DegreeCourseId(jdbc.queryForObject("select id from academic.degree_courses where name = ?", UUID.class, name));
    }

    private CourseId course(String name, DegreeCourseId degreeCourse) {
        return new CourseId(jdbc.queryForObject("select id from academic.courses where name = ? and degree_course_id = ?", UUID.class, name, degreeCourse.id()));
    }

    private void account(UserId id, String username) {
        AccountSummary account = new AccountSummary(id, username, "Name", "Surname", LocalDate.of(2001, 1, 1), 25, "X", null,
            "Via Roma 1", "Bari", "Italia", "70100", Set.of(RoleType.STUDENT));
        when(accounts.findByUsername(username)).thenReturn(Optional.of(account));
        when(accounts.requireByUsername(username)).thenReturn(account);
        when(accounts.findById(id)).thenReturn(Optional.of(account));
        when(accounts.requireById(id)).thenReturn(account);
    }
}
