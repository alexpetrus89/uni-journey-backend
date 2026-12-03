package com.alex.unijourneybackend.modules.account.web.model;

import java.util.List;

import org.springframework.hateoas.RepresentationModel;
import org.springframework.hateoas.server.core.Relation;

import com.alex.unijourneybackend.modules.account.application.readmodel.AccountView;
import com.fasterxml.jackson.annotation.JsonInclude;

/**
 * HAL representation of an account: {@code id, username, firstName, lastName, taxCode, roles},
 * {@code student} / {@code professor} only when the account has that profile, and the links
 * {@code self}, {@code add-profile-<role>}, {@code remove-profile-<role>}, {@code unlock},
 * {@code set-password} (only when allowed). {@code security}: lock state and password expiry.
 */
@Relation(itemRelation = "account", collectionRelation = "accounts")
public class AccountModel extends RepresentationModel<AccountModel> {

    private final AccountView view;

    public AccountModel(AccountView view) {
        this.view = view;
    }

    public String getId() { return view.id(); }
    public String getUsername() { return view.username(); }
    public String getFirstName() { return view.firstName(); }
    public String getLastName() { return view.lastName(); }
    public String getTaxCode() { return view.taxCode(); }
    public List<String> getRoles() { return view.roles(); }

    @JsonInclude(JsonInclude.Include.NON_NULL)
    public AccountView.StudentProfile getStudent() { return view.student(); }

    @JsonInclude(JsonInclude.Include.NON_NULL)
    public AccountView.ProfessorProfile getProfessor() { return view.professor(); }

    /** Lock state, failed sign-ins, password expiry. */
    public AccountView.Security getSecurity() { return view.security(); }
}
