package com.alex.unijourneybackend.modules.examination.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;

import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

import com.alex.unijourneybackend.common.domain.exception.DomainValidationException;
import com.alex.unijourneybackend.common.domain.exception.StateConflictException;
import com.alex.unijourneybackend.common.domain.time.AcademicYear;
import com.alex.unijourneybackend.modules.course.domain.enums.CourseType;
import com.alex.unijourneybackend.modules.course.domain.enums.MiurAcronymType;
import com.alex.unijourneybackend.modules.course.domain.model.Course;
import com.alex.unijourneybackend.modules.course.domain.model.CourseModule;
import com.alex.unijourneybackend.modules.degree_course.domain.valueobject.DegreeCourseId;
import com.alex.unijourneybackend.modules.examination.domain.model.Examination;
import com.alex.unijourneybackend.modules.examination.domain.model.IntegratedExamProgress;
import com.alex.unijourneybackend.modules.examination.domain.model.ModuleResult;
import com.alex.unijourneybackend.modules.examination_appeal.domain.model.ExaminationAppeal;
import com.alex.unijourneybackend.modules.professor.domain.valueobject.ProfessorCode;
import com.alex.unijourneybackend.modules.student.domain.valueobject.Register;

/** Integrated courses: modules, appeals per module, module results and the booklet entry. */
class IntegratedExamTest {

    private static final ProfessorCode COORDINATOR = new ProfessorCode("PROF0001");
    private static final ProfessorCode MECHANICS = new ProfessorCode("PROF0002");
    private static final ProfessorCode MATERIALS = new ProfessorCode("PROF0003");
    private static final Register STUDENT = new Register("100004");

    private final CourseModule mechanics = CourseModule.create(1, "tecnologia meccanica", 6, MECHANICS);
    private final CourseModule materials = CourseModule.create(2, "tecnologia dei materiali", 6, MATERIALS);
    private final Course course = integrated(12, List.of(mechanics, materials));

    private static Course integrated(int cfu, List<CourseModule> modules) {
        Course course = new Course(MiurAcronymType.values()[0], "tecnologia meccanica e dei materiali", CourseType.ING_MECCANICA,
            cfu, true, 2, COORDINATOR, DegreeCourseId.newId());
        course.defineModules(modules);
        return course;
    }

    @Nested
    class Modules {

        @Test
        void theModulesCfuMustAddUpToTheCourse() {
            assertThatThrownBy(() -> integrated(9, List.of(mechanics, materials))).isInstanceOf(DomainValidationException.class);
        }

        @Test
        void anIntegratedCourseHasAtLeastTwoModules() {
            assertThatThrownBy(() -> integrated(6, List.of(mechanics))).isInstanceOf(DomainValidationException.class);
        }

        @Test
        void eachProfessorTeachesTheirModuleAndTheCoordinatorTheCourse() {
            assertThat(course.isIntegrated()).isTrue();
            assertThat(course.modulesTaughtBy(MATERIALS)).containsExactly(materials);
            assertThat(course.isTaughtBy(MECHANICS)).isTrue();
            assertThat(course.isTaughtBy(COORDINATOR)).isTrue();
            assertThat(course.isTaughtBy(new ProfessorCode("PROF0009"))).isFalse();
        }
    }

    @Nested
    class Appeals {

        @Test
        void anIntegratedCourseIsExaminedModuleByModuleByTheModulesProfessor() {
            assertThatThrownBy(() -> ExaminationAppeal.of(course, null, LocalDate.of(2027, 1, 20)))
                .isInstanceOf(StateConflictException.class);

            ExaminationAppeal appeal = ExaminationAppeal.ofModule(course, materials.id(), null, LocalDate.of(2027, 1, 20));
            assertThat(appeal.isForModule()).isTrue();
            assertThat(appeal.getModuleId()).isEqualTo(materials.id());
            assertThat(appeal.getProfessorCode()).isEqualTo(MATERIALS);
        }
    }

    @Nested
    class Recording {

        @Test
        void theCourseIsRecordedOnceEveryModuleIsPassedInTheSameAcademicYear() {
            List<ModuleResult> results = new ArrayList<>();
            results.add(ModuleResult.of(course, mechanics.id(), STUDENT, 27, false, LocalDate.of(2027, 2, 10)));
            AcademicYear year = AcademicYear.of(LocalDate.of(2027, 2, 10));

            IntegratedExamProgress progress = IntegratedExamProgress.of(course, results);
            assertThat(progress.isCompleteIn(year)).isFalse();
            assertThat(progress.missingIn(year)).containsExactly(materials);
            assertThat(progress.isModulePassed(mechanics.id(), year)).isTrue();

            results.add(ModuleResult.of(course, materials.id(), STUDENT, 24, false, LocalDate.of(2027, 7, 1)));
            progress = IntegratedExamProgress.of(course, results);
            Examination examination = progress.record(STUDENT, "Giorgia", "Conti", year);

            assertThat(examination.getGrade()).isEqualTo(26);   // (27*6 + 24*6) / 12 = 25.5 -> 26
            assertThat(examination.isWithHonors()).isFalse();
            assertThat(examination.getDate()).isEqualTo(LocalDate.of(2027, 7, 1));
            assertThat(examination.getCourseId()).isEqualTo(course.getId());
            assertThat(results).allMatch(r -> examination.getId().equals(r.getExaminationId()));
        }

