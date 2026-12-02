package com.alex.unijourneybackend.modules.examination_outcome.web.model;

import org.springframework.hateoas.RepresentationModel;
import org.springframework.hateoas.server.core.Relation;

import com.alex.unijourneybackend.modules.examination_outcome.application.readmodel.OutcomeView;
import com.alex.unijourneybackend.modules.examination_appeal.web.model.AppealModel;

/** HAL representation of a student's outcome; {@code accept} / {@code resolve} links when allowed. */
@Relation(itemRelation = "outcome", collectionRelation = "outcomes")
public class OutcomeModel extends RepresentationModel<OutcomeModel> {

    private final Long id;
    private final String register;
    private final AppealModel appeal;
    private final int grade;
    private final boolean present;
    private final boolean withHonors;
    private final boolean accepted;
    private final String message;

    public OutcomeModel(OutcomeView view, AppealModel appeal) {
        this.id = view.id();
        this.register = view.register();
        this.appeal = appeal;
        this.grade = view.grade();
        this.present = view.present();
        this.withHonors = view.withHonors();
        this.accepted = view.accepted();
        this.message = view.message();
    }

    public Long getId() { return id; }
    public String getRegister() { return register; }
    public AppealModel getAppeal() { return appeal; }
    public int getGrade() { return grade; }
    public boolean isPresent() { return present; }
    public boolean isWithHonors() { return withHonors; }
    public boolean isAccepted() { return accepted; }
    public String getMessage() { return message; }
}
