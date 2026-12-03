package com.alex.unijourneybackend.modules.student.application.command.swap;


import java.util.NoSuchElementException;
import java.util.Objects;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.alex.unijourneybackend.common.application.bus.command.CommandHandler;
import com.alex.unijourneybackend.common.application.events.PendingDomainEventsPublisher;
import com.alex.unijourneybackend.common.domain.exception.StateConflictException;
import com.alex.unijourneybackend.modules.course.application.port.out.CourseRepositoryPort;
import com.alex.unijourneybackend.modules.course.domain.model.Course;
import com.alex.unijourneybackend.modules.degree_course.application.port.out.DegreeCourseRepositoryPort;
import com.alex.unijourneybackend.modules.degree_course.domain.valueobject.DegreeCourseId;
import com.alex.unijourneybackend.modules.professor.application.port.out.ProfessorRepositoryPort;
import com.alex.unijourneybackend.modules.professor.domain.model.Professor;
import com.alex.unijourneybackend.modules.student.application.port.out.CourseBookingsPort;
import com.alex.unijourneybackend.modules.student.application.port.out.StudentRepositoryPort;
import com.alex.unijourneybackend.modules.student.domain.model.Student;
import com.alex.unijourneybackend.modules.student.application.readmodel.StudyPlanView;
import com.alex.unijourneybackend.modules.student.application.readmodel.StudyPlanViewAssembler;
import com.alex.unijourneybackend.modules.student.domain.exception.MandatoryCourseException;
import com.alex.unijourneybackend.modules.student.domain.model.StudyPlan;
import com.alex.unijourneybackend.modules.student.domain.service.StudyPlanConflictOfInterest;

@Service
public class SwapCourseHandler
    implements CommandHandler<SwapCourseCommand, StudyPlanView> {


    private final CourseRepositoryPort coursePort;
    private final DegreeCourseRepositoryPort degreeCoursePort;
    private final StudentRepositoryPort studentPort;
    private final StudyPlanViewAssembler assembler;
    private final CourseBookingsPort courseBookings;
    private final PendingDomainEventsPublisher publisher;
    private final ProfessorRepositoryPort professorPort;

    public SwapCourseHandler(
        CourseRepositoryPort coursePort,
        DegreeCourseRepositoryPort degreeCoursePort,
        StudentRepositoryPort studentPort,
        StudyPlanViewAssembler assembler,
        CourseBookingsPort courseBookings,
        PendingDomainEventsPublisher publisher,
        ProfessorRepositoryPort professorPort
    ) {
        this.professorPort = professorPort;
        this.coursePort = coursePort;
        this.degreeCoursePort = degreeCoursePort;
        this.studentPort = studentPort;
        this.assembler = assembler;
        this.courseBookings = courseBookings;
        this.publisher = publisher;
    }

    @Override
    @Transactional
    public StudyPlanView handle(SwapCourseCommand command) {

        Student student = studentPort
            .findByUsername(Objects.requireNonNull(command.username(), "Username cannot be null"))
            .orElseThrow(() -> new NoSuchElementException("Student not found: " + command.username()));

        Course courseToRemove = findCourseInPlan(student.getStudyPlan(), command.courseToRemove(), command.degreeCourseOfCourseToRemove());

        if (courseToRemove.isMandatoryCourse())
            throw new MandatoryCourseException(courseToRemove.getName());

        DegreeCourseId degreeCourseId = degreeCoursePort
            .findByName(Objects.requireNonNull(command.degreeCourseOfCourseToAdd(), "Degree course name cannot be null"))
            .orElseThrow(() -> new NoSuchElementException("Degree course not found: " + command.degreeCourseOfCourseToAdd()))
            .getId();

        Course courseToAdd = coursePort
            .findByNameAndDegreeCourseId(
                Objects.requireNonNull(command.courseToAdd(), "Course name cannot be null"),
                Objects.requireNonNull(degreeCourseId, "Degree course id cannot be null"))
            .orElseThrow(() -> new NoSuchElementException("Course not found: " + command.courseToAdd()));

        // a professor who is also a student cannot add a course they teach
        StudyPlanConflictOfInterest.checkCourseToAdd(
            professorPort.findById(student.getId()).map(Professor::getProfessorCode), courseToAdd);

        if (!courseToAdd.getCfu().equals(courseToRemove.getCfu()))
            throw new StateConflictException("The new course must have the same number of CFU as the course to be replaced.");

        // the new course takes the slot of the replaced one: same year of the student's plan
        int slotYear = student.getStudyPlan().placementOf(courseToRemove.getId())
            .orElse(Objects.requireNonNull(courseToRemove.getYearOfStudy(), "Year of study cannot be null"));

        student.swapCourseInStudyPlan(
            courseToRemove.getId(), courseToAdd.getId(), slotYear, courseToRemove.getName(), courseToAdd.getName(),
            command.username());

        studentPort.save(student);

        courseBookings.cancelOpenBookings(student, command.username(), courseToRemove);


        publisher.publish(student);

        return assembler.forStudent(student.getStudyPlan());
    }


    private Course findCourseInPlan(StudyPlan plan, String courseName, String degreeCourseName) {
        Objects.requireNonNull(courseName, "Course to remove name cannot be null");
        return plan
            .getCourseIds()
            .stream()
            .flatMap(id -> coursePort.findById(Objects.requireNonNull(id, "Course id cannot be null")).stream())
            .filter(c -> c.getName().equals(courseName))
            .filter(c -> degreeCourseName == null || degreeCoursePort
                .findById(Objects.requireNonNull(c.getDegreeCourseId(), "Degree course not found"))
                .map(degreeCourse -> Objects.requireNonNull(degreeCourse.getName(), "Degree course name cannot be null"))
                .filter(degreeCourseName::equals)
                .isPresent())
            .findFirst()
            .orElseThrow(() -> new NoSuchElementException("Course to remove not found in study plan: " + courseName));
    }


}
