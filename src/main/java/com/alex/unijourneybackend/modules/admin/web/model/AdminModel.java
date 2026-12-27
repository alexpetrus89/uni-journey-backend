package com.alex.unijourneybackend.modules.admin.web.model;

import org.springframework.hateoas.RepresentationModel;
import org.springframework.hateoas.server.core.Relation;

import com.alex.unijourneybackend.modules.admin.application.readmodel.AdminView;
import com.alex.unijourneybackend.modules.user.domain.valueobject.UserId;

import com.fasterxml.jackson.annotation.JsonUnwrapped;

/** HAL representation of a managed admin: the view's fields plus {@code self} and {@code delete} links. */
@Relation(itemRelation = "admin", collectionRelation = "admins")
public class AdminModel extends RepresentationModel<AdminModel> {

    private final AdminView view;

    public AdminModel(AdminView view) {
        this.view = view;
    }

    @JsonUnwrapped
    public AdminView getAdmin() {
        return view;
    }

    /** The account the profile belongs to (not serialized: not a bean getter). */
    public UserId accountId() {
        return new UserId(view.id());
    }

    /** For the modules that add links (not serialized: not a bean getter). */
    public boolean superAdmin() {
        return view.superAdmin();
    }


}
