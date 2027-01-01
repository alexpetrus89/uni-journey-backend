package com.alex.unijourneybackend.modules.student.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import org.junit.jupiter.api.Test;

import com.alex.unijourneybackend.common.domain.exception.StateConflictException;
import com.alex.unijourneybackend.modules.course.domain.valueobject.CourseId;
import com.alex.unijourneybackend.modules.curriculum.domain.model.Curriculum.ElectiveSlot;
import com.alex.unijourneybackend.modules.curriculum.domain.model.Curriculum.PlannedCourse;
import com.alex.unijourneybackend.modules.curriculum.domain.model.Curriculum;
import com.alex.unijourneybackend.modules.degree_course.domain.enums.DegreeType;
import com.alex.unijourneybackend.modules.degree_course.domain.valueobject.DegreeCourseId;
import com.alex.unijourneybackend.modules.student.domain.enums.CareerStatus;
import com.alex.unijourneybackend.modules.student.domain.model.StudyPlan;
import com.alex.unijourneybackend.modules.student.domain.model.Student;
import com.alex.unijourneybackend.modules.student.domain.service.CareerEnrollmentPolicy;
import com.alex.unijourneybackend.modules.student.domain.valueobject.CareerId;
import com.alex.unijourneybackend.modules.student.domain.valueobject.Graduation;
import com.alex.unijourneybackend.modules.student.domain.valueobject.Register;
import com.alex.unijourneybackend.modules.user.domain.valueobject.UserId;

/** A career closes with the degree; a master starts only after a completed bachelor. */
class StudentCareerTest {

    private static final UserId ACCOUNT = UserId.newId();
    private static final LocalDate ENROLLED = LocalDate.of(2023, 9, 15);
    private static final CourseId ANALISI = new CourseId(UUID.randomUUID());
    private static final CourseId TESI = new CourseId(UUID.randomUUID());
    private static final DegreeCourseId BACHELOR = DegreeCourseId.newId();
    private static final DegreeCourseId MASTER = DegreeCourseId.newId();

    @Test
    void aNewCareerIsActive() {
        Student career = career(BACHELOR);

        assertThat(career.getStatus()).isEqualTo(CareerStatus.ACTIVE);
        assertThat(career.isActive()).isTrue();
        assertThat(career.getGraduation()).isEmpty();
        assertThat(career.getEnrolledOn()).isEqualTo(ENROLLED);
    }

    @Test
    void theDegreeNeedsEveryCourseOfThePlan() {
        Student career = career(BACHELOR);

        assertThat(career.canGraduate(Set.of(ANALISI))).isFalse();
        assertThatThrownBy(() -> career.graduate(graduation(105, false), Set.of(ANALISI)))
            .isInstanceOf(StateConflictException.class);
        assertThat(career.isActive()).isTrue();
    }

    @Test
    void theDegreeNeedsEveryElectiveChosen() {
        Curriculum curriculum = new Curriculum(BACHELOR, "Automazione", null,
            List.of(new PlannedCourse(ANALISI, null)), List.of(new ElectiveSlot(3, 1, 6, Set.of())));
        Student career = new Student(ACCOUNT, new Register("100001"), BACHELOR, StudyPlan.of("ORD270", curriculum), ENROLLED);

        assertThat(career.canGraduate(Set.of(ANALISI))).isFalse();
        career.chooseElective(career.getStudyPlan().getSlots().get(0).id(), TESI, 6, "tesi", null, "user");
        assertThat(career.canGraduate(Set.of(ANALISI))).isFalse();
        assertThat(career.canGraduate(Set.of(ANALISI, TESI))).isTrue();
        assertThat(career.getDomainEvents()).as("filling an empty slot replaces nothing").isEmpty();
    }

