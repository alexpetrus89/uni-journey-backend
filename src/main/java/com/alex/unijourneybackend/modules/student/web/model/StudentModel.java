package com.alex.unijourneybackend.modules.student.web.model;

import org.springframework.hateoas.RepresentationModel;
import org.springframework.hateoas.server.core.Relation;

import com.alex.unijourneybackend.modules.student.application.readmodel.StudentView;
import com.alex.unijourneybackend.modules.user.domain.valueobject.UserId;

import com.fasterxml.jackson.annotation.JsonUnwrapped;

/** HAL representation of a managed student: the view's fields plus {@code self} and {@code delete} links. */
@Relation(itemRelation = "student", collectionRelation = "students")
public class StudentModel extends RepresentationModel<StudentModel> {

    private final StudentView view;

    public StudentModel(StudentView view) {
        this.view = view;
    }

    @JsonUnwrapped
    public StudentView getStudent() {
        return view;
    }

    /** The account the profile belongs to (not serialized: not a bean getter). */
    public UserId accountId() {
        return new UserId(view.id());
    }


}
