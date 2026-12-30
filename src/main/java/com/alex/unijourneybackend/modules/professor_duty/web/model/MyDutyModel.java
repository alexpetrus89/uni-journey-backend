package com.alex.unijourneybackend.modules.professor_duty.web.model;

import org.springframework.hateoas.RepresentationModel;
import org.springframework.hateoas.server.core.Relation;

import com.alex.unijourneybackend.modules.professor_duty.application.readmodel.MyDutyView;

import com.fasterxml.jackson.annotation.JsonUnwrapped;

/** HAL representation of a duty of the signed-in professor. */
@Relation(collectionRelation = "duties")
public class MyDutyModel extends RepresentationModel<MyDutyModel> {

    private final MyDutyView view;

    public MyDutyModel(MyDutyView view) {
        this.view = view;
    }

    @JsonUnwrapped
    public MyDutyView getView() { return view; }
}
