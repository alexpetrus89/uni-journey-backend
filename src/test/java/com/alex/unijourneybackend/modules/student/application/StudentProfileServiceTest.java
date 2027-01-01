package com.alex.unijourneybackend.modules.student.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import com.alex.unijourneybackend.common.domain.exception.ConflictOfInterestException;
import com.alex.unijourneybackend.common.domain.exception.LastProfileException;
import com.alex.unijourneybackend.common.domain.exception.ProfileExistsException;
import com.alex.unijourneybackend.common.domain.exception.StateConflictException;
import com.alex.unijourneybackend.common.domain.pagination.PageResult;
import com.alex.unijourneybackend.modules.course.application.port.out.CourseRepositoryPort;
import com.alex.unijourneybackend.modules.course.domain.model.Course;
import com.alex.unijourneybackend.modules.course.domain.valueobject.CourseId;
import com.alex.unijourneybackend.modules.curriculum.application.api.CurriculumCatalog;
import com.alex.unijourneybackend.modules.curriculum.domain.model.Curriculum.ElectiveSlot;
import com.alex.unijourneybackend.modules.curriculum.domain.model.Curriculum.PlannedCourse;
import com.alex.unijourneybackend.modules.curriculum.domain.model.Curriculum;
import com.alex.unijourneybackend.modules.degree_course.application.port.out.DegreeCourseRepositoryPort;
import com.alex.unijourneybackend.modules.degree_course.domain.enums.DegreeType;
import com.alex.unijourneybackend.modules.degree_course.domain.model.DegreeCourse;
import com.alex.unijourneybackend.modules.degree_course.domain.valueobject.DegreeCourseId;
import com.alex.unijourneybackend.modules.professor.application.port.out.ProfessorRepositoryPort;
import com.alex.unijourneybackend.modules.professor.domain.model.Professor;
import com.alex.unijourneybackend.modules.professor.domain.valueobject.ProfessorCode;
import com.alex.unijourneybackend.modules.student.application.factory.StudentFactory;
import com.alex.unijourneybackend.modules.student.application.port.out.DegreeDeclarationRepositoryPort;
import com.alex.unijourneybackend.modules.student.application.readmodel.CareerViewAssembler;
import com.alex.unijourneybackend.modules.student.application.port.out.EnrollmentPort;
import com.alex.unijourneybackend.modules.student.application.port.out.StudentRepositoryPort;
import com.alex.unijourneybackend.modules.student.application.service.DegreeDeclarations;
import com.alex.unijourneybackend.modules.student.application.service.StudentProfileService;
import com.alex.unijourneybackend.modules.student.domain.model.StudyPlan;
import com.alex.unijourneybackend.modules.student.domain.model.Student;
import com.alex.unijourneybackend.modules.student.domain.service.RegisterGenerator;
import com.alex.unijourneybackend.modules.student.domain.valueobject.Graduation;
import com.alex.unijourneybackend.modules.student.domain.valueobject.Register;
import com.alex.unijourneybackend.modules.user.application.api.AccountManagement;
import com.alex.unijourneybackend.modules.user.domain.model.User;
import com.alex.unijourneybackend.modules.user.domain.valueobject.RoleType;
import com.alex.unijourneybackend.modules.user.domain.valueobject.UserId;

/** Adding and removing the student profile of an existing account. */
class StudentProfileServiceTest {

    private static final UserId ACCOUNT = UserId.newId();
    private static final String DEGREE = "INGEGNERIA INFORMATICA";
    private static final DegreeCourseId DEGREE_ID = DegreeCourseId.newId();
    private static final CourseId TAUGHT = new CourseId(UUID.randomUUID());
    private static final CourseId OTHER = new CourseId(UUID.randomUUID());
    private static final ProfessorCode OWN_CODE = new ProfessorCode("PROF0001");

    private final StudentRepositoryPort students = mock(StudentRepositoryPort.class);
    private final DegreeCourseRepositoryPort degreeCourses = mock(DegreeCourseRepositoryPort.class);
    private final CourseRepositoryPort courses = mock(CourseRepositoryPort.class);
    private final CurriculumCatalog curricula = mock(CurriculumCatalog.class);
    private final ProfessorRepositoryPort professors = mock(ProfessorRepositoryPort.class);
    private final RegisterGenerator registers = mock(RegisterGenerator.class);
    private final AccountManagement accounts = mock(AccountManagement.class);
    private final EnrollmentPort enrollments = mock(EnrollmentPort.class);
    private final DegreeDeclarations declarations = mock(DegreeDeclarations.class);
    private final User account = mock(User.class);

