package com.alex.unijourneybackend.modules.professor.web.model;

import org.springframework.hateoas.RepresentationModel;
import org.springframework.hateoas.server.core.Relation;

import com.alex.unijourneybackend.modules.professor.application.readmodel.ProfessorView;
import com.alex.unijourneybackend.modules.user.domain.valueobject.UserId;

import com.fasterxml.jackson.annotation.JsonUnwrapped;

/** HAL representation of a managed professor: the view's fields plus {@code self} and {@code delete} links. */
@Relation(itemRelation = "professor", collectionRelation = "professors")
public class ProfessorModel extends RepresentationModel<ProfessorModel> {

    private final ProfessorView view;

    public ProfessorModel(ProfessorView view) {
        this.view = view;
    }

    @JsonUnwrapped
    public ProfessorView getProfessor() {
        return view;
    }

    /** The account the profile belongs to (not serialized: not a bean getter). */
    public UserId accountId() {
        return new UserId(view.id());
    }
}
