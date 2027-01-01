package com.alex.unijourneybackend.modules.curriculum.domain.service;

import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.IntStream;

import com.alex.unijourneybackend.modules.course.domain.enums.CourseActivity;
import com.alex.unijourneybackend.modules.course.domain.model.Course;
import com.alex.unijourneybackend.modules.course.domain.valueobject.CourseId;
import com.alex.unijourneybackend.modules.curriculum.domain.model.Composition;
import com.alex.unijourneybackend.modules.curriculum.domain.model.Curriculum.ElectiveSlot;
import com.alex.unijourneybackend.modules.curriculum.domain.model.Curriculum.PlannedCourse;
import com.alex.unijourneybackend.modules.curriculum.domain.model.RuleCheck;
import com.alex.unijourneybackend.modules.curriculum.domain.model.RuleCheck.Rule;
import com.alex.unijourneybackend.modules.degree_course.domain.model.DegreeCourse;
import com.alex.unijourneybackend.modules.regulation.domain.model.Regulation;

/**
 * What a curriculum must respect to be offered. CFU of the degree and of a year: D.M. 270/2004, art. 5 and 7. Free choices
 * and number of exams (the free choices count as one): the {@link Regulation} of the university, within the limits of
 * D.M. 1648 and 1649 of 2023. The tolerance around the 60 CFU of a year is the university's too. The final exam is asked by
 * the law (D.M. 270/2004, art. 10 and 11), so no regulation leaves it out.
 */
public final class CurriculumRules {

    private static final int YEAR_CFU = Regulation.YEAR_CFU;

    private final DegreeCourse degreeCourse;
    private final Map<CourseId, Course> courses;
    private final Map<CourseId, Set<CourseId>> prerequisites;
    private final Regulation regulation;

    /**
     * @param courses       at least those of the composition
     * @param prerequisites the direct ones, by course
     * @param regulation    in force when the curriculum is published
     */
    public CurriculumRules(
        DegreeCourse degreeCourse, Map<CourseId, Course> courses, Map<CourseId, Set<CourseId>> prerequisites, Regulation regulation
    ) {
        this.degreeCourse = degreeCourse;
        this.courses = Map.copyOf(courses);
        this.prerequisites = Map.copyOf(prerequisites);
        this.regulation = regulation;
    }

    public List<RuleCheck> check(Composition composition) {
        List<ElectiveSlot> groups = composition.slots().stream().filter(slot -> !slot.options().isEmpty()).toList();
        List<ElectiveSlot> free = composition.slots().stream().filter(slot -> slot.options().isEmpty()).toList();
        int duration = degreeCourse.getDuration();
        int total = duration * YEAR_CFU;
        int tolerance = regulation.yearCfuTolerance();

        List<RuleCheck> checks = new ArrayList<>();
        checks.add(RuleCheck.number(Rule.TOTAL_CFU, null,
            composition.courses().stream().mapToInt(planned -> course(planned.courseId()).getCfu()).sum() + cfu(composition.slots()), total, total));
        for (int year = 1; year <= duration; year++)
            checks.add(RuleCheck.number(Rule.YEAR_CFU, year, cfuOfYear(composition, year), YEAR_CFU - tolerance, YEAR_CFU + tolerance));
        checks.add(RuleCheck.number(Rule.INTERNSHIP, null, count(composition, CourseActivity.INTERNSHIP), regulation.internshipRequired() ? 1 : 0, 1));
        checks.add(RuleCheck.number(Rule.FINAL_EXAM, null, count(composition, CourseActivity.FINAL_EXAM), 1, 1));
        checks.add(RuleCheck.number(Rule.FREE_CHOICE_CFU, null, cfu(free), regulation.freeChoiceCfu(degreeCourse.getGraduationClass()), null));
        checks.add(RuleCheck.courses(Rule.PREREQUISITES, beforeTheirPrerequisites(composition)));
        if (!groups.isEmpty()) {
            checks.add(RuleCheck.courses(Rule.GROUP_COURSES, unsuitable(groups)));
            checks.add(RuleCheck.courses(Rule.GROUP_REPEATS, names(groups.stream()
                .flatMap(slot -> slot.options().stream()).filter(composition.courseIds()::contains).toList())));
            checks.add(RuleCheck.number(Rule.GROUP_SIZE, null, fillable(groups), groups.size(), null));
        }
        checks.add(RuleCheck.number(Rule.EXAMS, null,
            count(composition, CourseActivity.TAUGHT) + groups.size() + (free.isEmpty() ? 0 : 1), null, regulation.maxExams(degreeCourse.getGraduationClass())));
        return List.copyOf(checks);
    }

