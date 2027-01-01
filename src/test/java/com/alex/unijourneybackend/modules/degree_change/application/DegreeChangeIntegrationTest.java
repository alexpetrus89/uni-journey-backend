package com.alex.unijourneybackend.modules.degree_change.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assertions.tuple;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.atLeastOnce;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.Duration;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.NoSuchElementException;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.boot.jdbc.test.autoconfigure.AutoConfigureTestDatabase;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.postgresql.PostgreSQLContainer;

import org.mockito.ArgumentCaptor;
import jakarta.persistence.EntityManager;
import com.alex.unijourneybackend.modules.credit_recognition.application.service.ExamRecognitionService;
import com.alex.unijourneybackend.modules.degree_change.application.service.DegreeChangeMove;
import com.alex.unijourneybackend.modules.degree_change.infrastructure.scheduling.DegreeChangeExpiryScheduler;
import com.alex.unijourneybackend.modules.examination.application.port.out.ExaminationRepositoryPort;
import com.alex.unijourneybackend.modules.examination_appeal.application.service.AppealBookingService;
import com.alex.unijourneybackend.modules.examination_appeal.infrastructure.persistence.ExaminationAppealPersistenceAdapter;
import com.alex.unijourneybackend.modules.examination_appeal.infrastructure.persistence.ExaminationAppealPersistenceMapper;
import com.alex.unijourneybackend.modules.examination_outcome.application.service.PendingGradesService;
import com.alex.unijourneybackend.modules.examination_outcome.infrastructure.persistence.ExaminationOutcomePersistenceAdapter;
import com.alex.unijourneybackend.modules.examination_outcome.infrastructure.persistence.ExaminationOutcomePersistenceMapper;
import com.alex.unijourneybackend.modules.professor.application.port.out.ProfessorRepositoryPort;
import com.alex.unijourneybackend.modules.regulation.RegulationFixtures;
import com.alex.unijourneybackend.modules.regulation.application.api.RegulationDirectory;
import com.alex.unijourneybackend.modules.student.application.factory.StudentFactory;
import com.alex.unijourneybackend.modules.student.application.port.out.EnrollmentPort;
import com.alex.unijourneybackend.modules.student.application.port.out.StudentRepositoryPort;
import com.alex.unijourneybackend.modules.student.application.readmodel.CareerViewAssembler;
import com.alex.unijourneybackend.modules.student.application.service.StudentProfileService;
import com.alex.unijourneybackend.modules.student.domain.enums.CareerStatus;
import com.alex.unijourneybackend.modules.student.domain.model.Student;
import com.alex.unijourneybackend.modules.student.infrastructure.generator.RegisterGeneratorImpl;
import com.alex.unijourneybackend.modules.user.application.api.AccountManagement;
import com.alex.unijourneybackend.common.events.application.port.out.DomainEventPublisher;
import com.alex.unijourneybackend.common.events.domain.model.DomainEvent;
import com.alex.unijourneybackend.modules.course.domain.valueobject.CourseId;
import com.alex.unijourneybackend.modules.course.infrastructure.persistence.CoursePersistenceAdapter;
import com.alex.unijourneybackend.modules.course.infrastructure.persistence.CoursePersistenceMapper;
import com.alex.unijourneybackend.modules.examination.infrastructure.persistence.ExaminationPersistenceAdapter;
import com.alex.unijourneybackend.modules.examination.infrastructure.persistence.ExaminationPersistenceMapper;
import com.alex.unijourneybackend.modules.examination.infrastructure.persistence.ModuleResultPersistenceAdapter;
import com.alex.unijourneybackend.modules.degree_change.application.readmodel.EvaluationSheet;
import com.alex.unijourneybackend.modules.degree_change.application.service.DegreeChangeDesk;
import com.alex.unijourneybackend.modules.degree_change.domain.event.DegreeChangeEvaluatedEvent;
import com.alex.unijourneybackend.modules.degree_change.domain.event.DegreeChangeSubmittedEvent;
import com.alex.unijourneybackend.modules.credit_recognition.domain.model.Recognition;
import com.alex.unijourneybackend.common.domain.exception.DomainValidationException;
import com.alex.unijourneybackend.common.domain.exception.StateConflictException;
import com.alex.unijourneybackend.modules.curriculum.application.service.CurriculumCatalogService;
import com.alex.unijourneybackend.modules.curriculum.infrastructure.persistence.JdbcCurriculumRepository;
import com.alex.unijourneybackend.modules.degree_change.application.port.out.DegreeChangeRepositoryPort;
import com.alex.unijourneybackend.modules.degree_change.application.readmodel.DegreeChangeView;
import com.alex.unijourneybackend.modules.degree_change.application.readmodel.DestinationView;
import com.alex.unijourneybackend.modules.degree_change.application.service.DegreeChangeService;
import com.alex.unijourneybackend.modules.degree_change.application.service.DegreeChangeViews;
import com.alex.unijourneybackend.modules.degree_change.domain.enums.DegreeChangeStatus;
import com.alex.unijourneybackend.modules.degree_change.domain.model.DegreeChangeRequest;
import com.alex.unijourneybackend.modules.degree_change.domain.model.DegreeChangeRequest.Form;
import com.alex.unijourneybackend.modules.degree_change.infrastructure.persistence.JdbcDegreeChangeRepository;
import com.alex.unijourneybackend.modules.degree_change.infrastructure.scheduling.DegreeChangeRetentionScheduler;
import com.alex.unijourneybackend.modules.degree_course.domain.valueobject.DegreeCourseId;
import com.alex.unijourneybackend.modules.degree_course.infrastructure.persistence.DegreeCoursePersistenceAdapter;
import com.alex.unijourneybackend.modules.degree_course.infrastructure.persistence.DegreeCoursePersistenceMapper;
import com.alex.unijourneybackend.modules.professor_duty.application.api.ProfessorDuties;
import com.alex.unijourneybackend.modules.professor_duty.domain.model.Duty;
import com.alex.unijourneybackend.modules.student.application.service.DegreeDeclarations;
import com.alex.unijourneybackend.modules.student.domain.valueobject.Register;
import com.alex.unijourneybackend.modules.student.infrastructure.persistence.StudentPersistenceAdapter;
import com.alex.unijourneybackend.modules.student.infrastructure.persistence.StudentTypeMapper;
import com.alex.unijourneybackend.modules.student.infrastructure.persistence.StudyPlanPersistenceMapper;
import com.alex.unijourneybackend.modules.user.application.api.AccountDirectory;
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
@Import({ DegreeChangeService.class, DegreeChangeDesk.class, DegreeChangeMove.class, StudentProfileService.class, StudentFactory.class,
    RegisterGeneratorImpl.class, AppealBookingService.class, ExaminationAppealPersistenceAdapter.class, ExaminationAppealPersistenceMapper.class,
    PendingGradesService.class, ExaminationOutcomePersistenceAdapter.class, ExaminationOutcomePersistenceMapper.class, DegreeChangeViews.class, ExamRecognitionService.class, CoursePersistenceAdapter.class, CoursePersistenceMapper.class,
    ExaminationPersistenceAdapter.class, ExaminationPersistenceMapper.class, ModuleResultPersistenceAdapter.class, JdbcDegreeChangeRepository.class, StudentPersistenceAdapter.class, StudentTypeMapper.class,
    StudyPlanPersistenceMapper.class, DegreeCoursePersistenceAdapter.class, DegreeCoursePersistenceMapper.class,
    CurriculumCatalogService.class, JdbcCurriculumRepository.class })