    private final StudentProfileService service = new StudentProfileService(
        students, degreeCourses, courses, curricula, professors, new StudentFactory(java.time.Clock.systemDefaultZone()), registers, accounts,
        new CareerViewAssembler(degreeCourses, courses, register -> Set.of(), mock(DegreeDeclarationRepositoryPort.class)), enrollments, declarations, java.time.Clock.systemDefaultZone());

    @BeforeEach
    void setUp() {
        when(degreeCourses.findByName(DEGREE)).thenReturn(Optional.of(
            DegreeCourse.restore(DEGREE_ID, DEGREE, DegreeType.values()[0], 2)));
        when(courses.findCourseIdsByDegreeCourseId(DEGREE_ID)).thenReturn(Set.of(TAUGHT, OTHER));
        when(students.findById(ACCOUNT)).thenReturn(Optional.empty());
        when(students.create(any())).thenAnswer(inv -> inv.getArgument(0));
        when(registers.generate()).thenReturn(new Register("100123"));
        when(accounts.grantRole(ACCOUNT, RoleType.STUDENT)).thenReturn(account);
        when(professors.findById(ACCOUNT)).thenReturn(Optional.empty());
    }

    @Test
    void addsTheProfileWithTheInitialPlanAndGrantsTheRole() {
        User result = service.addProfile(ACCOUNT, DEGREE, null, "ORD270", null);

        assertThat(result).isSameAs(account);
        ArgumentCaptor<Student> created = ArgumentCaptor.forClass(Student.class);
        verifyNoInteractions(enrollments);
        verify(students).create(created.capture());
        assertThat(created.getValue().getId()).isEqualTo(ACCOUNT);
        assertThat(created.getValue().getRegister()).isEqualTo(new Register("100123"));
        assertThat(created.getValue().getStudyPlan().getCourseIds()).containsExactlyInAnyOrder(TAUGHT, OTHER);
    }

    @Test
    void withACurriculumThePlanIsACopyOfIt() {
        Curriculum chosen = new Curriculum(DEGREE_ID, "Automazione", null, List.of(new PlannedCourse(OTHER, 2)),
            List.of(new ElectiveSlot(3, 1, 6, Set.of(TAUGHT))));
        when(curricula.choose(DEGREE_ID, "Automazione")).thenReturn(Optional.of(chosen));

        StudyPlan plan = service.enroll(ACCOUNT, DEGREE, "Automazione", "ORD270", null).getStudyPlan();

        assertThat(plan.getCurriculum()).contains("Automazione");
        assertThat(plan.getCourseIds()).containsExactly(OTHER);
        assertThat(plan.placementOf(OTHER)).contains(2);
        assertThat(plan.getSlots()).singleElement().satisfies(slot -> {
            assertThat(slot.isEmpty()).isTrue();
            assertThat(slot.options()).containsExactly(TAUGHT);
        });
    }

    @Test
    void anAccountThatIsAlreadyAStudentGetsProfileExists() {
        when(students.findById(ACCOUNT)).thenReturn(Optional.of(student()));

        assertThatThrownBy(() -> service.addProfile(ACCOUNT, DEGREE, null, "ORD270", null)).isInstanceOf(ProfileExistsException.class);
        verify(accounts, never()).grantRole(any(), any());
    }

    @Test
    void aProfessorCannotEnrollInADegreeCourseWithCoursesTheyTeach() {
        when(professors.findById(ACCOUNT)).thenReturn(Optional.of(new Professor(ACCOUNT, OWN_CODE)));
        Course taught = mock(Course.class);
        when(taught.getId()).thenReturn(TAUGHT);
        when(taught.getName()).thenReturn("Fisica");
        when(taught.isTaughtBy(OWN_CODE)).thenReturn(true);
        when(courses.findByProfessorCode(OWN_CODE)).thenReturn(new PageResult<>(List.of(taught), 1));

        assertThatThrownBy(() -> service.addProfile(ACCOUNT, DEGREE, null, "ORD270", null))
            .isInstanceOf(ConflictOfInterestException.class)
            .hasMessageContaining("Fisica");
        verify(students, never()).create(any());
    }

