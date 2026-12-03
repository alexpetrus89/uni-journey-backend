package com.alex.unijourneybackend.modules.account.web.model;

import java.time.LocalDate;
import java.util.List;

import org.springframework.hateoas.RepresentationModel;
import org.springframework.hateoas.server.core.Relation;

import com.alex.unijourneybackend.modules.account.application.readmodel.AccountView;
import com.alex.unijourneybackend.modules.account.application.readmodel.MyAccountView;
import com.fasterxml.jackson.annotation.JsonInclude;

/**
 * HAL representation of the logged-in account: identity data (read-only), contact details,
 * roles, {@code student} / {@code professor} profiles when present, links {@code self} and
 * {@code update-contact}.
 */
@Relation(itemRelation = "account")
public class MyAccountModel extends RepresentationModel<MyAccountModel> {

    private final MyAccountView view;

    public MyAccountModel(MyAccountView view) {
        this.view = view;
    }

    public String getUsername() { return view.username(); }
    public String getFirstName() { return view.firstName(); }
    public String getLastName() { return view.lastName(); }
    public LocalDate getDob() { return view.dob(); }
    public String getTaxCode() { return view.taxCode(); }
    public String getPhone() { return view.phone(); }
    public String getStreet() { return view.street(); }
    public String getZipCode() { return view.zipCode(); }
    public String getCity() { return view.city(); }
    public String getCountry() { return view.country(); }
    public List<String> getRoles() { return view.roles(); }

    @JsonInclude(JsonInclude.Include.NON_NULL)
    public AccountView.StudentProfile getStudent() { return view.student(); }

    @JsonInclude(JsonInclude.Include.NON_NULL)
    public AccountView.ProfessorProfile getProfessor() { return view.professor(); }
}
