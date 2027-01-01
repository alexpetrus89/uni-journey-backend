package com.alex.unijourneybackend.modules.curriculum;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

import org.junit.jupiter.api.Test;

import com.alex.unijourneybackend.modules.course.domain.enums.CourseActivity;
import com.alex.unijourneybackend.modules.course.domain.enums.CourseType;
import com.alex.unijourneybackend.modules.course.domain.enums.MiurAcronymType;
import com.alex.unijourneybackend.modules.course.domain.model.Course;
import com.alex.unijourneybackend.modules.course.domain.valueobject.CourseId;
import com.alex.unijourneybackend.modules.curriculum.domain.model.Composition;
import com.alex.unijourneybackend.modules.curriculum.domain.model.Curriculum.ElectiveSlot;
import com.alex.unijourneybackend.modules.curriculum.domain.model.Curriculum.PlannedCourse;
import com.alex.unijourneybackend.modules.curriculum.domain.model.RuleCheck;
import com.alex.unijourneybackend.modules.curriculum.domain.model.RuleCheck.Rule;
import com.alex.unijourneybackend.modules.curriculum.domain.service.CurriculumRules;
import com.alex.unijourneybackend.modules.degree_course.domain.enums.DegreeType;
import com.alex.unijourneybackend.modules.degree_course.domain.model.DegreeCourse;
import com.alex.unijourneybackend.modules.regulation.RegulationFixtures;
import com.alex.unijourneybackend.modules.regulation.domain.model.Regulation;

/** A master of 120 CFU: 60 in the first year, 60 in the second with internship, thesis and two free choices. */
class CurriculumRulesTest {

    private final DegreeCourse degree = new DegreeCourse("MASTER", DegreeType.MASTER, 2);
    private final Map<CourseId, Course> catalogue = new HashMap<>();
    private final Map<CourseId, Set<CourseId>> prerequisites = new HashMap<>();
    private Regulation regulation = RegulationFixtures.initial();
    private final List<PlannedCourse> courses = new ArrayList<>();
    private final List<ElectiveSlot> slots = new ArrayList<>(List.of(free(2, 6), free(2, 6)));

    private final CourseId first = take("a", 12, 1, 1);
    private final CourseId second = take("b", 12, 1, 2);
    private final CourseId internship;
    private final CourseId thesis;

    CurriculumRulesTest() {
        take("c", 12, 1, 1);
        take("d", 12, 1, 2);
        take("e", 12, 1, 2);
        take("f", 12, 2, 1);
        internship = take("tirocinio", 12, 2, 2);
        thesis = take("tesi", 24, 2, 2);
        catalogue.get(internship).changeActivity(CourseActivity.INTERNSHIP);
        catalogue.get(thesis).changeActivity(CourseActivity.FINAL_EXAM);
    }

    @Test
    void aCompleteCurriculumRespectsEveryRule() {
        assertThat(check()).allMatch(RuleCheck::satisfied);
        assertThat(check()).extracting(RuleCheck::rule).containsExactly(Rule.TOTAL_CFU, Rule.YEAR_CFU, Rule.YEAR_CFU, Rule.INTERNSHIP,
            Rule.FINAL_EXAM, Rule.FREE_CHOICE_CFU, Rule.PREREQUISITES, Rule.EXAMS);
    }

    @Test
    void anEmptyOneBreaksThemWithoutAnError() {
        courses.clear();
        slots.clear();

        assertThat(broken()).containsExactly(Rule.TOTAL_CFU, Rule.YEAR_CFU, Rule.YEAR_CFU, Rule.INTERNSHIP, Rule.FINAL_EXAM, Rule.FREE_CHOICE_CFU);
    }

    @Test
    void internshipAndThesisAreExactlyOne() {
        drop(internship);
        assertThat(broken()).contains(Rule.INTERNSHIP).doesNotContain(Rule.FINAL_EXAM);
        drop(thesis);
        assertThat(broken()).contains(Rule.INTERNSHIP, Rule.FINAL_EXAM);
        for (int i = 0; i < 2; i++) catalogue.get(take("stage" + i, 6, 2, 2)).changeActivity(CourseActivity.INTERNSHIP);
        assertThat(one(Rule.INTERNSHIP)).satisfies(check -> {
            assertThat(check.satisfied()).isFalse();
            assertThat(check.value()).isEqualTo(2);
        });
    }

    @Test
    void aYearMayBeALittleHeavierButNotMuch() {
        drop(first);
        take("lighter", 6, 1, 1);
        slots.add(free(2, 6));
        assertThat(broken()).as("54 and 66").isEmpty();

        drop(second);
        take("lighter still", 9, 1, 1);
        slots.add(free(2, 3));
        assertThat(broken()).as("51 and 69, 120 in all").containsExactly(Rule.YEAR_CFU, Rule.YEAR_CFU);
    }

