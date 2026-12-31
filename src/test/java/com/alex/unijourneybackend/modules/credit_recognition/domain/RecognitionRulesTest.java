package com.alex.unijourneybackend.modules.credit_recognition.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.LocalDate;
import java.util.List;
import java.util.Set;
import java.util.UUID;

import org.junit.jupiter.api.Test;

import com.alex.unijourneybackend.common.domain.exception.DomainValidationException;
import com.alex.unijourneybackend.modules.course.domain.enums.CourseType;
import com.alex.unijourneybackend.modules.course.domain.valueobject.CourseId;
import com.alex.unijourneybackend.modules.credit_recognition.domain.model.PassedExam;
import com.alex.unijourneybackend.modules.credit_recognition.domain.model.PlanCourse;
import com.alex.unijourneybackend.modules.credit_recognition.domain.model.Recognition;
import com.alex.unijourneybackend.modules.credit_recognition.domain.model.RecognizedCourse;
import com.alex.unijourneybackend.modules.credit_recognition.domain.service.RecognitionRules;
import com.alex.unijourneybackend.modules.student.domain.valueobject.Register;

class RecognitionRulesTest {

    private static final Register CAREER = new Register("100001");
    private static final PlanCourse GEOMETRY = course("geometria ed algebra", 6);
    private static final PlanCourse PHYSICS = course("fisica", 12);
    private static final PassedExam ALGEBRA = exam("Geometria e  algebra", 6, 24, false);
    private static final PassedExam MECHANICS = exam("fisica 1", 6, 30, true);
    private static final PassedExam FIELDS = exam("fisica 2", 7, 27, false);
    private static final List<PlanCourse> PLAN = List.of(GEOMETRY, PHYSICS);
    private static final List<PassedExam> EXAMS = List.of(ALGEBRA, MECHANICS, FIELDS);

    @Test
    void oneExamKeepsItsGradeAndSeveralGiveTheirMeanWeightedByCfu() {
        List<RecognizedCourse> found = RecognitionRules.apply(PLAN, EXAMS, List.of(match(GEOMETRY, ALGEBRA), match(PHYSICS, MECHANICS, FIELDS)));

        assertThat(found.getFirst().grade()).isEqualTo(24);
        assertThat(found.getLast().grade()).as("(30 x 6 + 27 x 7) / 13 = 28.38").isEqualTo(28);
        assertThat(found.getLast().honors()).as("only if every exam has them").isFalse();
        assertThat(found.getLast().date()).isEqualTo(LocalDate.of(2026, 6, 7));
    }

    @Test
    void halfAMarkIsRoundedUp() {
        RecognizedCourse course = new RecognizedCourse(CourseId.newId(), "x", 12, List.of(exam("a", 6, 24, false), exam("b", 6, 25, false)));
        assertThat(course.grade()).isEqualTo(25);
    }

    @Test
    void theHonoursOfEveryExamAreKept() {
        assertThat(new RecognizedCourse(CourseId.newId(), "x", 6, List.of(MECHANICS)).honors()).isTrue();
    }

    @Test
    void whatCannotBeMatched() {
        refused("at least 12 CFU", match(PHYSICS, MECHANICS));
        refused("used for two courses", match(GEOMETRY, MECHANICS), match(PHYSICS, MECHANICS, FIELDS));
        refused("recognised twice", match(GEOMETRY, ALGEBRA), match(GEOMETRY, MECHANICS));
        refused("not in the study plan", match(course("chimica", 6), ALGEBRA));
        refused("cannot be recognised", match(GEOMETRY, exam("somebody else's", 6, 30, false)));
    }

    @Test
    void theSameNameIsProposedWhenTheCfuAreEnough() {
        assertThat(RecognitionRules.propose(PLAN, EXAMS)).containsExactly(match(GEOMETRY, ALGEBRA));
        assertThat(RecognitionRules.propose(List.of(course("geometria e algebra", 9)), EXAMS)).isEmpty();
        assertThat(RecognitionRules.propose(List.of(GEOMETRY, course("Geometria e algebra", 6)), EXAMS)).as("an exam counts once").hasSize(1);
    }

    @Test
    void theVeryCourseIsProposedWhateverItsNameWas() {
        PlanCourse renamed = course("fisica applicata", 6);
        PassedExam taken = new PassedExam(UUID.randomUUID(), renamed.id(), CAREER, "fisica", CourseType.FISICA, 6, 28, false, LocalDate.of(2026, 6, 1));
        assertThat(RecognitionRules.propose(List.of(renamed), List.of(taken))).containsExactly(match(renamed, taken));
    }

    @Test
    void anExamOfTheSameNameIsInCommonEvenWithFewerCfu() {
        assertThat(RecognitionRules.haveInCommon(List.of(PHYSICS, course("geometria e algebra", 12)), EXAMS)).isTrue();
        assertThat(RecognitionRules.haveInCommon(List.of(PHYSICS), EXAMS)).as("only something like it").isFalse();
        assertThat(RecognitionRules.haveInCommon(PLAN, List.of())).isFalse();
    }

    private static void refused(String reason, Recognition... recognitions) {
        List<Recognition> all = List.of(recognitions);
        assertThatThrownBy(() -> RecognitionRules.apply(PLAN, EXAMS, all)).isInstanceOf(DomainValidationException.class).hasMessageContaining(reason);
    }

    private static Recognition match(PlanCourse course, PassedExam... exams) {
        return new Recognition(course.id(), Set.copyOf(List.of(exams).stream().map(PassedExam::id).toList()));
    }

    private static PlanCourse course(String name, int cfu) {
        return new PlanCourse(CourseId.newId(), name, CourseType.FISICA, cfu, 1);
    }

    private static PassedExam exam(String name, int cfu, int grade, boolean honors) {
        return new PassedExam(UUID.randomUUID(), CourseId.newId(), CAREER, name, CourseType.FISICA, cfu, grade, honors, LocalDate.of(2026, 6, cfu));
    }
}