    private Course course(CourseId id) { return courses.get(id); }

    private int yearOf(PlannedCourse planned) {
        return planned.yearOfStudy() != null ? planned.yearOfStudy() : course(planned.courseId()).getYearOfStudy();
    }

    private static int cfu(Collection<ElectiveSlot> slots) { return slots.stream().mapToInt(ElectiveSlot::cfu).sum(); }

    private int cfuOfYear(Composition composition, int year) {
        return composition.courses().stream().filter(planned -> yearOf(planned) == year).mapToInt(planned -> course(planned.courseId()).getCfu()).sum()
            + cfu(composition.slots().stream().filter(slot -> slot.yearOfStudy() == year).toList());
    }

    private int count(Composition composition, CourseActivity activity) {
        return (int) composition.courses().stream().filter(planned -> course(planned.courseId()).getActivity() == activity).count();
    }

    /** The courses, also of a group, whose lectures end before those of a prerequisite every student of the curriculum takes. */
    private List<String> beforeTheirPrerequisites(Composition composition) {
        Map<CourseId, Integer> ends = new HashMap<>();
        for (PlannedCourse planned : composition.courses())
            ends.put(planned.courseId(), period(yearOf(planned), course(planned.courseId()).lastSemester()));
        Set<CourseId> broken = new HashSet<>();
        ends.forEach((id, end) -> { if (needsLater(id, end, ends)) broken.add(id); });
        for (ElectiveSlot slot : composition.slots())
            for (CourseId option : slot.options())
                if (needsLater(option, period(slot.yearOfStudy(), slot.semester()), ends)) broken.add(option);
        return names(broken);
    }

    private boolean needsLater(CourseId course, int end, Map<CourseId, Integer> ends) {
        return prerequisites.getOrDefault(course, Set.of()).stream().anyMatch(before -> ends.getOrDefault(before, 0) > end);
    }

    private static int period(int year, int semester) { return year * 10 + semester; }

    private List<String> unsuitable(List<ElectiveSlot> groups) {
        return names(groups.stream().flatMap(slot -> slot.options().stream().filter(id -> !suits(course(id), slot))).toList());
    }

    private static boolean suits(Course course, ElectiveSlot slot) {
        return course.getActivity() == CourseActivity.TAUGHT && course.getCfu() == slot.cfu()
            && course.getYearOfStudy() == slot.yearOfStudy() && course.lastSemester() <= slot.semester();
    }

    /**
     * How many slots can get a course each, all different: a maximum matching between slots and courses (augmenting
     * paths). By Hall's theorem it reaches every slot if and only if any k slots offer at least k courses together,
     * which counting the courses of each slot alone does not tell.
     */
    private static int fillable(List<ElectiveSlot> groups) {
        Map<CourseId, Integer> takenBy = new HashMap<>();
        return (int) IntStream.range(0, groups.size()).filter(slot -> assign(slot, groups, takenBy, new HashSet<>())).count();
    }

    private static boolean assign(int slot, List<ElectiveSlot> groups, Map<CourseId, Integer> takenBy, Set<CourseId> tried) {
        for (CourseId option : groups.get(slot).options()) {
            if (!tried.add(option)) continue;
            Integer holder = takenBy.get(option);
            if (holder == null || assign(holder, groups, takenBy, tried)) {
                takenBy.put(option, slot);
                return true;
            }
        }
        return false;
    }

    private List<String> names(Collection<CourseId> ids) {
        return ids.stream().distinct().map(id -> course(id).getName()).sorted().toList();
    }
}
