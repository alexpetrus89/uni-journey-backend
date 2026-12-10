package com.alex.unijourneybackend.modules.student.web.model;

import org.springframework.hateoas.RepresentationModel;
import org.springframework.hateoas.server.core.Relation;

import com.alex.unijourneybackend.modules.student.application.readmodel.CareerView;
import com.fasterxml.jackson.annotation.JsonUnwrapped;

/**
 * HAL representation of a student career. The booklet module adds {@code booklet} (the student
 * module does not depend on it).
 */
@Relation(itemRelation = "career", collectionRelation = "careers")
public class CareerModel extends RepresentationModel<CareerModel> {

    private final CareerView view;
    private final boolean mine;

    public CareerModel(CareerView view, boolean mine) {
        this.view = view;
        this.mine = mine;
    }

    @JsonUnwrapped
    public CareerView getCareer() {
        return view;
    }

    /** The register of the career (not serialized: not a bean getter). */
    public String register() {
        return view.register();
    }

    /** True in the student's own list, false in an administrator's view (not serialized). */
    public boolean mine() {
        return mine;
    }
}
