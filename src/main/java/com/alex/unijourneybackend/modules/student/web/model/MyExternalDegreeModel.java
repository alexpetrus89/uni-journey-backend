package com.alex.unijourneybackend.modules.student.web.model;

import org.springframework.hateoas.RepresentationModel;

import com.alex.unijourneybackend.modules.student.application.api.ExternalDegreeView;
import com.alex.unijourneybackend.modules.student.application.readmodel.MyExternalDegree;

/** The degree of another university the logged-in student declared (null: none): {@code edit} until it is verified. */
public class MyExternalDegreeModel extends RepresentationModel<MyExternalDegreeModel> {

    private final MyExternalDegree mine;

    public MyExternalDegreeModel(MyExternalDegree mine) {
        this.mine = mine;
    }

    public ExternalDegreeView getDeclaration() { return mine.declaration(); }
    public boolean isNeededForMaster() { return mine.neededForMaster(); }
}
