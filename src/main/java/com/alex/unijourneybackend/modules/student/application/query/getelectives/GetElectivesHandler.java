package com.alex.unijourneybackend.modules.student.application.query.getelectives;

import java.util.List;
import java.util.NoSuchElementException;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.alex.unijourneybackend.common.application.bus.query.QueryHandler;
import com.alex.unijourneybackend.modules.student.application.port.out.StudentRepositoryPort;
import com.alex.unijourneybackend.modules.student.application.readmodel.StudyPlanCourseView;
import com.alex.unijourneybackend.modules.student.application.readmodel.StudyPlanViewAssembler;
import com.alex.unijourneybackend.modules.student.application.service.ElectiveCourses;
import com.alex.unijourneybackend.modules.student.domain.model.PlanSlot;
import com.alex.unijourneybackend.modules.student.domain.model.Student;

@Service
public class GetElectivesHandler implements QueryHandler<GetElectivesQuery, List<StudyPlanCourseView>> {

    private final StudentRepositoryPort studentPort;
    private final ElectiveCourses electives;
    private final StudyPlanViewAssembler assembler;

    public GetElectivesHandler(StudentRepositoryPort studentPort, ElectiveCourses electives, StudyPlanViewAssembler assembler) {
        this.studentPort = studentPort;
        this.electives = electives;
        this.assembler = assembler;
    }

    @Override
    @Transactional(readOnly = true)
    public List<StudyPlanCourseView> handle(GetElectivesQuery query) {
        Student student = studentPort.findByUsername(query.username())
            .orElseThrow(() -> new NoSuchElementException("Student not found: " + query.username()));
        PlanSlot slot = student.getStudyPlan().findSlot(query.slotId())
            .orElseThrow(() -> new NoSuchElementException("Slot not found in study plan: " + query.slotId()));
        // a closed career chooses nothing any more
        return student.isActive() ? assembler.electives(electives.of(student, slot, query.degreeCourse())) : List.of();
    }
}
