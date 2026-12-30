package com.alex.unijourneybackend.modules.student.application.readmodel;

import java.util.Comparator;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;

import org.springframework.stereotype.Component;

import com.alex.unijourneybackend.modules.course.application.port.out.CourseRepositoryPort;
import com.alex.unijourneybackend.modules.course.domain.model.Course;
import com.alex.unijourneybackend.modules.course.domain.valueobject.CourseId;
import com.alex.unijourneybackend.modules.degree_course.application.port.out.DegreeCourseRepositoryPort;
import com.alex.unijourneybackend.modules.degree_course.domain.valueobject.DegreeCourseId;
import com.alex.unijourneybackend.modules.student.domain.model.StudyPlan;

/** Builds study plan read models; the REPLACE / SWAP_IN actions encode the swap rules. */
@Component
public class StudyPlanViewAssembler {

    static final Comparator<Course> PLAN_ORDER = Comparator
        .comparing((Course c) -> Objects.requireNonNull(c.getYearOfStudy()))
        .thenComparing(c -> Objects.requireNonNull(c.getName()));

    private static final Comparator<StudyPlanCourseView> VIEW_ORDER = Comparator
        .comparing((StudyPlanCourseView v) -> Objects.requireNonNull(v.yearOfStudy()))
        .thenComparing(v -> Objects.requireNonNull(v.name()));

    private final CourseRepositoryPort coursePort;
    private final DegreeCourseRepositoryPort degreeCoursePort;

    public StudyPlanViewAssembler(CourseRepositoryPort coursePort, DegreeCourseRepositoryPort degreeCoursePort) {
        this.coursePort = coursePort;
        this.degreeCoursePort = degreeCoursePort;
    }

    /**
     * The plan as seen by its student. With a curriculum the choices are its slots, as long as their course is not in
     * the booklet; without one, every non-mandatory course can be replaced.
     */
    public StudyPlanView forStudent(StudyPlan plan, Set<CourseId> passedCourseIds) {
        return build(plan, true, passedCourseIds);
    }

    /** The plan embedded in another resource (e.g. the admin's student detail): data only. */
    public StudyPlanView plain(StudyPlan plan) {
        return build(plan, false, Set.of());
    }

    /**
     * Candidates for a swap. {@code replacedCfu} is the CFU of the course being replaced, or null
     * when the student is only browsing: then no candidate is swappable.
     */
    public List<StudyPlanCourseView> candidates(List<Course> courses, String degreeCourseName, Integer replacedCfu) {
        return courses.stream()
            .sorted(PLAN_ORDER)
            .map(c -> view(c, degreeCourseName,
                replacedCfu != null && replacedCfu.equals(c.getCfu()) ? EnumSet.of(StudyPlanAction.SWAP_IN) : Set.of()))
            .toList();
    }

    /** The courses that can fill a slot. */
    public List<StudyPlanCourseView> electives(List<Course> courses) {
        Map<DegreeCourseId, String> degreeNames = new HashMap<>();
        return courses.stream()
            .sorted(PLAN_ORDER)
            .map(c -> view(c, degreeNames.computeIfAbsent(c.getDegreeCourseId(), this::degreeCourseName), EnumSet.of(StudyPlanAction.CHOOSE)))
            .toList();
    }

    private StudyPlanView build(StudyPlan plan, boolean withActions, Set<CourseId> passed) {
        Map<DegreeCourseId, String> degreeNames = new HashMap<>();
        Set<CourseId> ids = new HashSet<>(plan.getCourseIds());
        plan.getSlots().forEach(slot -> ids.addAll(slot.options()));
        Map<CourseId, Course> found = coursePort.findAllByIds(ids);
        boolean replaceable = withActions && plan.getCurriculum().isEmpty();
        List<StudyPlanCourseView> courses = plan.getCourseIds().stream()
            .map(found::get)
            .filter(Objects::nonNull)
            .map(c -> view(c,
                degreeNames.computeIfAbsent(c.getDegreeCourseId(), this::degreeCourseName),
                // a swapped-in course sits in the year of the course it replaced
                Optional.ofNullable(c.getId()).flatMap(plan::placementOf).orElse(c.getYearOfStudy()),
                replaceable && !c.isMandatoryCourse() ? EnumSet.of(StudyPlanAction.REPLACE) : Set.of()))
            .sorted(VIEW_ORDER)
            .toList();
        List<StudyPlanView.Slot> slots = plan.getSlots().stream()
            .map(slot -> new StudyPlanView.Slot(slot.id(), slot.yearOfStudy(), slot.semester(), slot.cfu(),
                slot.options().stream().map(found::get).filter(Objects::nonNull).map(c -> c.getName()).sorted().toList(),
                slot.chosenCourse().map(found::get).map(c -> c.getName()).orElse(null),
                withActions && slot.chosenCourse().filter(passed::contains).isEmpty()))
            .toList();
        return new StudyPlanView(plan.getOrdering(), plan.getCurriculum().orElse(null), courses, slots);
    }

    private static StudyPlanCourseView view(Course course, String degreeCourseName, Set<StudyPlanAction> actions) {
        return view(course, degreeCourseName, course.getYearOfStudy(), actions);
    }

    private static StudyPlanCourseView view(Course course, String degreeCourseName, Integer yearOfStudy, Set<StudyPlanAction> actions) {
        return new StudyPlanCourseView(
            course.getName(),
            degreeCourseName,
            course.getCfu(),
            yearOfStudy,
            course.isMandatoryCourse(),
            course.getType().name(),
            actions,
            course.getModules().stream().map(m -> new StudyPlanCourseView.Module(m.name(), m.cfu())).toList());
    }

    private String degreeCourseName(DegreeCourseId id) {
        return degreeCoursePort.findById(Objects.requireNonNull(id)).map(dc -> dc.getName()).orElse(null);
    }
}
