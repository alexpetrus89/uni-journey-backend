package com.alex.unijourneybackend.modules.student.application.readmodel;

import java.util.Comparator;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;

import org.springframework.stereotype.Component;

import com.alex.unijourneybackend.modules.course.application.port.out.CourseRepositoryPort;
import com.alex.unijourneybackend.modules.course.domain.model.Course;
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

    /** The plan as seen by its student: every non-mandatory course can be replaced. */
    public StudyPlanView forStudent(StudyPlan plan) {
        return build(plan, true);
    }

    /** The plan embedded in another resource (e.g. the admin's student detail): data only. */
    public StudyPlanView plain(StudyPlan plan) {
        return build(plan, false);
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

    private StudyPlanView build(StudyPlan plan, boolean withActions) {
        Map<DegreeCourseId, String> degreeNames = new HashMap<>();
        List<StudyPlanCourseView> courses = plan.getCourseIds().stream()
            .flatMap(id -> coursePort.findById(Objects.requireNonNull(id, "Course ID cannot be null")).stream())
            .map(c -> view(c,
                degreeNames.computeIfAbsent(c.getDegreeCourseId(), this::degreeCourseName),
                // a swapped-in course sits in the year of the course it replaced
                Optional.ofNullable(c.getId()).flatMap(plan::placementOf).orElse(c.getYearOfStudy()),
                withActions && !c.isMandatoryCourse() ? EnumSet.of(StudyPlanAction.REPLACE) : Set.of()))
            .sorted(VIEW_ORDER)
            .toList();
        return new StudyPlanView(plan.getOrdering(), courses);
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