class DegreeChangeIntegrationTest {

    /** Luca Moretti (V1012), INGEGNERIA INFORMATICA E DELL'AUTOMAZIONE. */
    private static final UserId LUCA = new UserId(UUID.fromString("77777777-0000-4000-8000-000000000003"));
    private static final String USERNAME = "luca@unijourney.test";
    private static final String STRANGER = "stranger@unijourney.test";
    private static final UserId PROFESSOR = new UserId(UUID.fromString("66666666-0000-4000-8000-000000000001"));
    private static final String EVALUATOR = "professor@unijourney.test";
    private static final byte[] PDF = "%PDF-1.7 transcript".getBytes(StandardCharsets.US_ASCII);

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

    @Autowired private DegreeChangeService service;
    @Autowired private DegreeChangeRepositoryPort repository;
    @Autowired private JdbcTemplate jdbc;
    @Autowired private EntityManager entityManager;
    @MockitoBean private DegreeDeclarations declarations;
    @MockitoBean private AccountDirectory accounts;
    @MockitoBean private ProfessorDuties duties;
    @MockitoBean private DomainEventPublisher events;
    @MockitoBean private ProfessorRepositoryPort professors;
    @MockitoBean private AccountManagement profiles;
    @MockitoBean private CareerViewAssembler careerViews;
    @MockitoBean private EnrollmentPort enrollments;
    @MockitoBean private RegulationDirectory regulations;
    @Autowired private DegreeChangeDesk desk;
    @Autowired private DegreeChangeMove move;
    @Autowired private StudentRepositoryPort students;
    @Autowired private ExaminationRepositoryPort booklet;

    private DegreeCourseId gestionale;
    private DegreeCourseId master;

    @BeforeEach
    void people() {
        account(LUCA, USERNAME);
        account(PROFESSOR, EVALUATOR);
        account(new UserId(UUID.fromString("77777777-0000-4000-8000-000000000004")), STRANGER);
        when(regulations.inForceOn(any())).thenReturn(RegulationFixtures.initial());
        gestionale = degreeCourse("INGEGNERIA GESTIONALE");
        master = degreeCourse("INGEGNERIA GESTIONALE MAGISTRALE");
        when(duties.professorsOf(any(), any())).thenReturn(List.of());
        when(duties.professorsOf(Duty.DEGREE_CHANGES, gestionale)).thenReturn(List.of(PROFESSOR));
        when(duties.professorsOf(Duty.DEGREE_CHANGES, master)).thenReturn(List.of(PROFESSOR));
        when(duties.professorsOf(Duty.DEGREE_CHANGES, degreeCourse("INGEGNERIA INFORMATICA E DELL'AUTOMAZIONE"))).thenReturn(List.of(PROFESSOR));
        when(duties.degreeCoursesOf(EVALUATOR, Duty.DEGREE_CHANGES)).thenReturn(List.of(gestionale));
        when(duties.isEntrusted(EVALUATOR, Duty.DEGREE_CHANGES, gestionale)).thenReturn(true);
    }

