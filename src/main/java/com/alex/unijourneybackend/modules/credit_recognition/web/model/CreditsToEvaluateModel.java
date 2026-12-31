package com.alex.unijourneybackend.modules.credit_recognition.web.model;

import org.springframework.hateoas.RepresentationModel;
import org.springframework.hateoas.server.core.Relation;

import com.alex.unijourneybackend.modules.credit_recognition.application.readmodel.CreditRecognitionView;
import com.alex.unijourneybackend.modules.credit_recognition.application.readmodel.CreditsToEvaluate;
import com.fasterxml.jackson.annotation.JsonUnwrapped;

/** A file as the professor sees it: {@code self} opens it. */
@Relation(itemRelation = "file", collectionRelation = "files")
public class CreditsToEvaluateModel extends RepresentationModel<CreditsToEvaluateModel> {

    private final CreditsToEvaluate row;

    public CreditsToEvaluateModel(CreditsToEvaluate row) {
        this.row = row;
    }

    @JsonUnwrapped
    public CreditRecognitionView getFile() { return row.file(); }
    public String getFirstName() { return row.firstName(); }
    public String getLastName() { return row.lastName(); }
}
