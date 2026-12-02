package com.alex.unijourneybackend.modules.examination_outcome.web.model;

import org.springframework.hateoas.RepresentationModel;
import org.springframework.hateoas.server.core.Relation;

import com.alex.unijourneybackend.modules.examination_outcome.application.readmodel.AppealOutcomeRow;

/** One row of the professor's appeal report; a {@code record} link while the result can be (re)recorded. */
@Relation(itemRelation = "outcome", collectionRelation = "outcomes")
public class AppealOutcomeRowModel extends RepresentationModel<AppealOutcomeRowModel> {

    private final String register;
    private final String firstName;
    private final String lastName;
    private final Long outcomeId;
    private final boolean graded;
    private final boolean present;
    private final int grade;
    private final boolean withHonors;
    private final boolean resolved;
    private final String message;

    public AppealOutcomeRowModel(AppealOutcomeRow row) {
        this.register = row.register();
        this.firstName = row.firstName();
        this.lastName = row.lastName();
        this.outcomeId = row.outcomeId();
        this.graded = row.graded();
        this.present = row.present();
        this.grade = row.grade();
        this.withHonors = row.withHonors();
        this.resolved = row.resolved();
        this.message = row.message();
    }

    public String getRegister() { return register; }
    public String getFirstName() { return firstName; }
    public String getLastName() { return lastName; }
    public Long getOutcomeId() { return outcomeId; }
    public boolean isGraded() { return graded; }
    public boolean isPresent() { return present; }
    public int getGrade() { return grade; }
    public boolean isWithHonors() { return withHonors; }
    public boolean isResolved() { return resolved; }
    public String getMessage() { return message; }
}
