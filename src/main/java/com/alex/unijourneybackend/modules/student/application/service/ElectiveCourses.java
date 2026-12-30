package com.alex.unijourneybackend.modules.student.application.service;

import java.util.List;
import java.util.NoSuchElementException;
import java.util.Objects;

import org.springframework.stereotype.Service;

import com.alex.unijourneybackend.common.domain.pagination.PageQuery;
import com.alex.unijourneybackend.modules.course.application.port.out.CourseRepositoryPort;
import com.alex.unijourneybackend.modules.course.domain.enums.CourseActivity;
import com.alex.unijourneybackend.modules.course.domain.model.Course;
import com.alex.unijourneybackend.modules.course.domain.valueobject.CourseId;
import com.alex.unijourneybackend.modules.degree_course.application.port.out.DegreeCourseRepositoryPort;
import com.alex.unijourneybackend.modules.degree_course.domain.valueobject.DegreeCourseId;
import com.alex.unijourneybackend.modules.student.domain.model.PlanSlot;
import com.alex.unijourneybackend.modules.student.domain.model.Student;

/** Which courses can fill an elective slot: one answer for the list the student sees and for the choice itself. */
@Service
public class ElectiveCourses {

    private final CourseRepositoryPort coursePort;
    private final DegreeCourseRepositoryPort degreeCoursePort;

    public ElectiveCourses(CourseRepositoryPort coursePort, DegreeCourseRepositoryPort degreeCoursePort) {
        this.coursePort = coursePort;
        this.degreeCoursePort = degreeCoursePort;
    }

    /**
     * The courses of a degree course that can fill the slot; the group of the slot, whatever the degree course, when it has one.
     *
     * @param degreeCourse null or blank: the student's own
     */
    public List<Course> of(Student student, PlanSlot slot, String degreeCourse) {
        List<Course> courses = slot.isFree()
            ? coursePort.findByDegreeCourseId(PageQuery.unpaged(), degreeCourseId(student, degreeCourse)).content()
            : List.copyOf(coursePort.findAllByIds(slot.options()).values());
        return courses.stream().filter(course -> canFill(student, slot, course)).toList();
    }

    /**
     * Of another degree course only what is not mandatory there: its final exam or its core are nobody's elective. Of
     * the student's own, every course the curriculum left out, but not an internship or a final exam.
     */
    public boolean canFill(Student student, PlanSlot slot, Course course) {
        CourseId id = Objects.requireNonNull(course.getId());
        return slot.accepts(id, course.getCfu())
            && !student.hasCourseInStudyPlan(id)
            && (!slot.isFree() || course.getActivity() == CourseActivity.TAUGHT
                && (!course.isMandatoryCourse() || student.getDegreeCourseId().equals(course.getDegreeCourseId())));
    }

    public DegreeCourseId degreeCourseId(Student student, String degreeCourse) {
        if (degreeCourse == null || degreeCourse.isBlank()) return student.getDegreeCourseId();
        return degreeCoursePort.findByName(degreeCourse)
            .orElseThrow(() -> new NoSuchElementException("Degree course not found: " + degreeCourse))
            .getId();
    }
}
