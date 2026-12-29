package com.alex.unijourneybackend.modules.account.web.model;

import java.time.Instant;
import java.util.List;

import org.springframework.hateoas.RepresentationModel;
import org.springframework.hateoas.server.core.Relation;

import com.alex.unijourneybackend.modules.account.application.readmodel.LockedAccountView;

/** A locked account in the list; links {@code account} (detail) and {@code unlock} (when allowed). */
@Relation(itemRelation = "lockedAccount", collectionRelation = "lockedAccounts")
public class LockedAccountModel extends RepresentationModel<LockedAccountModel> {

    private final LockedAccountView view;

    public LockedAccountModel(LockedAccountView view) {
        this.view = view;
    }

    public String getId() { return view.id(); }
    public String getUsername() { return view.username(); }
    public String getFirstName() { return view.firstName(); }
    public String getLastName() { return view.lastName(); }
    public List<String> getRoles() { return view.roles(); }
    public int getFailedLoginAttempts() { return view.failedLoginAttempts(); }
    public Instant getLastFailedLogin() { return view.lastFailedLogin(); }
    public Instant getLockedUntil() { return view.lockedUntil(); }
}