        @Test
        void theGradeIsWeightedOnTheModulesCfuAndHonoursNeedEveryModule() {
            CourseModule big = CourseModule.create(1, "modulo A", 9, MECHANICS);
            CourseModule small = CourseModule.create(2, "modulo B", 3, MATERIALS);
            Course uneven = integrated(12, List.of(big, small));
            LocalDate day = LocalDate.of(2027, 1, 15);
            List<ModuleResult> results = List.of(
                ModuleResult.of(uneven, big.id(), STUDENT, 30, true, day),
                ModuleResult.of(uneven, small.id(), STUDENT, 20, false, day.plusDays(10)));

            Examination examination = IntegratedExamProgress.of(uneven, results).record(STUDENT, "A", "B", AcademicYear.of(day));

            assertThat(examination.getGrade()).isEqualTo(28);   // (30*9 + 20*3) / 12 = 27.5 -> 28
            assertThat(examination.isWithHonors()).isFalse();
        }

        @Test
        void aModuleLeftPendingPastTheEndOfItsAcademicYearLapses() {
            ModuleResult june = ModuleResult.of(course, mechanics.id(), STUDENT, 27, false, LocalDate.of(2027, 6, 20));
            ModuleResult september = ModuleResult.of(course, materials.id(), STUDENT, 25, false, LocalDate.of(2027, 9, 15));
            AcademicYear next = AcademicYear.of(LocalDate.of(2027, 9, 15));

            assertThat(june.validUntil()).isEqualTo(LocalDate.of(2027, 8, 31));
            assertThat(june.hasLapsed(LocalDate.of(2027, 9, 1))).isTrue();

            IntegratedExamProgress progress = IntegratedExamProgress.of(course, List.of(june, september));
            assertThat(progress.isCompleteIn(next)).isFalse();
            assertThat(progress.missingIn(next)).containsExactly(mechanics);
            assertThatThrownBy(() -> progress.record(STUDENT, "A", "B", next)).isInstanceOf(StateConflictException.class);
        }

        /** Mechanics counts for two years: in the second one only that is left to lapse, and the course is complete with materials. */
        @Test
        void aModuleThatCountsForTwoYearsWaitsForTheOther() {
            AcademicYear second = new AcademicYear(2027);
            ModuleResult june = ModuleResult.of(course, mechanics.id(), STUDENT, 27, false, LocalDate.of(2027, 6, 20), second);
            ModuleResult september = ModuleResult.of(course, materials.id(), STUDENT, 25, false, LocalDate.of(2027, 9, 15));

            assertThat(june.validUntil()).isEqualTo(LocalDate.of(2028, 8, 31));
            assertThat(june.hasLapsed(LocalDate.of(2027, 9, 1))).isFalse();
            assertThat(june.isValidIn(new AcademicYear(2028))).isFalse();
            assertThat(IntegratedExamProgress.of(course, List.of(june, september)).isCompleteIn(second)).isTrue();
        }

        @Test
        void aRecordedModuleDoesNotCountAgain() {
            LocalDate day = LocalDate.of(2027, 1, 15);
            List<ModuleResult> results = List.of(
                ModuleResult.of(course, mechanics.id(), STUDENT, 30, true, day),
                ModuleResult.of(course, materials.id(), STUDENT, 30, true, day));
            IntegratedExamProgress progress = IntegratedExamProgress.of(course, results);
            Examination examination = progress.record(STUDENT, "A", "B", AcademicYear.of(day));

            assertThat(examination.isWithHonors()).isTrue();
            assertThat(progress.isCompleteIn(AcademicYear.of(day))).isFalse();
            assertThat(Set.copyOf(results).stream().allMatch(r -> r.isRecorded())).isTrue();
        }
    }

    @Nested
    class AcademicYears {

        @Test
        void anAcademicYearRunsFromSeptemberToAugust() {
            assertThat(AcademicYear.of(LocalDate.of(2026, 9, 1))).isEqualTo(new AcademicYear(2026));
            assertThat(AcademicYear.of(LocalDate.of(2027, 8, 31))).isEqualTo(new AcademicYear(2026));
            assertThat(new AcademicYear(2026).lastDay()).isEqualTo(LocalDate.of(2027, 8, 31));
            assertThat(new AcademicYear(2026)).hasToString("2026/2027");
        }
    }
}
