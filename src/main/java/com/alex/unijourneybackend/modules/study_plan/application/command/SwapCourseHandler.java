package com.alex.unijourneybackend.modules.study_plan.application.command;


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
import com.alex.unijourneybackend.modules.examination_appeal.application.service.AppealBookingService;
import com.alex.unijourneybackend.modules.student.application.assembler.StudyPlanResponseAssembler;
import com.alex.unijourneybackend.modules.student.application.port.out.StudentRepositoryPort;
import com.alex.unijourneybackend.modules.student.domain.model.Student;
import com.alex.unijourneybackend.modules.study_plan.domain.exception.MandatoryCourseException;
import com.alex.unijourneybackend.modules.study_plan.domain.model.StudyPlan;
import com.alex.unijourneybackend.modules.study_plan.web.dto.response.SwapCourseResponse;

@Service
public class SwapCourseHandler
    implements CommandHandler<SwapCourseCommand, SwapCourseResponse> {


    private final CourseRepositoryPort coursePort;
    private final DegreeCourseRepositoryPort degreeCoursePort;
    private final StudentRepositoryPort studentPort;
    private final StudyPlanResponseAssembler assembler;
    private final AppealBookingService appealBookingService;
    private final PendingDomainEventsPublisher publisher;

    public SwapCourseHandler(
        CourseRepositoryPort coursePort,
        DegreeCourseRepositoryPort degreeCoursePort,
        StudentRepositoryPort studentPort,
        StudyPlanResponseAssembler assembler,
        AppealBookingService appealBookingService,
        PendingDomainEventsPublisher publisher
    ) {
        this.coursePort = coursePort;
        this.degreeCoursePort = degreeCoursePort;
        this.studentPort = studentPort;
        this.assembler = assembler;
        this.appealBookingService = appealBookingService;
        this.publisher = publisher;
    }

    @Override
    @Transactional
    public SwapCourseResponse handle(SwapCourseCommand command) {

        Student student = studentPort
            .findByUsername(Objects.requireNonNull(command.username(), "Username cannot be null"))
            .orElseThrow(() -> new NoSuchElementException("Student not found: " + command.username()));

        Course courseToRemove = findCourseInPlan(student.getStudyPlan(), command.courseToRemove(), command.degreeCourseOfCourseToRemove());

        if (courseToRemove.isMandatoryCourse())
            throw new MandatoryCourseException("Course '" + courseToRemove.getName() + "' is mandatory and cannot be replaced.");

        DegreeCourseId degreeCourseId = degreeCoursePort
            .findByName(Objects.requireNonNull(command.degreeCourseOfCourseToAdd(), "Degree course name cannot be null"))
            .orElseThrow(() -> new NoSuchElementException("Degree course not found: " + command.degreeCourseOfCourseToAdd()))
            .getId();

        Course courseToAdd = coursePort
            .findByNameAndDegreeCourseId(
                Objects.requireNonNull(command.courseToAdd(), "Course name cannot be null"),
                Objects.requireNonNull(degreeCourseId, "Degree course id cannot be null"))
            .orElseThrow(() -> new NoSuchElementException("Course not found: " + command.courseToAdd()));

        if (!courseToAdd.getCfu().equals(courseToRemove.getCfu()))
            throw new StateConflictException("The new course must have the same number of CFU as the course to be replaced.");

        student.swapCourseInStudyPlan(courseToRemove.getId(), courseToAdd.getId(), courseToRemove.getName(), courseToAdd.getName());

        studentPort.save(student);

        appealBookingService.cancelOpenBookings(student, courseToRemove);

        publisher.publish(student);

        return new SwapCourseResponse(assembler.assemble(student.getStudyPlan()));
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