    /** The same request, with the same exams, under two regulations: the thresholds come from the one in force. */
    @Test
    void theRegulationInForceSaysHowManyCfuSuggestEachYear() {
        UUID id = submitted();
        assertThat(desk.sheet(EVALUATOR, id).entryThresholds()).isEqualTo(Map.of(2, 18, 3, 42));

        when(regulations.inForceOn(any())).thenReturn(RegulationFixtures.another(2000));
        assertThat(desk.sheet(EVALUATOR, id).entryThresholds()).isEqualTo(Map.of(2, 30, 3, 75));
    }

    @Test
    void onlyDegreeCoursesOfTheSameLevelWhereSomebodyElseEvaluates() {
        assertThat(service.destinations(USERNAME)).extracting(DestinationView::name).containsExactly("INGEGNERIA GESTIONALE");
        assertThatThrownBy(() -> service.draft(USERNAME, form(master, null))).isInstanceOf(StateConflictException.class);

        when(duties.professorsOf(Duty.DEGREE_CHANGES, gestionale)).thenReturn(List.of(LUCA));
        assertThat(service.destinations(USERNAME)).as("nobody evaluates their own request").isEmpty();
    }

    @Test
    void aDegreeAlreadyHeldIsNotAmongTheDestinations() {
        pastCareer("GRADUATED");
        assertThat(service.destinations(USERNAME)).isEmpty();
        assertThatThrownBy(() -> service.draft(USERNAME, form(gestionale, "Industriale"))).isInstanceOf(StateConflictException.class);
    }

    @Test
    void aStudentMayAskToGoBackToADegreeCourseTheyLeft() {
        pastCareer("TRANSFERRED");
        assertThat(service.destinations(USERNAME)).extracting(DestinationView::name).containsExactly("INGEGNERIA GESTIONALE");
    }

    /** A request written before the check existed. */
    @Test
    void aRequestForADegreeAlreadyHeldCanOnlyBeRejectedAndAnAcceptedOneIsNotConfirmed() {
        UUID id = submitted();
        pastCareer("GRADUATED");
        assertThat(desk.sheet(EVALUATOR, id)).satisfies(sheet -> {
            assertThat(sheet.mayAccept()).isFalse();
            assertThat(sheet.mayReject()).isTrue();
        });
        List<Recognition> none = List.of();
        assertThatThrownBy(() -> desk.accept(EVALUATOR, id, 1, null, none)).isInstanceOf(StateConflictException.class);

        jdbc.update("delete from people.students where register = '900001'");
        entityManager.clear();
        desk.accept(EVALUATOR, id, 1, null, none);
        decideOnTheLastGrade();
        pastCareer("GRADUATED");
        assertThatThrownBy(() -> move.confirm(USERNAME, id)).isInstanceOf(StateConflictException.class).hasMessageContaining("already holds");
    }

    /** V1026: somebody evaluates everywhere, and Nadia Greco has exams to bring along and no grade waiting. */
    @Test
    void theSeedHasAStudentWhoCanChangeAndAProfessorForEveryDegreeCourse() {
        assertThat(jdbc.queryForList("""
            select name from academic.degree_courses d where not exists
                (select 1 from people.professor_duties p where p.degree_course_id = d.id and p.duty = 'DEGREE_CHANGES')
            """, String.class)).isEmpty();
        UserId nadia = new UserId(UUID.fromString("77777777-0000-4000-8000-000000000017"));
        Student career = students.findById(nadia).orElseThrow();
        assertThat(career.isActive()).isTrue();
        assertThat(career.getStudyPlan().getCurriculum()).contains("Sistemi e Applicazioni Informatiche");
        assertThat(booklet.findByRegister(career.getRegister())).hasSize(6)
            .allSatisfy(exam -> assertThat(career.hasCourseInStudyPlan(exam.getCourseId())).isTrue());
        assertThat(jdbc.queryForObject("select count(*) from academic.examination_outcomes where register = '100017' and accepted is not true",
            Integer.class)).isZero();
    }

    @Test
    void theCurriculumIsChosenWhereThereAreCurricula() {
        assertThatThrownBy(() -> service.draft(USERNAME, form(gestionale, null))).isInstanceOf(DomainValidationException.class);
        assertThatThrownBy(() -> service.draft(USERNAME, form(gestionale, "Alchimia"))).isInstanceOf(NoSuchElementException.class);
    }