    @Test
    void aCourseDoesNotEndBeforeItsPrerequisite() {
        prerequisites.put(first, Set.of(second));
        assertThat(one(Rule.PREREQUISITES).courses()).containsExactly("a");

        prerequisites.clear();
        prerequisites.put(second, Set.of(first));
        assertThat(one(Rule.PREREQUISITES).satisfied()).isTrue();

        prerequisites.put(first, Set.of(CourseId.newId()));   // not in the curriculum: not asked for
        assertThat(one(Rule.PREREQUISITES).satisfied()).isTrue();
    }

    @Test
    void aGroupHoldsCoursesOfItsYearSemesterAndCfu() {
        CourseId good = offer("good", 6, 2, 1);
        CourseId heavy = offer("heavy", 9, 2, 1);
        CourseId early = offer("early", 6, 1, 1);
        CourseId late = offer("late", 6, 2, 2);
        slots.add(new ElectiveSlot(2, 1, 6, Set.of(good, heavy, early, late, first)));

        assertThat(one(Rule.GROUP_COURSES).courses()).containsExactly("a", "early", "heavy", "late");
        assertThat(one(Rule.GROUP_REPEATS).courses()).containsExactly("a");
    }

    /** Each slot has two courses, but the three of them share the same two. */
    @Test
    void slotsThatShareTooFewCoursesCannotAllBeFilled() {
        CourseId x = offer("x", 6, 2, 1);
        CourseId y = offer("y", 6, 2, 1);
        CourseId z = offer("z", 6, 2, 1);
        ElectiveSlot shared = new ElectiveSlot(2, 1, 6, Set.of(x, y));
        slots.addAll(List.of(shared, shared, shared));
        assertThat(one(Rule.GROUP_SIZE)).isEqualTo(RuleCheck.number(Rule.GROUP_SIZE, null, 2, 3, null));

        slots.removeLast();
        slots.add(new ElectiveSlot(2, 1, 6, Set.of(x, y, z)));
        assertThat(one(Rule.GROUP_SIZE).satisfied()).as("the third takes z, whatever the order").isTrue();
    }

    @Test
    void tooManyExamsWarnButDoNotStop() {
        for (int i = 0; i < 12; i++) take("small" + i, 1, 1, 1);

        assertThat(one(Rule.EXAMS)).satisfies(check -> {
            assertThat(check.value()).as("six courses, twelve small ones, the free choices as one").isEqualTo(19);
            assertThat(check.satisfied()).isFalse();
            assertThat(check.blocks()).isFalse();
        });
    }

    /** The same curriculum under two regulations. */
    @Test
    void theThresholdsAreThoseOfTheRegulation() {
        regulation = RegulationFixtures.another(2027);

        assertThat(one(Rule.FREE_CHOICE_CFU)).isEqualTo(RuleCheck.number(Rule.FREE_CHOICE_CFU, null, 12, 12, null));
        assertThat(one(Rule.EXAMS).max()).isEqualTo(11);
        assertThat(one(Rule.INTERNSHIP)).isEqualTo(RuleCheck.number(Rule.INTERNSHIP, null, 1, 0, 1));
        assertThat(check()).filteredOn(check -> check.rule() == Rule.YEAR_CFU).allMatch(check -> check.min() == 48 && check.max() == 72);
    }

    private List<RuleCheck> check() {
        return new CurriculumRules(degree, catalogue, prerequisites, regulation).check(new Composition(courses, slots));
    }

    private List<Rule> broken() {
        return check().stream().filter(check -> !check.satisfied()).map(RuleCheck::rule).toList();
    }

    private RuleCheck one(Rule rule) {
        return check().stream().filter(check -> check.rule() == rule).findFirst().orElseThrow();
    }

    private static ElectiveSlot free(int year, int cfu) { return new ElectiveSlot(year, 1, cfu, Set.of()); }

    private void drop(CourseId id) { courses.removeIf(planned -> planned.courseId().equals(id)); }

    private CourseId take(String name, int cfu, int year, int semester) {
        CourseId id = offer(name, cfu, year, semester);
        courses.add(new PlannedCourse(id, null));
        return id;
    }

    private CourseId offer(String name, int cfu, int year, int semester) {
        Course course = new Course(MiurAcronymType.ING, name, CourseType.INFORMATICA, cfu, false, year, null, degree.getId());
        course.changeSemester(semester);
        catalogue.put(course.getId(), course);
        return course.getId();
    }
}
