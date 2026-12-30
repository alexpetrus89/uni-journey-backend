package com.alex.unijourneybackend.modules.student.application.command.chooseelective;

import java.util.NoSuchElementException;
import java.util.Set;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.alex.unijourneybackend.common.application.bus.command.CommandHandler;
import com.alex.unijourneybackend.common.application.events.PendingDomainEventsPublisher;
import com.alex.unijourneybackend.common.domain.exception.StateConflictException;
import com.alex.unijourneybackend.modules.course.application.port.out.CourseRepositoryPort;
import com.alex.unijourneybackend.modules.course.domain.model.Course;
import com.alex.unijourneybackend.modules.course.domain.valueobject.CourseId;
import com.alex.unijourneybackend.modules.professor.application.port.out.ProfessorRepositoryPort;
import com.alex.unijourneybackend.modules.student.application.port.out.CourseBookingsPort;
import com.alex.unijourneybackend.modules.student.application.port.out.PassedCoursesPort;
import com.alex.unijourneybackend.modules.student.application.port.out.StudentRepositoryPort;
import com.alex.unijourneybackend.modules.student.application.readmodel.StudyPlanView;
import com.alex.unijourneybackend.modules.student.application.readmodel.StudyPlanViewAssembler;
import com.alex.unijourneybackend.modules.student.application.service.ElectiveCourses;
import com.alex.unijourneybackend.modules.student.domain.model.PlanSlot;
import com.alex.unijourneybackend.modules.student.domain.model.Student;
import com.alex.unijourneybackend.modules.student.domain.service.StudyPlanConflictOfInterest;

@Service
public class ChooseElectiveHandler implements CommandHandler<ChooseElectiveCommand, StudyPlanView> {

    private final StudentRepositoryPort studentPort;
    private final CourseRepositoryPort coursePort;
    private final ProfessorRepositoryPort professorPort;
    private final PassedCoursesPort passedCourses;
    private final CourseBookingsPort courseBookings;
    private final ElectiveCourses electives;
    private final StudyPlanViewAssembler assembler;
    private final PendingDomainEventsPublisher publisher;

    public ChooseElectiveHandler(
        StudentRepositoryPort studentPort,
        CourseRepositoryPort coursePort,
        ProfessorRepositoryPort professorPort,
        PassedCoursesPort passedCourses,
        CourseBookingsPort courseBookings,
        ElectiveCourses electives,
        StudyPlanViewAssembler assembler,
        PendingDomainEventsPublisher publisher
    ) {
        this.studentPort = studentPort;
        this.coursePort = coursePort;
        this.professorPort = professorPort;
        this.passedCourses = passedCourses;
        this.courseBookings = courseBookings;
        this.electives = electives;
        this.assembler = assembler;
        this.publisher = publisher;
    }

    @Override
    @Transactional
    public StudyPlanView handle(ChooseElectiveCommand command) {
        Student student = studentPort.findByUsername(command.username())
            .orElseThrow(() -> new NoSuchElementException("Student not found: " + command.username()));
        student.assertActive();
        PlanSlot slot = student.getStudyPlan().findSlot(command.slotId())
            .orElseThrow(() -> new NoSuchElementException("Slot not found in study plan: " + command.slotId()));
        Course chosen = coursePort
            .findByNameAndDegreeCourseId(command.course(), electives.degreeCourseId(student, command.degreeCourse()))
            .orElseThrow(() -> new NoSuchElementException("Course not found: " + command.course()));

        Set<CourseId> passed = passedCourses.passedCourseIds(student.getRegister());
        if (slot.chosenCourse().filter(chosen.getId()::equals).isPresent())
            return assembler.forStudent(student.getStudyPlan(), passed);   // the same choice again
        if (slot.chosenCourse().filter(passed::contains).isPresent())
            throw new StateConflictException("The exam of this elective course is already in the booklet.");
        // a professor who is also a student cannot add a course they teach
        StudyPlanConflictOfInterest.checkCourseToAdd(
            professorPort.findById(student.getId()).map(professor -> professor.getProfessorCode()), chosen);
        if (!electives.canFill(student, slot, chosen))
            throw new StateConflictException("This course cannot fill this place of the study plan.");

        Course replaced = slot.chosenCourse().flatMap(coursePort::findById).orElse(null);
        student.chooseElective(slot.id(), chosen.getId(), chosen.getCfu(), chosen.getName(),
            replaced == null ? null : replaced.getName(), command.username());
        studentPort.save(student);
        if (replaced != null) courseBookings.cancelOpenBookings(student, command.username(), replaced);
        publisher.publish(student);
        return assembler.forStudent(student.getStudyPlan(), passed);
    }
}
