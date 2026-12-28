package com.alex.unijourneybackend.modules.course.application.command.unassignprofessor;

import java.util.List;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.alex.unijourneybackend.common.application.bus.command.CommandHandler;
import com.alex.unijourneybackend.modules.course.application.readmodel.CourseAssignmentAssembler;
import com.alex.unijourneybackend.modules.course.application.readmodel.CourseAssignmentView;
import com.alex.unijourneybackend.modules.course.application.service.CourseProfessorAssignment;

@Service
public class UnassignProfessorHandler implements CommandHandler<UnassignProfessorCommand, CourseAssignmentView> {

    private final CourseProfessorAssignment assignment;
    private final CourseAssignmentAssembler assembler;

    public UnassignProfessorHandler(CourseProfessorAssignment assignment, CourseAssignmentAssembler assembler) {
        this.assignment = assignment;
        this.assembler = assembler;
    }

    @Override
    @Transactional
    public CourseAssignmentView handle(UnassignProfessorCommand command) {
        return assembler.assemble(List.of(
            assignment.assign(command.courseId(), command.moduleId(), null))).getFirst();
    }
}
