package com.alex.unijourneybackend.modules.student.web.model;

import java.util.List;
import java.util.UUID;

import org.springframework.hateoas.RepresentationModel;

import com.alex.unijourneybackend.modules.student.application.readmodel.StudyPlanView;

/** An elective slot of the plan: {@code course} is null while it is empty, no {@code options} means a free choice. */
public class PlanSlotModel extends RepresentationModel<PlanSlotModel> {

    private final StudyPlanView.Slot slot;

    public PlanSlotModel(StudyPlanView.Slot slot) {
        this.slot = slot;
    }

    public UUID getId() { return slot.id(); }
    public int getYearOfStudy() { return slot.yearOfStudy(); }
    public int getSemester() { return slot.semester(); }
    public int getCfu() { return slot.cfu(); }
    public List<String> getOptions() { return slot.options(); }
    public String getCourse() { return slot.course(); }
}
