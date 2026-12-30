package com.alex.unijourneybackend.modules.student.web.model;

import static org.springframework.hateoas.server.mvc.WebMvcLinkBuilder.linkTo;
import static org.springframework.hateoas.server.mvc.WebMvcLinkBuilder.methodOn;

import java.util.UUID;

import org.springframework.stereotype.Component;

import com.alex.unijourneybackend.common.web.hateoas.Rels;
import com.alex.unijourneybackend.modules.student.application.readmodel.StudyPlanAction;
import com.alex.unijourneybackend.modules.student.application.readmodel.StudyPlanCourseView;
import com.alex.unijourneybackend.modules.student.application.readmodel.StudyPlanView;
import com.alex.unijourneybackend.modules.student.web.controller.StudyPlanController;

@Component
public class StudyPlanModelAssembler {

    public StudyPlanModel toModel(StudyPlanView view) {
        StudyPlanModel model = new StudyPlanModel(view.ordering(), view.curriculum(),
            view.courses().stream().map(this::toPlanCourse).toList(),
            view.slots().stream().map(StudyPlanModelAssembler::toSlot).toList());
        model.add(linkTo(methodOn(StudyPlanController.class).getStudyPlan(null)).withSelfRel());
        return model;
    }

    /** A plan course: {@code replace} leads to the candidates of its own degree course. */
    private StudyPlanCourseModel toPlanCourse(StudyPlanCourseView view) {
        StudyPlanCourseModel model = new StudyPlanCourseModel(view);
        if (view.allows(StudyPlanAction.REPLACE))
            model.add(linkTo(methodOn(StudyPlanController.class)
                .getAvailableCourses(view.degreeCourse(), view.name(), view.degreeCourse(), null))
                .withRel(Rels.REPLACE));
        return model;
    }

    /** A slot: {@code choose} leads to the courses that can fill it. */
    private static PlanSlotModel toSlot(StudyPlanView.Slot slot) {
        PlanSlotModel model = new PlanSlotModel(slot);
        if (slot.choosable())
            model.add(linkTo(methodOn(StudyPlanController.class).getElectives(slot.id(), null, null)).withRel(Rels.CHOOSE));
        return model;
    }

    /** A course that can fill the slot: {@code choose} is the choice itself. */
    public StudyPlanCourseModel toElective(UUID slotId, StudyPlanCourseView view) {
        StudyPlanCourseModel model = new StudyPlanCourseModel(view);
        if (view.allows(StudyPlanAction.CHOOSE))
            model.add(linkTo(methodOn(StudyPlanController.class).chooseElective(slotId, null, null)).withRel(Rels.CHOOSE));
        return model;
    }

    /** A candidate: {@code swap} only when it can take the place of the replaced course. */
    public StudyPlanCourseModel toCandidate(StudyPlanCourseView view) {
        StudyPlanCourseModel model = new StudyPlanCourseModel(view);
        if (view.allows(StudyPlanAction.SWAP_IN))
            model.add(linkTo(methodOn(StudyPlanController.class).swapCourse(null, null)).withRel(Rels.SWAP));
        return model;
    }


}
