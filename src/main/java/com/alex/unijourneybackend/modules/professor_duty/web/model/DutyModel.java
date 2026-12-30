package com.alex.unijourneybackend.modules.professor_duty.web.model;

import java.util.List;

import org.springframework.hateoas.RepresentationModel;
import org.springframework.hateoas.server.core.Relation;

import com.alex.unijourneybackend.modules.professor_duty.application.readmodel.DutyView;

/** HAL representation of a duty of a degree course: {@code entrust} here, {@code withdraw} on each professor who holds it. */
@Relation(collectionRelation = "duties")
public class DutyModel extends RepresentationModel<DutyModel> {

    private final DutyView view;
    private final List<HolderModel> professors;

    public DutyModel(DutyView view, List<HolderModel> professors) {
        this.view = view;
        this.professors = List.copyOf(professors);
    }

    public String getDuty() { return view.duty().name(); }
    public List<HolderModel> getProfessors() { return professors; }

    public static class HolderModel extends RepresentationModel<HolderModel> {

        private final DutyView.Holder view;

        public HolderModel(DutyView.Holder view) {
            this.view = view;
        }

        public String getProfessorCode() { return view.professorCode(); }
        public String getFirstName() { return view.firstName(); }
        public String getLastName() { return view.lastName(); }
    }
}
