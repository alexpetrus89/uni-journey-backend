package com.alex.unijourneybackend.modules.student.web.model;

import org.springframework.hateoas.RepresentationModel;
import org.springframework.hateoas.server.core.Relation;

import com.alex.unijourneybackend.modules.student.application.readmodel.CareerView;
import com.alex.unijourneybackend.modules.user.domain.valueobject.UserId;
import com.fasterxml.jackson.annotation.JsonUnwrapped;

/**
 * HAL representation of a student career. The booklet module adds {@code booklet} and the
 * documents module the PDF documents (the student module depends on neither).
 */
@Relation(itemRelation = "career", collectionRelation = "careers")
public class CareerModel extends RepresentationModel<CareerModel> {

    private final CareerView view;
    private final boolean mine;
    private final UserId account;

    /** A career in the student's own list ({@code mine}) or in a view without an account. */
    public CareerModel(CareerView view, boolean mine) {
        this.view = view;
        this.mine = mine;
        this.account = null;
    }

    /** A career of the account {@code account}, in an administrator's view. */
    public CareerModel(CareerView view, UserId account) {
        this.view = view;
        this.mine = false;
        this.account = account;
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

    /** The account of the career in an administrator's view, null otherwise (not serialized). */
    public UserId account() {
        return account;
    }

    /** CareerStatus name: ACTIVE, GRADUATED, TRANSFERRED (not serialized). */
    public String status() {
        return view.status();
    }
}