    @Test
    void fromTheDraftToTheWithdrawal() {
        assertThat(service.mine(USERNAME).mayAsk()).isTrue();
        UUID id = draft();
        assertThat(service.mine(USERNAME).mayAsk()).as("one open request at a time").isFalse();

        service.edit(USERNAME, id, new Form(gestionale, "Industriale", "I changed my mind", "See the attachment"));
        DegreeChangeView.File file = service.attach(USERNAME, id, "transcript.pdf", PDF).attachments().getFirst();
        assertThat(service.download(USERNAME, id, file.id())).satisfies(found -> {
            assertThat(found.content()).isEqualTo(PDF);
            assertThat(found.mediaType()).isEqualTo("application/pdf");
        });
        service.submit(USERNAME, id);
        assertThatThrownBy(() -> service.delete(USERNAME, id)).isInstanceOf(StateConflictException.class);
        service.withdraw(USERNAME, id);

        assertThat(service.mine(USERNAME)).satisfies(mine -> {
            assertThat(mine.mayAsk()).isTrue();
            assertThat(mine.requests()).singleElement().satisfies(view -> {
                assertThat(view.status()).isEqualTo(DegreeChangeStatus.WITHDRAWN);
                assertThat(view.register()).isEqualTo("100003");
                assertThat(view.from()).isEqualTo("INGEGNERIA INFORMATICA E DELL'AUTOMAZIONE");
                assertThat(view.destination()).isEqualTo("INGEGNERIA GESTIONALE");
                assertThat(view.motivation()).isEqualTo("I changed my mind");
                assertThat(view.closedAt()).isNotNull();
                assertThat(view.attachments()).hasSize(1);
            });
        });
        assertThat(service.ofAccount(LUCA)).singleElement()
            .satisfies(entry -> assertThat(entry.attachments()).containsExactly("transcript.pdf"));
    }

    @Test
    void somebodyElsesRequestDoesNotExist() {
        UUID id = draft();
        UUID file = service.attach(USERNAME, id, "transcript.pdf", PDF).attachments().getFirst().id();
        Form form = form(gestionale, "Industriale");

        assertThat(service.mine(STRANGER).requests()).isEmpty();
        assertThatThrownBy(() -> service.download(STRANGER, id, file)).isInstanceOf(NoSuchElementException.class);
        assertThatThrownBy(() -> service.edit(STRANGER, id, form)).isInstanceOf(NoSuchElementException.class);
        assertThatThrownBy(() -> service.attach(STRANGER, id, "a.pdf", PDF)).isInstanceOf(NoSuchElementException.class);
        assertThatThrownBy(() -> service.detach(STRANGER, id, file)).isInstanceOf(NoSuchElementException.class);
        assertThatThrownBy(() -> service.submit(STRANGER, id)).isInstanceOf(NoSuchElementException.class);
        assertThatThrownBy(() -> service.withdraw(STRANGER, id)).isInstanceOf(NoSuchElementException.class);
        assertThatThrownBy(() -> service.delete(STRANGER, id)).isInstanceOf(NoSuchElementException.class);
    }

    @Test
    void aDestinationWithoutAProfessorAnyMoreIsNotSubmitted() {
        UUID id = draft();
        when(duties.professorsOf(Duty.DEGREE_CHANGES, gestionale)).thenReturn(List.of());
        assertThatThrownBy(() -> service.submit(USERNAME, id)).isInstanceOf(StateConflictException.class);
    }

    @Test
    void aDraftIsDeletedWithItsFiles() {
        UUID id = draft();
        UUID file = service.attach(USERNAME, id, "a.pdf", PDF).attachments().getFirst().id();
        service.attach(USERNAME, id, "b.pdf", PDF);
        assertThat(service.detach(USERNAME, id, file).attachments()).extracting(DegreeChangeView.File::fileName).containsExactly("b.pdf");

        service.delete(USERNAME, id);
        assertThat(count("degree_change_requests")).isZero();
        assertThat(count("degree_change_attachments")).isZero();
    }

    /** What two requests at the same moment meet. */
    @Test
    void theDatabaseKeepsOneOpenRequestForEachAccount() {
        draft();
        DegreeChangeRequest second = DegreeChangeRequest.draft(LUCA, new Register("100003"), master, form(gestionale, null), Clock.systemUTC().instant());
        assertThatThrownBy(() -> repository.create(second)).isInstanceOf(StateConflictException.class);
    }

