package com.alex.unijourneybackend.modules.course.application.command.assignprofessor;

import java.util.List;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.alex.unijourneybackend.common.application.bus.command.CommandHandler;
import com.alex.unijourneybackend.modules.course.application.readmodel.CourseAssignmentAssembler;
import com.alex.unijourneybackend.modules.course.application.readmodel.CourseAssignmentView;
import com.alex.unijourneybackend.modules.course.application.service.CourseProfessorAssignment;

@Service
public class AssignProfessorHandler implements CommandHandler<AssignProfessorCommand, CourseAssignmentView> {

    private final CourseProfessorAssignment assignment;
    private final CourseAssignmentAssembler assembler;

    public AssignProfessorHandler(CourseProfessorAssignment assignment, CourseAssignmentAssembler assembler) {
        this.assignment = assignment;
        this.assembler = assembler;
    }

    @Override
    @Transactional
    public CourseAssignmentView handle(AssignProfessorCommand command) {
        return assembler.assemble(List.of(
            assignment.assign(command.courseId(), command.moduleId(), command.professorCode()))).getFirst();
    }
}
