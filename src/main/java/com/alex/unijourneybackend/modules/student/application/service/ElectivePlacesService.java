package com.alex.unijourneybackend.modules.student.application.service;

import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.alex.unijourneybackend.common.domain.exception.StateConflictException;
import com.alex.unijourneybackend.modules.course.application.port.out.CourseRepositoryPort;
import com.alex.unijourneybackend.modules.course.domain.model.Course;
import com.alex.unijourneybackend.modules.course.domain.valueobject.CourseId;
import com.alex.unijourneybackend.modules.professor.application.port.out.ProfessorRepositoryPort;
import com.alex.unijourneybackend.modules.professor.domain.valueobject.ProfessorCode;
import com.alex.unijourneybackend.modules.student.application.api.ElectivePlaces;
import com.alex.unijourneybackend.modules.student.application.port.out.StudentRepositoryPort;
import com.alex.unijourneybackend.modules.student.domain.model.PlanSlot;
import com.alex.unijourneybackend.modules.student.domain.model.Student;

@Service
@Transactional(readOnly = true)
public class ElectivePlacesService implements ElectivePlaces {

    private final StudentRepositoryPort students;
    private final CourseRepositoryPort courses;
    private final ProfessorRepositoryPort professors;
    private final ElectiveCourses electives;

    public ElectivePlacesService(
        StudentRepositoryPort students, CourseRepositoryPort courses, ProfessorRepositoryPort professors, ElectiveCourses electives
    ) {
        this.students = students;
        this.courses = courses;
        this.professors = professors;
        this.electives = electives;
    }

    @Override
    public List<Option> options(Student career) {
        List<PlanSlot> places = career.getStudyPlan().getSlots().stream().filter(slot -> slot.isEmpty() && !slot.isFree()).toList();
        Set<CourseId> listed = places.stream().flatMap(slot -> slot.options().stream()).collect(Collectors.toSet());
        if (listed.isEmpty()) return List.of();
        Map<CourseId, Course> byId = courses.findAllByIds(listed);
        // a professor who is also a student does not study what they teach
        Optional<ProfessorCode> own = professors.findById(career.getId()).map(professor -> professor.getProfessorCode());

        Map<CourseId, Option> found = new LinkedHashMap<>();
        for (PlanSlot place : places)
            place.options().stream()
                .map(byId::get)
                .filter(course -> course != null && electives.canFill(career, place, course))
                .filter(course -> own.isEmpty() || !course.isTaughtBy(own.get()))
                .forEach(course -> found.putIfAbsent(course.getId(), new Option(course, place.yearOfStudy())));
        return List.copyOf(found.values());
    }

    @Override
    @Transactional
    public void place(Student career, List<Course> chosen, String username) {
        for (Course course : chosen) {
            PlanSlot place = career.getStudyPlan().getSlots().stream()
                .filter(slot -> slot.isEmpty() && !slot.isFree() && electives.canFill(career, slot, course))
                // the one that leaves the most freedom to the courses after this
                .min(Comparator.comparingInt(slot -> slot.options().size()))
                .orElseThrow(() -> new StateConflictException("There is no place left in the study plan for '%s'.".formatted(course.getName())));
            career.chooseElective(place.id(), course.getId(), course.getCfu(), course.getName(), null, username);
        }
        if (!chosen.isEmpty()) students.save(career);
    }
}
