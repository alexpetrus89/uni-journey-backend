package com.alex.unijourneybackend.modules.student.web.model;

import java.util.UUID;

import org.springframework.hateoas.RepresentationModel;
import org.springframework.hateoas.server.core.Relation;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.fasterxml.jackson.annotation.JsonUnwrapped;
import com.alex.unijourneybackend.modules.student.application.api.ExternalDegreeView;
import com.alex.unijourneybackend.modules.student.application.readmodel.DeclaredDegreeView;

/** HAL representation of a declared degree for the administration: {@code approve} and {@code reject} while it waits. */
@Relation(itemRelation = "externalDegree", collectionRelation = "externalDegrees")
public class ExternalDegreeModel extends RepresentationModel<ExternalDegreeModel> {

    private final DeclaredDegreeView view;

    public ExternalDegreeModel(DeclaredDegreeView view) {
        this.view = view;
    }

    public UUID getStudentId() { return view.studentId(); }
    public String getFirstName() { return view.firstName(); }
    public String getLastName() { return view.lastName(); }
    public String getUsername() { return view.username(); }

    @JsonUnwrapped
    @JsonInclude(JsonInclude.Include.ALWAYS)
    public ExternalDegreeView getDegree() { return view.degree(); }
}