    @Test
    void aRemovedProfileIsRevivedWithItsRegisterAndANewPlan() {
        Student removed = student();
        when(students.restoreRemoved(ACCOUNT)).thenReturn(true);
        when(students.findById(ACCOUNT)).thenReturn(Optional.empty()).thenReturn(Optional.of(removed));

        service.addProfile(ACCOUNT, DEGREE, null, "ORD509", null);

        verify(students, never()).create(any());
        verify(students).save(removed);
        assertThat(removed.getRegister()).isEqualTo(new Register("100001"));
        assertThat(removed.getStudyPlan().getOrdering()).isEqualTo("ORD509", null);
        assertThat(removed.getStudyPlan().getCourseIds()).containsExactlyInAnyOrder(TAUGHT, OTHER);
    }

    @Test
    void theLastProfileCannotBeRemoved() {
        Student student = student();
        when(students.findById(ACCOUNT)).thenReturn(Optional.of(student));
        when(accounts.revokeRole(ACCOUNT, RoleType.STUDENT)).thenThrow(new LastProfileException("STUDENT"));

        assertThatThrownBy(() -> service.removeProfile(ACCOUNT)).isInstanceOf(LastProfileException.class);
        verify(students, never()).delete(any());
    }

    @Test
    void removingTheProfileRevokesTheRoleAndSoftDeletesTheProfile() {
        Student student = student();
        when(students.findById(ACCOUNT)).thenReturn(Optional.of(student));
        when(accounts.revokeRole(ACCOUNT, RoleType.STUDENT)).thenReturn(account);

        assertThat(service.removeProfile(ACCOUNT)).isSameAs(account);
        verify(students).delete(student);
    }

    @Test
    void aBachelorGraduateStartsAMasterWithANewRegisterAndPlan() {
        Student bachelor = student();
        bachelor.graduate(new Graduation(java.time.LocalDate.now(), 108, false), Set.of(OTHER));
        DegreeCourseId bachelorId = bachelor.getDegreeCourseId();
        when(degreeCourses.findById(bachelorId)).thenReturn(Optional.of(DegreeCourse.restore(bachelorId, "INGEGNERIA INFORMATICA", DegreeType.BACHELOR, 3)));
        when(degreeCourses.findByName("INGEGNERIA INFORMATICA MAGISTRALE")).thenReturn(Optional.of(
            DegreeCourse.restore(DEGREE_ID, "INGEGNERIA INFORMATICA MAGISTRALE", DegreeType.MASTER, 2)));
        when(students.findCareers(ACCOUNT)).thenReturn(List.of(bachelor));

        Student master = service.enrollInNewCareer(ACCOUNT, "INGEGNERIA INFORMATICA MAGISTRALE", null, "ORD270", null);
        verify(enrollments).enrolledAgain(master);

        verify(students).create(master);
        assertThat(master.getId()).isEqualTo(ACCOUNT);
        assertThat(master.getCareerId()).isNotEqualTo(bachelor.getCareerId());
        assertThat(master.getRegister()).isEqualTo(new Register("100123"));
        assertThat(master.isActive()).isTrue();
        assertThat(master.getStudyPlan().getCourseIds()).containsExactlyInAnyOrder(TAUGHT, OTHER);
    }

    @Test
    void aStudentStillEnrolledCannotStartAMaster() {
        Student bachelor = student();
        DegreeCourseId bachelorId = bachelor.getDegreeCourseId();
        when(degreeCourses.findById(bachelorId)).thenReturn(Optional.of(DegreeCourse.restore(bachelorId, "INGEGNERIA INFORMATICA", DegreeType.BACHELOR, 3)));
        when(degreeCourses.findByName("INGEGNERIA INFORMATICA MAGISTRALE")).thenReturn(Optional.of(
            DegreeCourse.restore(DEGREE_ID, "INGEGNERIA INFORMATICA MAGISTRALE", DegreeType.MASTER, 2)));
        when(students.findCareers(ACCOUNT)).thenReturn(List.of(bachelor));

        assertThatThrownBy(() -> service.enrollInNewCareer(ACCOUNT, "INGEGNERIA INFORMATICA MAGISTRALE", null, "ORD270", null))
            .isInstanceOf(StateConflictException.class);
        verify(students, never()).create(any());
    }

    private static Student student() {
        return new Student(ACCOUNT, new Register("100001"), DegreeCourseId.newId(), new StudyPlan("ORD270", Set.of(OTHER)));
    }
}
