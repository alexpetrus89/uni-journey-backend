package com.alex.unijourneybackend.modules.course.application.query.getassignableprofessors;

import java.util.List;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.alex.unijourneybackend.common.application.bus.query.QueryHandler;
import com.alex.unijourneybackend.modules.course.application.readmodel.AssignableProfessorView;
import com.alex.unijourneybackend.modules.course.application.readmodel.CourseAssignmentAssembler;

@Service
public class GetAssignableProfessorsHandler implements QueryHandler<GetAssignableProfessorsQuery, List<AssignableProfessorView>> {

    private final CourseAssignmentAssembler assembler;

    public GetAssignableProfessorsHandler(CourseAssignmentAssembler assembler) {
        this.assembler = assembler;
    }

    @Override
    @Transactional(readOnly = true)
    public List<AssignableProfessorView> handle(GetAssignableProfessorsQuery query) {
        return assembler.assignableProfessors();
    }
}
