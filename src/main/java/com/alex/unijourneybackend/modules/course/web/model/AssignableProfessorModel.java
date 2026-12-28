package com.alex.unijourneybackend.modules.course.web.model;

import org.springframework.hateoas.RepresentationModel;
import org.springframework.hateoas.server.core.Relation;

import com.alex.unijourneybackend.modules.course.application.readmodel.AssignableProfessorView;
import com.fasterxml.jackson.annotation.JsonUnwrapped;

/** HAL representation of a professor to choose from. */
@Relation(itemRelation = "professor", collectionRelation = "professors")
public class AssignableProfessorModel extends RepresentationModel<AssignableProfessorModel> {

    private final AssignableProfessorView view;

    public AssignableProfessorModel(AssignableProfessorView view) {
        this.view = view;
    }

    @JsonUnwrapped
    public AssignableProfessorView getProfessor() { return view; }
}
