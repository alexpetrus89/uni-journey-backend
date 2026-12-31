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
        refused("must be the only one", match(GEOMETRY, MECHANICS), match(PHYSICS, MECHANICS, FIELDS));
        refused("recognised twice", match(GEOMETRY, ALGEBRA), match(GEOMETRY, MECHANICS));
        refused("not in the study plan", match(course("chimica", 6), ALGEBRA));
        refused("cannot be recognised", match(GEOMETRY, exam("somebody else's", 6, 30, false)));
    }

    @Test
    void anExamOfManyCfuCountsForSeveralCoursesWhileItHasCfuForThem() {
        PassedExam analysis = exam("analisi matematica", 12, 26, false);
        PlanCourse first = course("analisi matematica 1", 6);
        PlanCourse second = course("analisi matematica 2", 6);
        PlanCourse third = course("complementi di analisi", 6);
        List<PlanCourse> plan = List.of(first, second, third);

        assertThat(RecognitionRules.propose(plan, List.of(analysis))).containsExactly(match(first, analysis), match(second, analysis));
        assertThat(RecognitionRules.apply(plan, List.of(analysis), List.of(match(first, analysis), match(second, analysis))))
            .extracting(RecognizedCourse::grade).containsExactly(26, 26);
        List<Recognition> tooMany = List.of(match(first, analysis), match(second, analysis), match(third, analysis));
        assertThatThrownBy(() -> RecognitionRules.apply(plan, List.of(analysis), tooMany))
            .isInstanceOf(DomainValidationException.class).hasMessageContaining("12 CFU, too few for courses of 18");
    }

    @Test
    void theModulesOfAnIntegratedExamCountOneByOneWithTheirGrades() {
        UUID entry = UUID.randomUUID();
        PassedExam one = module(entry, "analisi matematica", "analisi 1", 1, 25);
        PassedExam two = module(entry, "analisi matematica", "analisi 2", 2, 27);
        List<PassedExam> exams = List.of(two, one);
        PlanCourse first = course("Analisi matematica 1", 6);
        PlanCourse second = course("Analisi matematica II", 6);
        PlanCourse whole = course("analisi matematica", 12);

        List<Recognition> separate = RecognitionRules.propose(List.of(first, second), exams);
        assertThat(separate).containsExactly(match(first, one), match(second, two));
        assertThat(RecognitionRules.apply(List.of(first, second), exams, separate)).extracting(RecognizedCourse::grade).containsExactly(25, 27);
        assertThat(RecognitionRules.propose(List.of(whole), exams)).containsExactly(match(whole, one, two));
        assertThat(RecognitionRules.apply(List.of(whole), exams, List.of(match(whole, one, two)))).singleElement().satisfies(course -> {
            assertThat(course.grade()).isEqualTo(26);
            assertThat(course.origins()).as("named once when it is all there").containsExactly("analisi matematica");
        });
        assertThat(new RecognizedCourse(first.id(), first.name(), 6, List.of(one)).origins()).containsExactly("analisi matematica (analisi 1)");
        assertThat(RecognitionRules.propose(List.of(course("analisi matematica 3", 6)), exams)).isEmpty();
        assertThat(RecognitionRules.haveInCommon(List.of(second), exams)).as("one module is enough").isTrue();
    }

    @Test
    void aCourseWithTheNameOfAModuleIsTheSame() {
        PassedExam marketing = module(UUID.randomUUID(), "marketing e customer analytics", "marketing", 1, 28);
        PlanCourse course = course("Marketing", 6);
        assertThat(RecognitionRules.propose(List.of(course), List.of(marketing))).containsExactly(match(course, marketing));
    }

    @Test
    void theSameNameIsProposedWhenTheCfuAreEnough() {
        assertThat(RecognitionRules.propose(PLAN, EXAMS)).containsExactly(match(GEOMETRY, ALGEBRA), match(PHYSICS, MECHANICS, FIELDS));
        assertThat(RecognitionRules.propose(List.of(course("geometria e algebra", 9)), EXAMS)).isEmpty();
        assertThat(RecognitionRules.propose(List.of(GEOMETRY, course("Geometria e algebra", 6)), EXAMS)).as("an exam counts once").hasSize(1);
    }

    @Test
    void theVeryCourseIsProposedWhateverItsNameWas() {
        PlanCourse renamed = course("fisica applicata", 6);
        PassedExam taken = new PassedExam(UUID.randomUUID(), UUID.randomUUID(), renamed.id(), CAREER, "fisica", null, CourseType.FISICA, 6, 28, false, LocalDate.of(2026, 6, 1));
        assertThat(RecognitionRules.propose(List.of(renamed), List.of(taken))).containsExactly(match(renamed, taken));
    }

    @Test
    void anExamOfTheSameNameIsInCommonEvenWithFewerCfu() {
        assertThat(RecognitionRules.haveInCommon(List.of(PHYSICS, course("geometria e algebra", 12)), EXAMS)).isTrue();
        assertThat(RecognitionRules.haveInCommon(List.of(PHYSICS), EXAMS)).as("its parts").isTrue();
        assertThat(RecognitionRules.haveInCommon(List.of(course("fisica 3", 6), course("fisica tecnica", 6)), EXAMS)).as("only something like it").isFalse();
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
        UUID id = UUID.randomUUID();
        return new PassedExam(id, id, CourseId.newId(), CAREER, name, null, CourseType.FISICA, cfu, grade, honors, LocalDate.of(2026, 6, cfu));
    }

    private static PassedExam module(UUID entry, String name, String module, int position, int grade) {
        return new PassedExam(UUID.randomUUID(), entry, CourseId.newId(), CAREER, name, new PassedExam.Module(module, position, 2),
            CourseType.MATEMATICA, 6, grade, false, LocalDate.of(2026, 6, position));
    }
}
