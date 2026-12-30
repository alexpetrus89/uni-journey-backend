package com.alex.unijourneybackend.modules.examination_appeal.application.support;

import java.util.Collection;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

import org.springframework.stereotype.Component;

import com.alex.unijourneybackend.modules.course.application.port.out.CourseRepositoryPort;
import com.alex.unijourneybackend.modules.course.domain.model.Course;
import com.alex.unijourneybackend.modules.course.domain.valueobject.CourseId;
import com.alex.unijourneybackend.modules.examination.application.port.out.ExaminationRepositoryPort;
import com.alex.unijourneybackend.modules.prerequisite.application.api.CoursePrerequisites;
import com.alex.unijourneybackend.modules.student.application.port.out.StudentRepositoryPort;
import com.alex.unijourneybackend.modules.student.domain.model.Student;
import com.alex.unijourneybackend.modules.student.domain.valueobject.Register;

/**
 * The exams a student must pass before another one: the one rule behind booking, lists and notifications. A
 * prerequisite counts as passed when it is in the booklet (an integrated course: with all its modules). One that is not in
 * the student's plan is not asked for, or its exam could never be taken: the plan may have been changed.
 */
@Component
public class MissingPrerequisites {

    private final CoursePrerequisites prerequisites;
    private final ExaminationRepositoryPort examinations;
    private final StudentRepositoryPort students;
    private final CourseRepositoryPort courses;

    public MissingPrerequisites(
        CoursePrerequisites prerequisites,
        ExaminationRepositoryPort examinations,
        StudentRepositoryPort students,
        CourseRepositoryPort courses
    ) {
        this.prerequisites = prerequisites;
        this.examinations = examinations;
        this.students = students;
        this.courses = courses;
    }

    /** The names of the courses the student must still pass before each of these; a course that waits for none is absent. */
    public Map<CourseId, List<String>> of(Student student, Collection<CourseId> wanted) {
        Map<CourseId, Set<CourseId>> all = prerequisites.of(wanted);
        if (all.isEmpty()) return Map.of();
        Set<CourseId> passed = examinations.findByRegister(student.getRegister()).stream()
            .map(examination -> examination.getCourseId()).collect(Collectors.toSet());

        Map<CourseId, Set<CourseId>> missing = new HashMap<>();
        all.forEach((course, before) -> {
            Set<CourseId> left = before.stream()
                .filter(id -> student.hasCourseInStudyPlan(id) && !passed.contains(id)).collect(Collectors.toSet());
            if (!left.isEmpty()) missing.put(course, left);
        });
        Map<CourseId, Course> named = courses.findAllByIds(missing.values().stream().flatMap(Set::stream).collect(Collectors.toSet()));
        Map<CourseId, List<String>> names = new HashMap<>();
        missing.forEach((course, left) -> names.put(course, left.stream().map(id -> named.get(id).getName()).sorted().toList()));
        return names;
    }

    /** The students who cannot take the exam of this course yet, all at once. */
    public Set<Register> studentsWaitingFor(CourseId course) {
        Set<Register> waiting = new HashSet<>();
        for (CourseId before : prerequisites.of(List.of(course)).getOrDefault(course, Set.of())) {
            Set<Register> passed = examinations.findRegistersByCourseId(before);
            students.findActiveByStudyPlanCourse(before).stream()
                .map(planned -> planned.register()).filter(register -> !passed.contains(register)).forEach(waiting::add);
        }
        return waiting;
    }
}