    @Test
    void aPlanWithACurriculumChangesOnlyThroughItsSlots() {
        Curriculum curriculum = new Curriculum(BACHELOR, "Automazione", null, List.of(new PlannedCourse(ANALISI, null)), List.of());
        Student career = new Student(ACCOUNT, new Register("100001"), BACHELOR, StudyPlan.of("ORD270", curriculum), ENROLLED);

        assertThatThrownBy(() -> career.swapCourseInStudyPlan(ANALISI, TESI, 1, "a", "b", "user"))
            .isInstanceOf(StateConflictException.class);
    }

    @Test
    void theDegreeClosesTheCareer() {
        Student career = career(BACHELOR);

        assertThat(career.canGraduate(Set.of(ANALISI, TESI))).isTrue();
        career.graduate(graduation(110, true), Set.of(ANALISI, TESI));

        assertThat(career.getStatus()).isEqualTo(CareerStatus.GRADUATED);
        assertThat(career.getGraduation()).contains(graduation(110, true));
        assertThat(career.canGraduate(Set.of(ANALISI, TESI))).isFalse();
        assertThatThrownBy(career::assertActive).isInstanceOf(StateConflictException.class);
        assertThatThrownBy(() -> career.graduate(graduation(100, false), Set.of(ANALISI, TESI)))
            .isInstanceOf(StateConflictException.class);
    }

    @Test
    void aClosedCareerCannotChangeItsPlan() {
        Student career = graduated(BACHELOR);

        assertThatThrownBy(() -> career.swapCourseInStudyPlan(ANALISI, new CourseId(UUID.randomUUID()), 1, "a", "b", "user"))
            .isInstanceOf(StateConflictException.class);
    }