    @Test
    void theDatabaseRefusesASubmittedRequestWithoutADate() {
        draft();
        assertThatThrownBy(() -> jdbc.update("update academic.degree_change_requests set status = 'SUBMITTED'"))
            .isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    void afterAYearTheFilesOfAClosedRequestAreGone() {
        UUID id = draft();
        service.attach(USERNAME, id, "transcript.pdf", PDF);
        service.submit(USERNAME, id);
        service.withdraw(USERNAME, id);
        UUID forgotten = draft();
        DegreeChangeRetentionScheduler scheduler = new DegreeChangeRetentionScheduler(repository, Duration.ofDays(365), Clock.systemUTC());

        scheduler.purge();
        assertThat(count("degree_change_attachments")).isEqualTo(1);
        assertThat(count("degree_change_requests")).isEqualTo(2);

        jdbc.update("update academic.degree_change_requests set closed_at = now() - interval '366 days' where id = ?", id);
        jdbc.update("update academic.degree_change_requests set updated_at = now() - interval '366 days' where id = ?", forgotten);
        scheduler.purge();
        assertThat(count("degree_change_attachments")).isZero();
        assertThat(service.mine(USERNAME).requests()).extracting(DegreeChangeView::id).containsExactly(id);
    }

    @Test
    void theProfessorFindsTheExamsToRecogniseAndTheOnesProposed() {
        UUID id = submitted();
        EvaluationSheet sheet = desk.sheet(EVALUATOR, id);

        assertThat(sheet.exams()).extracting(EvaluationSheet.Exam::name).as("an integrated exam is there with its modules").doesNotHaveDuplicates()
            .contains("chimica", "fisica generale (modulo A)", "fisica generale (modulo B)").doesNotContain("fisica generale");
        assertThat(sheet.exams()).allSatisfy(exam -> assertThat(exam.cfu()).isPositive());
        assertThat(sheet.plan()).as("without the internship and the final exam").hasSize(19);
        assertThat(sheet.plan().stream().filter(course -> !course.proposed().isEmpty()).map(EvaluationSheet.Course::name))
            .containsExactlyInAnyOrder("analisi matematica", "chimica", "economia ed organizzazione aziendale", "fisica generale",
                "geometria ed algebra", "informatica per l'ingegneria");
        assertThat(sheet.lastYear()).isEqualTo(3);
        assertThat(sheet.entryThresholds()).containsEntry(3, 42);
        assertThat(sheet.mayAccept()).isTrue();
    }

    @Test
    void anAcceptanceReachesTheStudentWithTheRecognisedExams() {
        UUID id = submitted();
        EvaluationSheet sheet = desk.sheet(EVALUATOR, id);
        Recognition statistics = recognition(sheet, "probabilità e statistica", "calcolo numerico");
        Recognition mechanics = recognition(sheet, "tecnologia meccanica e dei materiali", "analisi matematica", "elettrotecnica");
        assertThatThrownBy(() -> desk.accept(EVALUATOR, id, 4, null, List.of(statistics))).isInstanceOf(DomainValidationException.class);

        desk.accept(EVALUATOR, id, 2, "Welcome", List.of(statistics, mechanics));

        assertThat(service.mine(USERNAME)).satisfies(mine -> {
            assertThat(mine.mayAsk()).as("still open").isFalse();
            DegreeChangeView view = mine.requests().getFirst();
            assertThat(view.status()).isEqualTo(DegreeChangeStatus.ACCEPTED);
            assertThat(view.evaluation().entryYear()).isEqualTo(2);
            assertThat(view.evaluation().note()).isEqualTo("Welcome");
            // 12 CFU with 26 and 9 with 23: 24.71
            assertThat(view.evaluation().recognized()).containsExactly(
                new DegreeChangeView.Recognized("probabilità e statistica", 6, 25, false, List.of("calcolo numerico")),
                new DegreeChangeView.Recognized("tecnologia meccanica e dei materiali", 12, 25, false, view.evaluation().recognized().getLast().exams()));
            assertThat(view.evaluation().recognized().getLast().exams()).containsExactlyInAnyOrder("analisi matematica", "elettrotecnica");
        });
        assertThat(published()).anySatisfy(event -> assertThat(event).isInstanceOfSatisfying(DegreeChangeEvaluatedEvent.class, evaluated -> {
            assertThat(evaluated.username()).isEqualTo(USERNAME);
            assertThat(evaluated.accepted()).isTrue();
        }));
        assertThat(service.ofAccount(LUCA).getFirst().answer()).isEqualTo("Welcome");
        List<Recognition> none = List.of();
        assertThatThrownBy(() -> desk.accept(EVALUATOR, id, 1, null, none)).as("one answer").isInstanceOf(StateConflictException.class);
        service.withdraw(USERNAME, id);
        assertThat(service.mine(USERNAME).mayAsk()).isTrue();
    }

    @Test
    void aRefusalClosesTheRequestAndAnotherCanBeWritten() {
        UUID id = submitted();
        assertThat(published()).singleElement().isInstanceOfSatisfying(DegreeChangeSubmittedEvent.class,
            event -> assertThat(event.destination()).isEqualTo("INGEGNERIA GESTIONALE"));
        desk.reject(EVALUATOR, id, "The places are over");

        assertThat(service.mine(USERNAME)).satisfies(mine -> {
            assertThat(mine.mayAsk()).isTrue();
            assertThat(mine.requests().getFirst().evaluation().note()).isEqualTo("The places are over");
        });
        assertThat(desk.sheet(EVALUATOR, id)).satisfies(sheet -> {
            assertThat(sheet.mayReject()).isFalse();
            assertThat(sheet.exams()).isEmpty();
        });
    }

    @Test
    void withoutTheDutyOrBeforeItIsSubmittedARequestDoesNotExist() {
        UUID id = draft();
        UUID file = service.attach(USERNAME, id, "transcript.pdf", PDF).attachments().getFirst().id();
        assertThat(desk.list(EVALUATOR)).isEmpty();
        assertThatThrownBy(() -> desk.sheet(EVALUATOR, id)).as("a draft").isInstanceOf(NoSuchElementException.class);

        service.submit(USERNAME, id);
        assertThat(desk.list(EVALUATOR)).singleElement().satisfies(row -> assertThat(row.request().id()).isEqualTo(id));
        assertThat(desk.download(EVALUATOR, id, file).content()).isEqualTo(PDF);

        List<Recognition> none = List.of();
        for (String other : List.of(STRANGER, USERNAME)) {
            // the student's own request, even when the duty is theirs
            when(duties.isEntrusted(USERNAME, Duty.DEGREE_CHANGES, gestionale)).thenReturn(true);
            when(duties.degreeCoursesOf(USERNAME, Duty.DEGREE_CHANGES)).thenReturn(List.of(gestionale));
            assertThat(desk.list(other)).isEmpty();
            assertThatThrownBy(() -> desk.sheet(other, id)).isInstanceOf(NoSuchElementException.class);
            assertThatThrownBy(() -> desk.download(other, id, file)).isInstanceOf(NoSuchElementException.class);
            assertThatThrownBy(() -> desk.accept(other, id, 1, null, none)).isInstanceOf(NoSuchElementException.class);
            assertThatThrownBy(() -> desk.reject(other, id, "No")).isInstanceOf(NoSuchElementException.class);
        }
        service.withdraw(USERNAME, id);
        assertThat(desk.list(EVALUATOR)).as("withdrawn").isEmpty();
    }

    @Test
    void aRequestForACurriculumOrACareerThatIsGoneCanOnlyBeRejected() {
        UUID id = submitted();
        List<Recognition> none = List.of();
        jdbc.update("update academic.degree_change_requests set curriculum = 'Alchimia' where id = ?", id);
        assertThat(desk.sheet(EVALUATOR, id)).satisfies(sheet -> {
            assertThat(sheet.mayAccept()).isFalse();
            assertThat(sheet.mayReject()).isTrue();
        });
        assertThatThrownBy(() -> desk.accept(EVALUATOR, id, 1, null, none)).isInstanceOf(StateConflictException.class);

        jdbc.update("update academic.degree_change_requests set curriculum = 'Industriale', register = '999999' where id = ?", id);
        assertThat(desk.sheet(EVALUATOR, id).mayAccept()).isFalse();
        assertThatThrownBy(() -> desk.accept(EVALUATOR, id, 1, null, none)).isInstanceOf(StateConflictException.class);
    }

    @Test
    void whoConfirmsStartsTheNewCareerWithTheRecognisedExams() {
        Student before = students.findById(LUCA).orElseThrow();
        UUID id = accepted();
        decideOnTheLastGrade();
        long appeal = bookedAppeal();

        assertThat(move.confirm(USERNAME, id).status()).isEqualTo(DegreeChangeStatus.CONFIRMED);
        entityManager.clear();

        Student now = students.findById(LUCA).orElseThrow();
        assertThat(now.isActive()).isTrue();
        assertThat(now.getDegreeCourseId()).isEqualTo(gestionale);
        assertThat(now.getEntryYear()).isEqualTo(2);
        assertThat(now.getRegister()).isNotEqualTo(before.getRegister());
        assertThat(now.getStudyPlan().getCurriculum()).contains("Industriale");
        assertThat(now.getStudyPlan().getOrdering()).isEqualTo(before.getStudyPlan().getOrdering());
        assertThat(booklet.findByRegister(now.getRegister())).singleElement().satisfies(exam -> {
            assertThat(exam.getCourseNameSnapshot()).isEqualTo("tecnologia meccanica e dei materiali");
            assertThat(exam.getGrade()).isEqualTo(25);
            assertThat(exam.getRecognizedFrom().orElseThrow().split(", ")).containsExactlyInAnyOrder("analisi matematica", "elettrotecnica");
        });

        assertThat(students.findCareers(LUCA)).filteredOn(career -> career.getRegister().equals(before.getRegister())).singleElement()
            .satisfies(left -> assertThat(left.getStatus()).isEqualTo(CareerStatus.TRANSFERRED));
        assertThat(booklet.findByRegister(before.getRegister())).as("the old booklet stays as it was").hasSizeGreaterThanOrEqualTo(10);
        assertThat(jdbc.queryForObject("select count(*) from academic.examination_appeal_registers where examination_appeal_id = ?", Integer.class, appeal))
            .as("the booking").isZero();
        assertThat(service.mine(USERNAME)).satisfies(mine -> {
            assertThat(mine.mayAsk()).isTrue();
            assertThat(mine.requests().getFirst().evaluation().recognized()).as("still told").hasSize(1);
        });
        assertThatThrownBy(() -> move.confirm(USERNAME, id)).as("once").isInstanceOf(StateConflictException.class);
        verifyNoInteractions(enrollments);
    }

    /** Mathematics and physics are one exam of two modules in the career left, two courses of 6 CFU each in the new one. */
    @Test
    void theModulesOfAnIntegratedExamBecomeTheSeparateCoursesOfTheNewPlan() {
        UserId nadia = new UserId(UUID.fromString("77777777-0000-4000-8000-000000000017"));
        String username = "nadia.greco@unijourney.test";
        account(nadia, username);
        DegreeCourseId aerospace = degreeCourse("INGEGNERIA AEROSPAZIALE");
        when(duties.professorsOf(Duty.DEGREE_CHANGES, aerospace)).thenReturn(List.of(PROFESSOR));
        when(duties.isEntrusted(EVALUATOR, Duty.DEGREE_CHANGES, aerospace)).thenReturn(true);
        UUID id = service.draft(username, form(aerospace, null)).id();
        service.submit(username, id);

        EvaluationSheet sheet = desk.sheet(EVALUATOR, id);
        assertThat(sheet.exams()).extracting(EvaluationSheet.Exam::name).contains("analisi matematica (analisi 1)", "fisica generale (modulo B)")
            .doesNotContain("analisi matematica", "fisica generale");
        List<Recognition> proposed = sheet.plan().stream().filter(course -> !course.proposed().isEmpty())
            .map(course -> new Recognition(new CourseId(course.id()), course.proposed())).toList();
        desk.accept(EVALUATOR, id, 2, null, proposed);
        entityManager.flush();
        assertThat(jdbc.queryForObject("""
            select count(*) from academic.degree_change_recognitions r join academic.module_results m on m.id = r.module_result_id
            where r.request_id = ? and m.examination_id = r.examination_id""", Integer.class, id)).isEqualTo(4);

        move.confirm(username, id);
        entityManager.flush();
        entityManager.clear();

        assertThat(booklet.findByRegister(students.findById(nadia).orElseThrow().getRegister()))
            .extracting(exam -> exam.getCourseNameSnapshot(), exam -> exam.getGrade(), exam -> exam.getRecognizedFrom().orElseThrow())
            .containsExactlyInAnyOrder(
                tuple("analisi matematica 1", 25, "analisi matematica (analisi 1)"),
                tuple("analisi matematica 2", 27, "analisi matematica (analisi 2)"),
                tuple("fisica generale 1", 26, "fisica generale (modulo A)"),
                tuple("fisica generale 2", 28, "fisica generale (modulo B)"));
    }

    /** V37 to V39 kept the whole exam only. */
    @Test
    void aDecisionMadeBeforeTheModulesCountedOneByOneStillNamesTheWholeExam() {
        UUID id = accepted();
        entityManager.flush();
        assertThat(jdbc.update("""
            delete from academic.degree_change_recognitions a using academic.degree_change_recognitions b
            where a.examination_id = b.examination_id and a.module_result_id > b.module_result_id""")).isEqualTo(1);
        jdbc.update("update academic.degree_change_recognitions set module_result_id = null");

        assertThat(service.mine(USERNAME).requests().getFirst().evaluation().recognized()).singleElement().satisfies(found -> {
            assertThat(found.grade()).isEqualTo(25);
            assertThat(found.exams()).containsExactlyInAnyOrder("analisi matematica", "elettrotecnica");
        });
    }

    @Test
    void nobodyMovesWithAGradeStillToAcceptNorForSomebodyElse() {
        UUID id = accepted();
        assertThatThrownBy(() -> move.confirm(STRANGER, id)).isInstanceOf(NoSuchElementException.class);
        // the seed leaves Luca a grade to accept or refuse
        assertThatThrownBy(() -> move.confirm(USERNAME, id)).isInstanceOf(StateConflictException.class).hasMessageContaining("grade to accept");
    }

    @Test
    void aPlanChangedSinceTheEvaluationStopsTheMove() {
        UUID id = accepted();
        decideOnTheLastGrade();
        jdbc.update("update academic.degree_change_requests set curriculum = 'Alchimia' where id = ?", id);
        assertThatThrownBy(() -> move.confirm(USERNAME, id)).isInstanceOf(StateConflictException.class).hasMessageContaining("study plan");
    }

    @Test
    void aRecognisedCourseNoLongerInThePlanStopsTheMove() {
        UUID id = accepted();
        decideOnTheLastGrade();
        jdbc.update("delete from academic.curriculum_courses where course_id = (select course_id from academic.degree_change_recognitions limit 1)");
        assertThatThrownBy(() -> move.confirm(USERNAME, id)).isInstanceOf(StateConflictException.class).hasMessageContaining("study plan");
    }

    @Test
    void anAcceptedRequestExpiresWhenNobodyConfirmsIt() {
        UUID id = accepted();
        DegreeChangeExpiryScheduler scheduler = new DegreeChangeExpiryScheduler(repository, Clock.systemUTC());
        scheduler.expire();
        assertThat(service.mine(USERNAME).requests().getFirst().evaluation().confirmBy()).isNotNull();

        jdbc.update("update academic.degree_change_requests set evaluated_at = now() - interval '30 days' where id = ?", id);
        assertThatThrownBy(() -> move.confirm(USERNAME, id)).as("before the job runs").isInstanceOf(StateConflictException.class);
        scheduler.expire();
        assertThat(service.mine(USERNAME)).satisfies(mine -> {
            assertThat(mine.requests().getFirst().status()).isEqualTo(DegreeChangeStatus.EXPIRED);
            assertThat(mine.requests().getFirst().closedAt()).isNotNull();
            assertThat(mine.mayAsk()).isTrue();
        });
    }

    @Test
    void theDatabaseRefusesAnAcceptanceWithoutAnEvaluation() {
        submitted();
        assertThatThrownBy(() -> jdbc.update("update academic.degree_change_requests set status = 'ACCEPTED'"))
            .isInstanceOf(DataIntegrityViolationException.class);
    }

    /** A closed career of Luca's in INGEGNERIA GESTIONALE. */
    private void pastCareer(String status) {
        entityManager.flush();
        UUID plan = UUID.randomUUID();
        jdbc.update("insert into study.study_plans (study_plan_id, version, ordering) values (?, 0, 'ORD270')", plan);
        boolean graduated = "GRADUATED".equals(status);
        jdbc.update("""
            insert into people.students (id, account_id, register, degree_course_id, study_plan_id, status, is_current, enrolled_on,
                                         graduated_on, final_grade, final_honors, transferred_on)
            values (?, ?, '900001', ?, ?, ?, false, '2020-10-01', ?::date, ?, false, ?::date)
            """, UUID.randomUUID(), LUCA.id(), gestionale.id(), plan, status,
            graduated ? "2023-10-15" : null, graduated ? 100 : null, graduated ? null : "2021-10-15");
        entityManager.clear();
    }

    private UUID accepted() {
        UUID id = submitted();
        desk.accept(EVALUATOR, id, 2, null, List.of(
            recognition(desk.sheet(EVALUATOR, id), "tecnologia meccanica e dei materiali", "analisi matematica", "elettrotecnica")));
        return id;
    }

    private void decideOnTheLastGrade() {
        jdbc.update("update academic.examination_outcomes set accepted = true where register = '100003'");
    }

    /** An appeal of next month with the student's booking. */
    private long bookedAppeal() {
        long appeal = jdbc.queryForObject("""
            insert into academic.examination_appeals (course_id, date, professor_unique_code)
            select id, current_date + 30, (select professor_code from people.professors limit 1) from academic.courses where name = 'calcolo numerico' limit 1
            returning examination_appeal_id""", Long.class);
        jdbc.update("insert into academic.examination_appeal_registers values (?, '100003')", appeal);
        return appeal;
    }

    private UUID submitted() {
        UUID id = draft();
        service.submit(USERNAME, id);
        return id;
    }

    private static Recognition recognition(EvaluationSheet sheet, String course, String... exams) {
        return new Recognition(
            sheet.plan().stream().filter(candidate -> candidate.name().equals(course)).map(found -> new CourseId(found.id())).findFirst().orElseThrow(),
            sheet.exams().stream().filter(exam -> List.of(exams).contains(exam.name().replaceAll(" \\(.*", ""))).map(EvaluationSheet.Exam::id).collect(Collectors.toSet()));
    }

    private List<DomainEvent> published() {
        ArgumentCaptor<List<DomainEvent>> sent = ArgumentCaptor.captor();
        verify(events, atLeastOnce()).publish(sent.capture());
        return sent.getAllValues().stream().flatMap(List::stream).toList();
    }

    private UUID draft() {
        return service.draft(USERNAME, form(gestionale, "Industriale")).id();
    }

    private static Form form(DegreeCourseId destination, String curriculum) {
        return new Form(destination, curriculum, "Because", null);
    }

    private int count(String table) {
        return jdbc.queryForObject("select count(*) from academic." + table, Integer.class);
    }

    private DegreeCourseId degreeCourse(String name) {
        return new DegreeCourseId(jdbc.queryForObject("select id from academic.degree_courses where name = ?", UUID.class, name));
    }

    private void account(UserId id, String username) {
        AccountSummary account = new AccountSummary(id, username, "Name", "Surname", LocalDate.of(2004, 1, 1), 22, "X", null,
            "Via Roma 1", "Bari", "Italia", "70100", Set.of(RoleType.STUDENT));
        when(accounts.findByUsername(username)).thenReturn(Optional.of(account));
        when(accounts.requireByUsername(username)).thenReturn(account);
        when(accounts.findById(id)).thenReturn(Optional.of(account));
    }
}