    @Test
    void theFinalGradeIsOutOf110AndHonoursOnlyWith110() {
        assertThatThrownBy(() -> graduation(65, false)).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> graduation(111, false)).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> graduation(109, true)).isInstanceOf(IllegalArgumentException.class);
        assertThat(graduation(66, false).finalGrade()).isEqualTo(66);
    }

    @Test
    void aNewCareerNeedsNothingActiveAndIsOfTheSecondLevel() {
        Student activeBachelor = career(BACHELOR);
        Student completedBachelor = graduated(BACHELOR);

        assertThat(CareerEnrollmentPolicy.canEnroll(Map.of(activeBachelor, DegreeType.BACHELOR))).isFalse();
        assertThat(CareerEnrollmentPolicy.canEnroll(Map.of(completedBachelor, DegreeType.BACHELOR))).isTrue();
        assertThat(CareerEnrollmentPolicy.canEnroll(Map.of(graduated(MASTER), DegreeType.MASTER))).isTrue();

        assertThatThrownBy(() -> CareerEnrollmentPolicy.check(Map.of(activeBachelor, DegreeType.BACHELOR), MASTER, DegreeType.MASTER))
            .isInstanceOf(StateConflictException.class).hasMessageContaining("already enrolled");
        assertThatThrownBy(() -> CareerEnrollmentPolicy.check(Map.of(completedBachelor, DegreeType.BACHELOR), DegreeCourseId.newId(), DegreeType.BACHELOR))
            .isInstanceOf(StateConflictException.class).hasMessageContaining("master");
        CareerEnrollmentPolicy.check(Map.of(completedBachelor, DegreeType.BACHELOR), MASTER, DegreeType.MASTER);
    }

    @Test
    void whatOpensAMasterIsABachelorOrAFiveYearDegree() {
        assertThat(CareerEnrollmentPolicy.opensMaster(Set.of(DegreeType.BACHELOR))).isTrue();
        assertThat(CareerEnrollmentPolicy.opensMaster(Set.of(DegreeType.SINGLE_CYCLE))).isTrue();
        assertThat(CareerEnrollmentPolicy.opensMaster(Set.of(DegreeType.MASTER))).isFalse();
        // a five-year degree course is entered with a school diploma, after any career
        CareerEnrollmentPolicy.check(Map.of(graduated(MASTER), DegreeType.MASTER), DegreeCourseId.newId(), DegreeType.SINGLE_CYCLE);
    }

    @Test
    void theSameMasterCannotBeTakenTwice() {
        Map<Student, DegreeType> careers = Map.of(graduated(BACHELOR), DegreeType.BACHELOR, graduated(MASTER), DegreeType.MASTER);

        assertThatThrownBy(() -> CareerEnrollmentPolicy.check(careers, MASTER, DegreeType.MASTER))
            .isInstanceOf(StateConflictException.class).hasMessageContaining("already been enrolled");
    }

    @Test
    void aCareerLeftForAnotherDegreeCourseIsClosedWithoutADegree() {
        Student left = transferred(MASTER);

        assertThat(left.isActive()).isFalse();
        assertThat(left.getGraduation()).isEmpty();
        assertThat(left.canGraduate(Set.of(ANALISI, TESI))).isFalse();
        assertThatThrownBy(left::assertActive).isInstanceOf(StateConflictException.class).hasMessageContaining("another degree course");
        assertThatThrownBy(() -> restored(MASTER, 1, CareerStatus.TRANSFERRED, null)).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> restored(MASTER, 1, CareerStatus.ACTIVE, ENROLLED)).isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void aBachelorLeftDoesNotOpenAMasterAndAMasterLeftCanBeTakenAgain() {
        assertThat(CareerEnrollmentPolicy.degreesHeld(Map.of(transferred(BACHELOR), DegreeType.BACHELOR))).isEmpty();
        CareerEnrollmentPolicy.check(
            Map.of(graduated(BACHELOR), DegreeType.BACHELOR, transferred(MASTER), DegreeType.MASTER), MASTER, DegreeType.MASTER);
    }

    @Test
    void whoStartsFromALaterYearCountsTheYearsBeforeToo() {
        assertThat(career(BACHELOR).getYearsCountedFrom()).isEqualTo(ENROLLED);
        assertThat(restored(BACHELOR, 3, CareerStatus.ACTIVE, null).getYearsCountedFrom()).isEqualTo(ENROLLED.minusYears(2));
        assertThatThrownBy(() -> restored(BACHELOR, 0, CareerStatus.ACTIVE, null)).isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void whoMovesLeavesAClosedCareerAndStartsAnOpenOne() {
        Student left = career(BACHELOR);
        left.transferOut(ENROLLED.plusMonths(4));
        assertThat(left.getStatus()).isEqualTo(CareerStatus.TRANSFERRED);
        assertThat(left.getTransferredOn()).contains(ENROLLED.plusMonths(4));
        assertThatThrownBy(() -> left.transferOut(ENROLLED.plusMonths(5))).isInstanceOf(StateConflictException.class);

        Student started = Student.transferredIn(ACCOUNT, new Register("100009"), MASTER, new StudyPlan("ORD270", Set.of(ANALISI)), ENROLLED.plusMonths(4), 2);
        assertThat(started.isActive()).isTrue();
        assertThat(started.getYearsCountedFrom()).isEqualTo(ENROLLED.plusMonths(4).minusYears(1));
    }

    private static Student transferred(DegreeCourseId degreeCourse) {
        return restored(degreeCourse, 1, CareerStatus.TRANSFERRED, ENROLLED.plusMonths(4));
    }

    private static Student restored(DegreeCourseId degreeCourse, int entryYear, CareerStatus status, LocalDate transferredOn) {
        return Student.restore(CareerId.newId(), ACCOUNT, new Register("100002"), degreeCourse, new StudyPlan("ORD270", Set.of(ANALISI, TESI)),
            ENROLLED, entryYear, status, null, transferredOn);
    }

    private static Student career(DegreeCourseId degreeCourse) {
        return new Student(ACCOUNT, new Register("100001"), degreeCourse, new StudyPlan("ORD270", Set.of(ANALISI, TESI)), ENROLLED);
    }

    private static Student graduated(DegreeCourseId degreeCourse) {
        Student career = career(degreeCourse);
        career.graduate(graduation(100, false), Set.of(ANALISI, TESI));
        return career;
    }

    private static Graduation graduation(int grade, boolean honors) {
        return new Graduation(LocalDate.of(2026, 7, 20), grade, honors);
    }
}
